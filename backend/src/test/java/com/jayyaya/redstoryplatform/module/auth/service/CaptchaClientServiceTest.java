package com.jayyaya.redstoryplatform.module.auth.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.config.CaptchaProperties;
import com.jayyaya.redstoryplatform.module.auth.dto.SmsSendRequest;
import com.jayyaya.redstoryplatform.module.auth.vo.CaptchaConfigVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CaptchaClientServiceTest {

    private CaptchaProperties captchaProperties;
    private CaptchaClientService captchaClientService;

    @BeforeEach
    void setUp() {
        captchaProperties = new CaptchaProperties();
        captchaProperties.setSchemeCode("FG000000009809790007");
        captchaProperties.setAppId("test-app-id");
        captchaProperties.setAppKey("test-app-key");
        captchaClientService = new CaptchaClientService(captchaProperties, new ObjectMapper());
    }

    @Test
    void shouldExposePublicConfigWithoutAppKey() {
        captchaProperties.setEnabled(true);
        CaptchaConfigVO vo = captchaClientService.getPublicConfig();
        assertTrue(vo.getEnabled());
        assertEquals("test-app-id", vo.getAppId());
        assertEquals("FG000000009809790007", vo.getSchemeCode());
    }

    @Test
    void shouldSkipWhenDisabledAndValidateInMockMode() {
        SmsSendRequest req = new SmsSendRequest();
        req.setPhone("13800138000");

        captchaProperties.setEnabled(false);
        assertDoesNotThrow(() -> captchaClientService.verifyOrThrow(req));

        captchaProperties.setEnabled(true);
        captchaProperties.setMockEnabled(true);
        BusinessException missingEx = assertThrows(BusinessException.class, () -> captchaClientService.verifyOrThrow(req));
        assertEquals(ErrorCode.CAPTCHA_INVALID.getCode(), missingEx.getCode());

        req.setLotNumber("mock-lot-123");
        assertDoesNotThrow(() -> captchaClientService.verifyOrThrow(req));
    }

    @Test
    void shouldComputeLowercaseHmacSha256Hex() {
        String hex = CaptchaClientService.hmacSha256Hex("secret-key", "lot-123456");
        assertEquals(64, hex.length());
        assertEquals(hex.toLowerCase(), hex);
    }
}
