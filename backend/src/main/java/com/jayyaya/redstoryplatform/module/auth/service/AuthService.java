package com.jayyaya.redstoryplatform.module.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.config.SmsProperties;
import com.jayyaya.redstoryplatform.module.auth.dto.BindPhoneRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.ChangePasswordRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.LoginRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.RegisterRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.ResetPasswordRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.SmsLoginRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.SmsSendRequest;
import com.jayyaya.redstoryplatform.module.auth.dto.UserSmsSendRequest;
import com.jayyaya.redstoryplatform.module.auth.entity.SysUser;
import com.jayyaya.redstoryplatform.module.auth.mapper.SysUserMapper;
import com.jayyaya.redstoryplatform.module.auth.vo.AuthResponseVO;
import com.jayyaya.redstoryplatform.module.auth.vo.CaptchaConfigVO;
import com.jayyaya.redstoryplatform.module.auth.vo.SmsSendVO;
import com.jayyaya.redstoryplatform.module.auth.vo.TokensVO;
import com.jayyaya.redstoryplatform.module.auth.vo.UserProfileVO;
import com.jayyaya.redstoryplatform.security.JwtProperties;
import com.jayyaya.redstoryplatform.security.JwtTokenProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.util.HtmlUtils;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 认证服务：注册、登录、5 次失败锁定、Refresh Token 单次轮换与登出。
 */
@Service
public class AuthService {

    private static final String REFRESH_TOKEN_PREFIX = "auth:refresh:token:";
    private static final String REFRESH_UA_PREFIX = "auth:refresh:ua:";
    private static final String USER_REFRESH_SET_PREFIX = "auth:refresh:user:";
    private static final String LOGIN_FAIL_PREFIX = "auth:login:fail:";
    private static final String LOGIN_LOCK_PREFIX = "auth:login:lock:";
    private static final int MAX_LOGIN_ATTEMPTS = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    /**
     * 原子消费 Refresh Token：取出 userId 并立即删除旧 Token 与用户集合中的记录。
     */
    private static final String CONSUME_REFRESH_LUA = """
            local userId = redis.call('GET', KEYS[1])
            if not userId then
                return nil
            end
            redis.call('DEL', KEYS[1])
            redis.call('SREM', ARGV[1] .. userId, ARGV[2])
            return userId
            """;

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtProperties jwtProperties;
    private final StringRedisTemplate stringRedisTemplate;
    private final UserProfileService userProfileService;
    private final SmsClientService smsClientService;
    private final SmsProperties smsProperties;
    private final CaptchaClientService captchaClientService;
    private final DefaultRedisScript<String> consumeRefreshScript;

    public AuthService(SysUserMapper sysUserMapper,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider jwtTokenProvider,
                       JwtProperties jwtProperties,
                       StringRedisTemplate stringRedisTemplate,
                       UserProfileService userProfileService,
                       SmsClientService smsClientService,
                       SmsProperties smsProperties,
                       CaptchaClientService captchaClientService) {
        this.sysUserMapper = sysUserMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.jwtProperties = jwtProperties;
        this.stringRedisTemplate = stringRedisTemplate;
        this.userProfileService = userProfileService;
        this.smsClientService = smsClientService;
        this.smsProperties = smsProperties;
        this.captchaClientService = captchaClientService;

        this.consumeRefreshScript = new DefaultRedisScript<>();
        this.consumeRefreshScript.setScriptText(CONSUME_REFRESH_LUA);
        this.consumeRefreshScript.setResultType(String.class);
    }

    @Transactional(rollbackFor = Exception.class)
    public AuthResponseVO register(RegisterRequest req) {
        return register(req, null);
    }

    @Transactional(rollbackFor = Exception.class)
    public AuthResponseVO register(RegisterRequest req, String userAgent) {
        String username = req.getUsername().trim();
        String phone = req.getPhone().trim();
        String code = req.getCode().trim();
        validatePasswordPolicy(req.getPassword());

        Long existing = sysUserMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username)
        );
        if (existing != null && existing > 0) {
            throw new BusinessException(ErrorCode.USERNAME_EXISTS);
        }

        Long phoneBound = sysUserMapper.selectCount(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getPhone, phone)
        );
        if (phoneBound != null && phoneBound > 0) {
            throw new BusinessException(ErrorCode.PHONE_ALREADY_BOUND);
        }

        // 核验手机短信验证码
        smsClientService.verifyCode(phone, code);

        String nickname = StringUtils.hasText(req.getNickname())
                ? HtmlUtils.htmlEscape(req.getNickname().trim())
                : (username.length() > 12 ? username.substring(0, 12) : username);

        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        user.setNickname(nickname);
        user.setAvatarUrl("");
        user.setSignature("");
        user.setRole("ROLE_USER");
        user.setStatus(1);
        user.setTotalSpark(0);
        user.setTitleId(1);
        try {
            sysUserMapper.insert(user);
        } catch (DuplicateKeyException ex) {
            String msg = ex.getMessage() != null ? ex.getMessage().toLowerCase() : "";
            if (msg.contains("uk_phone") || msg.contains("phone")) {
                throw new BusinessException(ErrorCode.PHONE_ALREADY_BOUND);
            }
            if (msg.contains("uk_username") || msg.contains("username")) {
                throw new BusinessException(ErrorCode.USERNAME_EXISTS);
            }
            throw ex;
        }

        TokensVO tokens = issueTokens(user, userAgent);
        UserProfileVO profile = userProfileService.buildProfile(user);
        return AuthResponseVO.builder().tokens(tokens).user(profile).build();
    }

    public AuthResponseVO login(LoginRequest req, String clientIp) {
        return login(req, clientIp, null);
    }

    public AuthResponseVO login(LoginRequest req, String clientIp, String userAgent) {
        String username = req.getUsername().trim();
        String lockKey = LOGIN_LOCK_PREFIX + username + ":" + clientIp;
        String failKey = LOGIN_FAIL_PREFIX + username + ":" + clientIp;

        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(lockKey))) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username)
        );
        if (user == null || !Integer.valueOf(1).equals(user.getStatus())
                || !passwordEncoder.matches(req.getPassword(), user.getPasswordHash())) {
            recordLoginFailure(failKey, lockKey);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

        stringRedisTemplate.delete(failKey);
        stringRedisTemplate.delete(lockKey);

        TokensVO tokens = issueTokens(user, userAgent);
        UserProfileVO profile = userProfileService.buildProfile(user);
        return AuthResponseVO.builder().tokens(tokens).user(profile).build();
    }

    /**
     * 获取前端图形认证公开配置。
     */
    public CaptchaConfigVO getCaptchaConfig() {
        return captchaClientService.getPublicConfig();
    }

    /**
     * 发送短信验证码（若启用图形认证则先执行二次验签）。
     */
    public SmsSendVO sendSmsCode(SmsSendRequest req) {
        captchaClientService.verifyOrThrow(req);
        String phone = req.getPhone().trim();
        smsClientService.sendVerifyCode(phone);
        return SmsSendVO.builder()
                .cooldownSeconds(smsProperties.getCooldownSeconds())
                .expireSeconds(smsProperties.getValidSeconds())
                .build();
    }

    /**
     * 短信验证码登录（仅限已绑定手机号的普通学习端用户 ROLE_USER）。
     */
    public AuthResponseVO smsLogin(SmsLoginRequest req) {
        return smsLogin(req, null);
    }

    public AuthResponseVO smsLogin(SmsLoginRequest req, String userAgent) {
        String phone = req.getPhone().trim();
        String code = req.getCode().trim();
        smsClientService.verifyCode(phone, code);

        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getPhone, phone)
        );
        if (user == null) {
            throw new BusinessException(ErrorCode.PHONE_NOT_REGISTERED);
        }
        if (!"ROLE_USER".equals(user.getRole()) || !Integer.valueOf(1).equals(user.getStatus())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, "该账号不可通过短信登录或已被禁用");
        }

        TokensVO tokens = issueTokens(user, userAgent);
        UserProfileVO profile = userProfileService.buildProfile(user);
        return AuthResponseVO.builder().tokens(tokens).user(profile).build();
    }

    public TokensVO refresh(String refreshToken) {
        return refresh(refreshToken, null);
    }

    public TokensVO refresh(String refreshToken, String userAgent) {
        if (!StringUtils.hasText(refreshToken)) {
            throw new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID);
        }
        String cleanToken = refreshToken.trim();
        String userIdStr = stringRedisTemplate.execute(
                consumeRefreshScript,
                Collections.singletonList(REFRESH_TOKEN_PREFIX + cleanToken),
                USER_REFRESH_SET_PREFIX,
                cleanToken
        );
        if (!StringUtils.hasText(userIdStr)) {
            throw new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID);
        }

        Long userId = Long.valueOf(userIdStr);
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null || !Integer.valueOf(1).equals(user.getStatus())) {
            throw new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID);
        }

        String refreshUaKey = REFRESH_UA_PREFIX + cleanToken;
        String boundUa = stringRedisTemplate.opsForValue().get(refreshUaKey);
        if (StringUtils.hasText(boundUa)) {
            stringRedisTemplate.delete(refreshUaKey);
            if ("ROLE_ADMIN".equals(user.getRole())) {
                String currentUa = JwtTokenProvider.computeUserAgentFingerprint(userAgent);
                if (!boundUa.equals(currentUa)) {
                    throw new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID);
                }
            }
        }

        return issueTokens(user, userAgent);
    }

    public void logout(Long userId) {
        revokeAllUserTokens(userId);
    }

    /**
     * 已登录用户向当前绑定手机号发送修改密码短信验证码（若启用图形认证则先验签）。
     */
    public SmsSendVO sendBoundPhoneSmsCode(Long userId, UserSmsSendRequest req) {
        captchaClientService.verifyTicketOrThrow(
                req.getLotNumber(), req.getCaptchaOutput(), req.getPassToken(), req.getGenTime()
        );
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (!StringUtils.hasText(user.getPhone())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "当前账号尚未绑定手机号，请先绑定手机号");
        }
        smsClientService.sendVerifyCode(user.getPhone().trim());
        return SmsSendVO.builder()
                .cooldownSeconds(smsProperties.getCooldownSeconds())
                .expireSeconds(smsProperties.getValidSeconds())
                .build();
    }

    @Transactional(rollbackFor = Exception.class)
    public void changePassword(Long userId, ChangePasswordRequest req) {
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (!StringUtils.hasText(user.getPhone())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "当前账号尚未绑定手机号，请先绑定手机号");
        }
        validatePasswordPolicy(req.getNewPassword());
        smsClientService.verifyCode(user.getPhone().trim(), req.getCode().trim());

        SysUser update = new SysUser();
        update.setUserId(userId);
        update.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        sysUserMapper.updateById(update);

        revokeAllUserTokens(userId);
    }

    /**
     * 通过已绑定手机号短信验证码重置密码（仅普通学习端用户 ROLE_USER），并吊销全部 Refresh Token。
     */
    @Transactional(rollbackFor = Exception.class)
    public void resetPasswordBySms(ResetPasswordRequest req) {
        String phone = req.getPhone().trim();
        String code = req.getCode().trim();
        validatePasswordPolicy(req.getNewPassword());
        smsClientService.verifyCode(phone, code);

        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getPhone, phone)
        );
        if (user == null) {
            throw new BusinessException(ErrorCode.PHONE_NOT_REGISTERED);
        }
        if (!"ROLE_USER".equals(user.getRole()) || !Integer.valueOf(1).equals(user.getStatus())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, "该账号不可通过短信重置密码或已被禁用");
        }

        SysUser update = new SysUser();
        update.setUserId(user.getUserId());
        update.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        sysUserMapper.updateById(update);

        revokeAllUserTokens(user.getUserId());
    }

    /**
     * 已登录用户绑定或换绑手机号（严格保证一机一号）。
     */
    @Transactional(rollbackFor = Exception.class)
    public UserProfileVO bindPhone(Long userId, BindPhoneRequest req) {
        String phone = req.getPhone().trim();
        String code = req.getCode().trim();

        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (phone.equals(user.getPhone())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "新手机号不能与当前绑定手机号相同");
        }

        Long phoneBound = sysUserMapper.selectCount(
                new LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getPhone, phone)
                        .ne(SysUser::getUserId, userId)
        );
        if (phoneBound != null && phoneBound > 0) {
            throw new BusinessException(ErrorCode.PHONE_ALREADY_BOUND);
        }

        smsClientService.verifyCode(phone, code);

        SysUser update = new SysUser();
        update.setUserId(userId);
        update.setPhone(phone);
        try {
            sysUserMapper.updateById(update);
        } catch (DuplicateKeyException ex) {
            String msg = ex.getMessage() != null ? ex.getMessage().toLowerCase() : "";
            if (msg.contains("uk_phone") || msg.contains("phone")) {
                throw new BusinessException(ErrorCode.PHONE_ALREADY_BOUND);
            }
            throw ex;
        }

        user.setPhone(phone);
        return userProfileService.buildProfile(user);
    }

    /**
     * 吊销用户全部 Refresh Token 并递增 Access Token 版本号，使所有历史 JWT 立即失效。
     */
    public void revokeAllUserTokens(Long userId) {
        revokeAllRefreshTokens(userId);
        String verKey = JwtTokenProvider.TOKEN_VERSION_KEY_PREFIX + userId;
        stringRedisTemplate.opsForValue().increment(verKey);
        Duration verTtl = Duration.ofSeconds(Math.max(jwtProperties.getAccessExpireSeconds() + 60L, 300L));
        stringRedisTemplate.expire(verKey, verTtl);
    }

    public void revokeAllRefreshTokens(Long userId) {
        String userSetKey = USER_REFRESH_SET_PREFIX + userId;
        Set<String> tokens = stringRedisTemplate.opsForSet().members(userSetKey);
        if (tokens != null && !tokens.isEmpty()) {
            List<String> keys = tokens.stream()
                    .flatMap(t -> java.util.stream.Stream.of(REFRESH_TOKEN_PREFIX + t, REFRESH_UA_PREFIX + t))
                    .toList();
            stringRedisTemplate.delete(keys);
        }
        stringRedisTemplate.delete(userSetKey);
    }

    public static boolean isValidPasswordPolicy(String password) {
        if (password == null || password.length() < 8 || password.length() > 20) {
            return false;
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isWhitespace(c)) {
                return false;
            }
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')) {
                hasLetter = true;
            } else if (c >= '0' && c <= '9') {
                hasDigit = true;
            }
        }
        return hasLetter && hasDigit;
    }

    private void validatePasswordPolicy(String password) {
        if (!isValidPasswordPolicy(password)) {
            throw new BusinessException(ErrorCode.PASSWORD_POLICY_VIOLATION);
        }
    }

    private void recordLoginFailure(String failKey, String lockKey) {
        Long fails = stringRedisTemplate.opsForValue().increment(failKey);
        if (fails != null && fails == 1L) {
            stringRedisTemplate.expire(failKey, LOCK_DURATION);
        }
        if (fails != null && fails >= MAX_LOGIN_ATTEMPTS) {
            stringRedisTemplate.opsForValue().set(lockKey, "1", LOCK_DURATION);
        }
    }

    private TokensVO issueTokens(SysUser user, String userAgent) {
        long tokenVersion = getActiveTokenVersion(user.getUserId());
        String uaFingerprint = ("ROLE_ADMIN".equals(user.getRole()) && StringUtils.hasText(userAgent))
                ? JwtTokenProvider.computeUserAgentFingerprint(userAgent)
                : null;

        String accessToken = jwtTokenProvider.createAccessToken(
                user.getUserId(), user.getUsername(), user.getRole(), tokenVersion, uaFingerprint
        );
        String refreshToken = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");

        Duration refreshTtl = Duration.ofSeconds(jwtProperties.getRefreshExpireSeconds());
        stringRedisTemplate.opsForValue().set(
                REFRESH_TOKEN_PREFIX + refreshToken,
                String.valueOf(user.getUserId()),
                refreshTtl
        );
        if (StringUtils.hasText(uaFingerprint)) {
            stringRedisTemplate.opsForValue().set(
                    REFRESH_UA_PREFIX + refreshToken,
                    uaFingerprint,
                    refreshTtl
            );
        }
        String userSetKey = USER_REFRESH_SET_PREFIX + user.getUserId();
        stringRedisTemplate.opsForSet().add(userSetKey, refreshToken);
        stringRedisTemplate.expire(userSetKey, refreshTtl);

        return TokensVO.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(jwtProperties.getAccessExpireSeconds())
                .build();
    }

    private long getActiveTokenVersion(Long userId) {
        String verStr = stringRedisTemplate.opsForValue().get(JwtTokenProvider.TOKEN_VERSION_KEY_PREFIX + userId);
        if (!StringUtils.hasText(verStr)) {
            return 0L;
        }
        try {
            return Long.parseLong(verStr);
        } catch (NumberFormatException ex) {
            return 0L;
        }
    }
}
