package com.jayyaya.redstoryplatform.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 阿里云号码认证服务（Dypnsapi）配置属性，凭据均由环境变量注入。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.sms")
public class SmsProperties {

    /** 是否启用本地 Mock 模式（联调/测试跳过真实短信发送） */
    private boolean mockEnabled = false;

    /** Mock 模式固定验证码 */
    private String mockCode = "123456";

    /** 号码认证服务端点 */
    private String endpoint = "dypnsapi.aliyuncs.com";

    private String accessKeyId = "";
    private String accessKeySecret = "";
    private String signName = "";
    private String templateCode = "";
    private String schemeName = "";

    /** 验证码有效时长（秒），默认 300 秒（5 分钟） */
    private int validSeconds = 300;

    /** 单手机号发送冷却时间（秒），默认 60 秒 */
    private int cooldownSeconds = 60;

    /** 单手机号每日最大发送次数，默认 10 次 */
    private int dailyLimit = 10;
}
