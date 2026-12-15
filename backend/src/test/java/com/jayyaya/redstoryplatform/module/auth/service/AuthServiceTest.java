package com.jayyaya.redstoryplatform.module.auth.service;

import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.config.SmsProperties;
import com.jayyaya.redstoryplatform.module.auth.dto.LoginRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.BindPhoneRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.ChangePasswordRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.RegisterRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.ResetPasswordRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.SmsLoginRequest;
import com.jayyaya.redstoryplatform.module.auth.entity.SysUser;
import com.jayyaya.redstoryplatform.module.auth.mapper.SysUserMapper;
import com.jayyaya.redstoryplatform.module.auth.vo.AuthResponseVO;
import com.jayyaya.redstoryplatform.module.auth.vo.TokensVO;
import com.jayyaya.redstoryplatform.module.auth.vo.UserProfileVO;
import com.jayyaya.redstoryplatform.security.JwtProperties;
import com.jayyaya.redstoryplatform.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private SysUserMapper sysUserMapper;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ValueOperations<String, String> valueOps;
    @Mock
    private SetOperations<String, String> setOps;
    @Mock
    private UserProfileService userProfileService;
    @Mock
    private SmsClientService smsClientService;
    @Mock
    private CaptchaClientService captchaClientService;

    private AuthService authService;
    private PasswordEncoder passwordEncoder;
    private SmsProperties smsProperties;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecret("0123456789abcdef0123456789abcdef");
        jwtProperties.setAccessExpireSeconds(1800L);
        jwtProperties.setRefreshExpireSeconds(604800L);
        JwtTokenProvider tokenProvider = new JwtTokenProvider(jwtProperties);

        lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOps);
        lenient().when(stringRedisTemplate.opsForSet()).thenReturn(setOps);

        smsProperties = new SmsProperties();
        smsProperties.setCooldownSeconds(60);
        smsProperties.setValidSeconds(300);

        authService = new AuthService(
                sysUserMapper,
                passwordEncoder,
                tokenProvider,
                jwtProperties,
                stringRedisTemplate,
                userProfileService,
                smsClientService,
                smsProperties,
                captchaClientService
        );
    }

    @Test
    void shouldValidatePasswordPolicy() {
        assertTrue(AuthService.isValidPasswordPolicy("abc12345"));
        assertTrue(AuthService.isValidPasswordPolicy("Abcdef1234567890"));
        assertFalse(AuthService.isValidPasswordPolicy("abc123")); // 太短
        assertFalse(AuthService.isValidPasswordPolicy("abcdefgh")); // 无数字
        assertFalse(AuthService.isValidPasswordPolicy("12345678")); // 无字母
        assertFalse(AuthService.isValidPasswordPolicy("abc 12345")); // 含空格
    }

    @Test
    void shouldLockAfterFiveFailedLoginsAndReturnUnified10002() {
        LoginRequest req = new LoginRequest();
        req.setUsername("learner01");
        req.setPassword("wrong1234");

        when(stringRedisTemplate.hasKey("auth:login:lock:learner01:127.0.0.1")).thenReturn(false);
        when(sysUserMapper.selectOne(any())).thenReturn(null);
        when(valueOps.increment("auth:login:fail:learner01:127.0.0.1")).thenReturn(5L);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.login(req, "127.0.0.1"));
        assertEquals(ErrorCode.INVALID_CREDENTIALS.getCode(), ex.getCode());
        verify(valueOps).set(eq("auth:login:lock:learner01:127.0.0.1"), eq("1"), any(Duration.class));

        // 锁定中再次登录仍返回统一 10002
        when(stringRedisTemplate.hasKey("auth:login:lock:learner01:127.0.0.1")).thenReturn(true);
        BusinessException lockedEx = assertThrows(BusinessException.class, () -> authService.login(req, "127.0.0.1"));
        assertEquals(ErrorCode.INVALID_CREDENTIALS.getCode(), lockedEx.getCode());
    }

    @Test
    void shouldLoginAndRotateRefreshToken() {
        SysUser user = new SysUser();
        user.setUserId(10001L);
        user.setUsername("learner01");
        user.setPasswordHash(passwordEncoder.encode("abc12345"));
        user.setRole("ROLE_USER");
        user.setStatus(1);

        when(stringRedisTemplate.hasKey("auth:login:lock:learner01:127.0.0.1")).thenReturn(false);
        when(sysUserMapper.selectOne(any())).thenReturn(user);
        when(userProfileService.buildProfile(user)).thenReturn(UserProfileVO.builder().userId(10001L).build());

        LoginRequest req = new LoginRequest();
        req.setUsername("learner01");
        req.setPassword("abc12345");

        AuthResponseVO resp = authService.login(req, "127.0.0.1");
        assertNotNull(resp.getTokens().getAccessToken());
        assertNotNull(resp.getTokens().getRefreshToken());

        // 刷新成功（一次有效）
        when(stringRedisTemplate.execute(any(DefaultRedisScript.class), anyList(), any(), any()))
                .thenReturn("10001")
                .thenReturn(null);
        when(sysUserMapper.selectById(10001L)).thenReturn(user);

        TokensVO rotated = authService.refresh("old-refresh-token");
        assertNotNull(rotated.getAccessToken());
        assertNotEquals("old-refresh-token", rotated.getRefreshToken());

        // 重放旧 Token 返回 40102
        BusinessException replayEx = assertThrows(BusinessException.class, () -> authService.refresh("old-refresh-token"));
        assertEquals(ErrorCode.REFRESH_TOKEN_INVALID.getCode(), replayEx.getCode());
    }

    @Test
    void shouldRegisterWithPhoneBindingAndRejectUnregisteredSmsLogin() {
        RegisterRequest regReq = new RegisterRequest();
        regReq.setUsername("learner_sms");
        regReq.setPassword("abc12345");
        regReq.setPhone("13800138000");
        regReq.setCode("123456");

        when(sysUserMapper.selectCount(any())).thenReturn(0L, 0L);
        doNothing().when(smsClientService).verifyCode("13800138000", "123456");
        when(sysUserMapper.insert(any(SysUser.class))).thenAnswer(inv -> {
            SysUser u = inv.getArgument(0);
            u.setUserId(20001L);
            return 1;
        });
        when(userProfileService.buildProfile(any(SysUser.class)))
                .thenReturn(UserProfileVO.builder().userId(20001L).username("learner_sms").phone("138****8000").build());

        AuthResponseVO regResp = authService.register(regReq);
        assertNotNull(regResp.getTokens().getAccessToken());
        assertEquals("learner_sms", regResp.getUser().getUsername());
        verify(sysUserMapper).insert(any(SysUser.class));

        // 未注册手机号直接短信登录返回 10012
        SmsLoginRequest loginReq = new SmsLoginRequest();
        loginReq.setPhone("13800138999");
        loginReq.setCode("123456");
        doNothing().when(smsClientService).verifyCode("13800138999", "123456");
        when(sysUserMapper.selectOne(any())).thenReturn(null);

        BusinessException notRegEx = assertThrows(BusinessException.class, () -> authService.smsLogin(loginReq));
        assertEquals(ErrorCode.PHONE_NOT_REGISTERED.getCode(), notRegEx.getCode());
    }

    @Test
    void shouldRejectDuplicatePhoneBindingOnRegister() {
        RegisterRequest regReq = new RegisterRequest();
        regReq.setUsername("learner_dup");
        regReq.setPassword("abc12345");
        regReq.setPhone("13800138000");
        regReq.setCode("123456");

        // 1. 预检发现手机号已绑定 -> 10011
        when(sysUserMapper.selectCount(any())).thenReturn(0L, 1L);
        BusinessException precheckEx = assertThrows(BusinessException.class, () -> authService.register(regReq));
        assertEquals(ErrorCode.PHONE_ALREADY_BOUND.getCode(), precheckEx.getCode());

        // 2. 并发撞库 uk_phone -> 10011
        when(sysUserMapper.selectCount(any())).thenReturn(0L, 0L);
        doNothing().when(smsClientService).verifyCode("13800138000", "123456");
        when(sysUserMapper.insert(any(SysUser.class)))
                .thenThrow(new DuplicateKeyException("Duplicate entry '13800138000' for key 'sys_user.uk_phone'"));

        BusinessException dupEx = assertThrows(BusinessException.class, () -> authService.register(regReq));
        assertEquals(ErrorCode.PHONE_ALREADY_BOUND.getCode(), dupEx.getCode());
    }

    @Test
    void shouldRejectAdminUserFromSmsLogin() {
        SysUser admin = new SysUser();
        admin.setUserId(1L);
        admin.setUsername("admin");
        admin.setPhone("13900139000");
        admin.setRole("ROLE_ADMIN");
        admin.setStatus(1);

        SmsLoginRequest req = new SmsLoginRequest();
        req.setPhone("13900139000");
        req.setCode("123456");

        doNothing().when(smsClientService).verifyCode("13900139000", "123456");
        when(sysUserMapper.selectOne(any())).thenReturn(admin);

        BusinessException ex = assertThrows(BusinessException.class, () -> authService.smsLogin(req));
        assertEquals(ErrorCode.INVALID_CREDENTIALS.getCode(), ex.getCode());
    }

    @Test
    void shouldResetPasswordBySmsAndRevokeAllRefreshTokens() {
        SysUser user = new SysUser();
        user.setUserId(30001L);
        user.setUsername("learner_reset");
        user.setPhone("13800138000");
        user.setRole("ROLE_USER");
        user.setStatus(1);

        ResetPasswordRequest req = new ResetPasswordRequest();
        req.setPhone("13800138000");
        req.setCode("123456");
        req.setNewPassword("NewPass123");

        doNothing().when(smsClientService).verifyCode("13800138000", "123456");
        when(sysUserMapper.selectOne(any())).thenReturn(user);
        when(setOps.members("auth:refresh:user:30001")).thenReturn(java.util.Set.of("rt1"));

        assertDoesNotThrow(() -> authService.resetPasswordBySms(req));
        verify(sysUserMapper).updateById(argThat((SysUser u) ->
                Long.valueOf(30001L).equals(u.getUserId())
                        && passwordEncoder.matches("NewPass123", u.getPasswordHash())));
        verify(stringRedisTemplate).delete(java.util.List.of("auth:refresh:token:rt1", "auth:refresh:ua:rt1"));
        verify(stringRedisTemplate).delete("auth:refresh:user:30001");
        verify(valueOps).increment("auth:token_ver:30001");
    }

    @Test
    void shouldRejectAdminOrUnregisteredPhoneOnPasswordReset() {
        ResetPasswordRequest req = new ResetPasswordRequest();
        req.setPhone("13900139000");
        req.setCode("123456");
        req.setNewPassword("NewPass123");

        doNothing().when(smsClientService).verifyCode("13900139000", "123456");
        when(sysUserMapper.selectOne(any())).thenReturn(null);
        BusinessException notRegEx = assertThrows(BusinessException.class, () -> authService.resetPasswordBySms(req));
        assertEquals(ErrorCode.PHONE_NOT_REGISTERED.getCode(), notRegEx.getCode());

        SysUser admin = new SysUser();
        admin.setUserId(1L);
        admin.setRole("ROLE_ADMIN");
        admin.setStatus(1);
        when(sysUserMapper.selectOne(any())).thenReturn(admin);
        BusinessException adminEx = assertThrows(BusinessException.class, () -> authService.resetPasswordBySms(req));
        assertEquals(ErrorCode.INVALID_CREDENTIALS.getCode(), adminEx.getCode());
    }

    @Test
    void shouldBindPhoneAndRejectDuplicateBinding() {
        SysUser user = new SysUser();
        user.setUserId(40001L);
        user.setUsername("learner_bind");
        user.setPhone(null);

        BindPhoneRequest req = new BindPhoneRequest();
        req.setPhone("13800138000");
        req.setCode("123456");

        when(sysUserMapper.selectById(40001L)).thenReturn(user);
        when(sysUserMapper.selectCount(any())).thenReturn(0L);
        doNothing().when(smsClientService).verifyCode("13800138000", "123456");
        when(userProfileService.buildProfile(user))
                .thenReturn(UserProfileVO.builder().userId(40001L).phone("138****8000").build());

        UserProfileVO vo = authService.bindPhone(40001L, req);
        assertEquals("138****8000", vo.getPhone());
        verify(sysUserMapper).updateById(argThat((SysUser u) ->
                Long.valueOf(40001L).equals(u.getUserId()) && "13800138000".equals(u.getPhone())));

        // 手机号已被其他用户绑定 -> 10011
        SysUser otherUser = new SysUser();
        otherUser.setUserId(40002L);
        otherUser.setPhone(null);
        when(sysUserMapper.selectById(40002L)).thenReturn(otherUser);
        when(sysUserMapper.selectCount(any())).thenReturn(1L);
        BusinessException dupEx = assertThrows(BusinessException.class, () -> authService.bindPhone(40002L, req));
        assertEquals(ErrorCode.PHONE_ALREADY_BOUND.getCode(), dupEx.getCode());
    }

    @Test
    void shouldChangePasswordViaBoundPhoneSmsAndRevokeRefreshTokens() {
        SysUser user = new SysUser();
        user.setUserId(50001L);
        user.setPhone("13800138000");

        ChangePasswordRequest req = new ChangePasswordRequest();
        req.setCode("123456");
        req.setNewPassword("UpdatedPass123");

        when(sysUserMapper.selectById(50001L)).thenReturn(user);
        doNothing().when(smsClientService).verifyCode("13800138000", "123456");
        when(setOps.members("auth:refresh:user:50001")).thenReturn(java.util.Set.of("rt_old"));

        assertDoesNotThrow(() -> authService.changePassword(50001L, req));
        verify(sysUserMapper).updateById(argThat((SysUser u) ->
                Long.valueOf(50001L).equals(u.getUserId())
                        && passwordEncoder.matches("UpdatedPass123", u.getPasswordHash())));
        verify(stringRedisTemplate).delete(java.util.List.of("auth:refresh:token:rt_old", "auth:refresh:ua:rt_old"));
        verify(stringRedisTemplate).delete("auth:refresh:user:50001");
        verify(valueOps).increment("auth:token_ver:50001");
    }

    @Test
    void shouldRejectAdminRefreshFromDifferentUserAgent() {
        SysUser admin = new SysUser();
        admin.setUserId(1L);
        admin.setUsername("admin");
        admin.setRole("ROLE_ADMIN");
        admin.setStatus(1);

        when(stringRedisTemplate.execute(any(DefaultRedisScript.class), anyList(), any(), any()))
                .thenReturn("1");
        when(sysUserMapper.selectById(1L)).thenReturn(admin);
        when(valueOps.get("auth:refresh:ua:admin-rt"))
                .thenReturn(JwtTokenProvider.computeUserAgentFingerprint("Mozilla/5.0 Chrome/130"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> authService.refresh("admin-rt", "curl/8.0"));
        assertEquals(ErrorCode.REFRESH_TOKEN_INVALID.getCode(), ex.getCode());
        verify(stringRedisTemplate).delete("auth:refresh:ua:admin-rt");
    }
}
