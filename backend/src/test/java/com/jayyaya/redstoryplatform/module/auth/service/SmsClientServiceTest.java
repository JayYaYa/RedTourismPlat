package com.jayyaya.redstoryplatform.module.auth.service;

import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.config.SmsProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SmsClientServiceTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ValueOperations<String, String> valueOps;

    private SmsProperties smsProperties;
    private SmsClientService smsClientService;

    @BeforeEach
    void setUp() {
        smsProperties = new SmsProperties();
        smsProperties.setMockEnabled(true);
        smsProperties.setMockCode("654321");
        smsProperties.setCooldownSeconds(60);
        smsProperties.setValidSeconds(300);
        smsProperties.setDailyLimit(10);

        lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOps);
        smsClientService = new SmsClientService(smsProperties, stringRedisTemplate);
    }

    @Test
    void shouldSendAndVerifyInMockMode() {
        when(stringRedisTemplate.hasKey("auth:sms:cooldown:13800138000")).thenReturn(false);
        when(valueOps.get(startsWith("auth:sms:daily:"))).thenReturn(null);
        when(valueOps.increment(startsWith("auth:sms:daily:"))).thenReturn(1L);

        smsClientService.sendVerifyCode("13800138000");

        verify(valueOps).set("auth:sms:mock:13800138000", "654321", 300, TimeUnit.SECONDS);
        verify(valueOps).set("auth:sms:cooldown:13800138000", "1", 60, TimeUnit.SECONDS);

        when(valueOps.get("auth:sms:mock:13800138000")).thenReturn("654321");
        assertDoesNotThrow(() -> smsClientService.verifyCode("13800138000", "654321"));
        verify(stringRedisTemplate).delete("auth:sms:mock:13800138000");
    }

    @Test
    void shouldRejectWhenInCooldownOrDailyLimitReached() {
        when(stringRedisTemplate.hasKey("auth:sms:cooldown:13800138000")).thenReturn(true);
        BusinessException cooldownEx = assertThrows(BusinessException.class,
                () -> smsClientService.sendVerifyCode("13800138000"));
        assertEquals(ErrorCode.SMS_COOLDOWN.getCode(), cooldownEx.getCode());

        when(stringRedisTemplate.hasKey("auth:sms:cooldown:13800138000")).thenReturn(false);
        when(valueOps.get(startsWith("auth:sms:daily:"))).thenReturn("10");
        BusinessException limitEx = assertThrows(BusinessException.class,
                () -> smsClientService.sendVerifyCode("13800138000"));
        assertEquals(ErrorCode.TOO_MANY_REQUESTS.getCode(), limitEx.getCode());
    }
}
