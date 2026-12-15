package com.jayyaya.redstoryplatform.module.auth.service;

import com.aliyun.dypnsapi20170525.Client;
import com.aliyun.dypnsapi20170525.models.CheckSmsVerifyCodeRequest;
import com.aliyun.dypnsapi20170525.models.CheckSmsVerifyCodeResponse;
import com.aliyun.dypnsapi20170525.models.SendSmsVerifyCodeRequest;
import com.aliyun.dypnsapi20170525.models.SendSmsVerifyCodeResponse;
import com.aliyun.teaopenapi.models.Config;
import com.aliyun.teautil.models.RuntimeOptions;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.config.SmsProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

/**
 * 阿里云号码认证服务（Dypnsapi）短信发送与核验服务，支持本地 Mock 开关与 Redis 频控。
 */
@Slf4j
@Service
public class SmsClientService {

    private static final ZoneId SHANGHAI_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DAY_FORMATTER = DateTimeFormatter.BASIC_ISO_DATE;
    private static final String COOLDOWN_KEY_PREFIX = "auth:sms:cooldown:";
    private static final String DAILY_KEY_PREFIX = "auth:sms:daily:";
    private static final String MOCK_CODE_KEY_PREFIX = "auth:sms:mock:";

    private final SmsProperties smsProperties;
    private final StringRedisTemplate stringRedisTemplate;
    private volatile Client dypnsClient;

    public SmsClientService(SmsProperties smsProperties, StringRedisTemplate stringRedisTemplate) {
        this.smsProperties = smsProperties;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 发送短信验证码：校验 60s 冷却与单手机号每日上限后，调用阿里云 Dypnsapi 或写入本地 Mock 验证码。
     */
    public void sendVerifyCode(String phone) {
        String cooldownKey = COOLDOWN_KEY_PREFIX + phone;
        if (Boolean.TRUE.equals(stringRedisTemplate.hasKey(cooldownKey))) {
            throw new BusinessException(ErrorCode.SMS_COOLDOWN);
        }

        String todayStr = LocalDate.now(SHANGHAI_ZONE).format(DAY_FORMATTER);
        String dailyKey = DAILY_KEY_PREFIX + todayStr + ":" + phone;
        String dailyCountStr = stringRedisTemplate.opsForValue().get(dailyKey);
        if (dailyCountStr != null && Long.parseLong(dailyCountStr) >= smsProperties.getDailyLimit()) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "该手机号今日验证码发送次数已达上限");
        }

        if (smsProperties.isMockEnabled()) {
            String mockCode = StringUtils.hasText(smsProperties.getMockCode())
                    ? smsProperties.getMockCode().trim()
                    : "123456";
            stringRedisTemplate.opsForValue().set(
                    MOCK_CODE_KEY_PREFIX + phone,
                    mockCode,
                    smsProperties.getValidSeconds(),
                    TimeUnit.SECONDS
            );
            log.info("[SMS MOCK] 已生成本地测试验证码 phone={}, code={}", maskPhone(phone), mockCode);
        } else {
            doSendViaAliyun(phone);
        }

        // 记录冷却与当日发送次数
        stringRedisTemplate.opsForValue().set(cooldownKey, "1", smsProperties.getCooldownSeconds(), TimeUnit.SECONDS);
        Long count = stringRedisTemplate.opsForValue().increment(dailyKey);
        if (count != null && count == 1L) {
            LocalDateTime now = LocalDateTime.now(SHANGHAI_ZONE);
            LocalDateTime endOfDay = LocalDateTime.of(now.toLocalDate(), LocalTime.MAX);
            long secondsLeft = Math.max(60L, Duration.between(now, endOfDay).getSeconds());
            stringRedisTemplate.expire(dailyKey, secondsLeft, TimeUnit.SECONDS);
        }
    }

    /**
     * 校验短信验证码：Mock 模式走 Redis 一次性消费，生产模式调用阿里云 Dypnsapi CheckSmsVerifyCode。
     */
    public void verifyCode(String phone, String code) {
        if (smsProperties.isMockEnabled()) {
            String mockKey = MOCK_CODE_KEY_PREFIX + phone;
            String expected = stringRedisTemplate.opsForValue().get(mockKey);
            if (!StringUtils.hasText(expected) || !expected.equals(code)) {
                throw new BusinessException(ErrorCode.SMS_CODE_INVALID);
            }
            stringRedisTemplate.delete(mockKey);
            return;
        }

        try {
            Client client = getOrCreateClient();
            CheckSmsVerifyCodeRequest req = new CheckSmsVerifyCodeRequest()
                    .setPhoneNumber(phone)
                    .setVerifyCode(code);
            if (StringUtils.hasText(smsProperties.getSchemeName())) {
                req.setSchemeName(smsProperties.getSchemeName().trim());
            }

            CheckSmsVerifyCodeResponse resp = client.checkSmsVerifyCodeWithOptions(req, new RuntimeOptions());
            String respCode = resp != null && resp.getBody() != null ? resp.getBody().getCode() : null;
            String verifyResult = (resp != null && resp.getBody() != null && resp.getBody().getModel() != null)
                    ? resp.getBody().getModel().getVerifyResult()
                    : null;

            if (!"OK".equals(respCode) || !"PASS".equalsIgnoreCase(verifyResult)) {
                log.warn("阿里云短信核验未通过 phone={}, code={}, verifyResult={}, msg={}",
                        maskPhone(phone), respCode, verifyResult,
                        resp != null && resp.getBody() != null ? resp.getBody().getMessage() : null);
                throw new BusinessException(ErrorCode.SMS_CODE_INVALID);
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("调用阿里云号码认证核验接口异常 phone={}", maskPhone(phone), ex);
            throw new BusinessException(ErrorCode.SMS_CODE_INVALID);
        }
    }

    private void doSendViaAliyun(String phone) {
        if (!StringUtils.hasText(smsProperties.getSignName()) || !StringUtils.hasText(smsProperties.getTemplateCode())) {
            log.error("阿里云短信配置缺失：signName 或 templateCode 未配置");
            throw new BusinessException(ErrorCode.SMS_SEND_FAILED, "短信服务未配置完成，请联系管理员");
        }

        try {
            Client client = getOrCreateClient();
            int validMinutes = Math.max(1, smsProperties.getValidSeconds() / 60);
            String templateParam = String.format("{\"code\":\"##code##\",\"min\":\"%d\"}", validMinutes);

            SendSmsVerifyCodeRequest req = new SendSmsVerifyCodeRequest()
                    .setPhoneNumber(phone)
                    .setSignName(smsProperties.getSignName().trim())
                    .setTemplateCode(smsProperties.getTemplateCode().trim())
                    .setTemplateParam(templateParam)
                    .setCodeLength(6L)
                    .setValidTime((long) smsProperties.getValidSeconds())
                    .setInterval((long) smsProperties.getCooldownSeconds())
                    .setCodeType(1L);
            if (StringUtils.hasText(smsProperties.getSchemeName())) {
                req.setSchemeName(smsProperties.getSchemeName().trim());
            }

            SendSmsVerifyCodeResponse resp = client.sendSmsVerifyCodeWithOptions(req, new RuntimeOptions());
            String respCode = resp != null && resp.getBody() != null ? resp.getBody().getCode() : null;
            if (!"OK".equals(respCode)) {
                String respMsg = resp != null && resp.getBody() != null ? resp.getBody().getMessage() : "unknown";
                log.warn("阿里云发送短信验证码失败 phone={}, signName={}, templateCode={}, schemeName={}, code={}, msg={}",
                        maskPhone(phone), smsProperties.getSignName(), smsProperties.getTemplateCode(),
                        smsProperties.getSchemeName(), respCode, respMsg);
                if (respCode != null && (respCode.contains("FREQUENCY") || respCode.contains("LIMIT"))) {
                    throw new BusinessException(ErrorCode.SMS_COOLDOWN);
                }
                throw new BusinessException(ErrorCode.SMS_SEND_FAILED);
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("调用阿里云号码认证发送接口异常 phone={}", maskPhone(phone), ex);
            throw new BusinessException(ErrorCode.SMS_SEND_FAILED);
        }
    }

    private Client getOrCreateClient() throws Exception {
        if (dypnsClient == null) {
            synchronized (this) {
                if (dypnsClient == null) {
                    if (!StringUtils.hasText(smsProperties.getAccessKeyId())
                            || !StringUtils.hasText(smsProperties.getAccessKeySecret())) {
                        throw new BusinessException(ErrorCode.SMS_SEND_FAILED, "短信服务密钥未配置");
                    }
                    Config config = new Config()
                            .setAccessKeyId(smsProperties.getAccessKeyId().trim())
                            .setAccessKeySecret(smsProperties.getAccessKeySecret().trim())
                            .setEndpoint(smsProperties.getEndpoint().trim());
                    dypnsClient = new Client(config);
                }
            }
        }
        return dypnsClient;
    }

    public static String maskPhone(String phone) {
        if (!StringUtils.hasText(phone) || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}
