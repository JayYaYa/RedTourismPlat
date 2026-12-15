package com.jayyaya.redstoryplatform.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 阿里云号码认证-图形认证（H5 方案）配置属性，密钥均由环境变量注入。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.captcha")
public class CaptchaProperties {

    /** 是否启用前置图形/滑块校验 */
    private boolean enabled = false;

    /** 是否启用本地 Mock 模式（联调/测试跳过阿里云二次校验） */
    private boolean mockEnabled = false;

    /** 控制台图形认证方案编码 */
    private String schemeCode = "FG000000009809790007";

    /** 图形认证 appId（前端 initAlicom4 captchaId） */
    private String appId = "";

    /** 图形认证 appKey（服务端 HMAC-SHA256 签名密钥，严禁下发前端） */
    private String appKey = "";

    /** 阿里云图形认证二次校验接口地址 */
    private String validateUrl = "https://captcha.alicaptcha.com/validate";

    /** 前端 ct4.js SDK 资源路径 */
    private String sdkUrl = "/sdk/ct4.js";
}
