package com.jayyaya.redstoryplatform.module.auth.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.config.CaptchaProperties;
import com.jayyaya.redstoryplatform.module.auth.dto.SmsSendRequest;
import com.jayyaya.redstoryplatform.module.auth.vo.CaptchaConfigVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * 阿里云号码认证-图形认证（H5 方案）服务端二次校验服务。
 */
@Slf4j
@Service
public class CaptchaClientService {

    private final CaptchaProperties captchaProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public CaptchaClientService(CaptchaProperties captchaProperties, ObjectMapper objectMapper) {
        this.captchaProperties = captchaProperties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public CaptchaConfigVO getPublicConfig() {
        return CaptchaConfigVO.builder()
                .enabled(captchaProperties.isEnabled())
                .mockEnabled(captchaProperties.isMockEnabled())
                .schemeCode(captchaProperties.getSchemeCode())
                .appId(captchaProperties.getAppId())
                .sdkUrl(captchaProperties.getSdkUrl())
                .build();
    }

    /**
     * 校验图形认证结果；未开启时直接放行，开启后强制二次验签。
     */
    public void verifyOrThrow(SmsSendRequest req) {
        verifyTicketOrThrow(req.getLotNumber(), req.getCaptchaOutput(), req.getPassToken(), req.getGenTime());
    }

    public void verifyTicketOrThrow(String rawLotNumber, String rawCaptchaOutput, String rawPassToken, String rawGenTime) {
        if (!captchaProperties.isEnabled()) {
            return;
        }
        if (!StringUtils.hasText(rawLotNumber)) {
            throw new BusinessException(ErrorCode.CAPTCHA_INVALID);
        }
        if (captchaProperties.isMockEnabled()) {
            log.info("[CAPTCHA MOCK] 已放行本地测试图形认证 lotNumber={}", rawLotNumber);
            return;
        }

        if (!StringUtils.hasText(rawCaptchaOutput)
                || !StringUtils.hasText(rawPassToken)
                || !StringUtils.hasText(rawGenTime)) {
            throw new BusinessException(ErrorCode.CAPTCHA_INVALID);
        }

        if (!StringUtils.hasText(captchaProperties.getAppId())
                || !StringUtils.hasText(captchaProperties.getAppKey())) {
            log.error("图形认证配置缺失：appId 或 appKey 未配置");
            throw new BusinessException(ErrorCode.CAPTCHA_INVALID, "图形认证服务未配置完成");
        }

        try {
            String lotNumber = rawLotNumber.trim();
            String signToken = hmacSha256Hex(captchaProperties.getAppKey().trim(), lotNumber);

            String formBody = "lot_number=" + encode(lotNumber)
                    + "&captcha_output=" + encode(rawCaptchaOutput.trim())
                    + "&pass_token=" + encode(rawPassToken.trim())
                    + "&gen_time=" + encode(rawGenTime.trim())
                    + "&sign_token=" + encode(signToken);

            String targetUrl = captchaProperties.getValidateUrl().trim()
                    + "?captcha_id=" + encode(captchaProperties.getAppId().trim());

            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(targetUrl))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(formBody, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200 || !StringUtils.hasText(response.body())) {
                log.warn("阿里云图形认证二次校验 HTTP 异常 status={}", response.statusCode());
                throw new BusinessException(ErrorCode.CAPTCHA_INVALID);
            }

            JsonNode root = objectMapper.readTree(response.body());
            String result = root.path("result").asText("");
            if (!"success".equalsIgnoreCase(result)) {
                log.warn("阿里云图形认证二次校验未通过 result={}, reason={}, msg={}",
                        result, root.path("reason").asText(""), root.path("msg").asText(""));
                throw new BusinessException(ErrorCode.CAPTCHA_INVALID);
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("调用阿里云图形认证二次校验异常", ex);
            throw new BusinessException(ErrorCode.CAPTCHA_INVALID);
        }
    }

    public static String hmacSha256Hex(String key, String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(keySpec);
            byte[] bytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    sb.append('0');
                }
                sb.append(hex);
            }
            return sb.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("计算图形认证 HMAC-SHA256 签名失败", ex);
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
