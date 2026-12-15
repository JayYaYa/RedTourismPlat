package com.jayyaya.redstoryplatform.module.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 发送短信验证码请求（含可选前置图形认证参数）。
 */
@Data
public class SmsSendRequest {

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "请输入正确的 11 位中国大陆手机号")
    private String phone;

    /** 图形认证流水号 */
    private String lotNumber;

    /** 图形认证输出信息 */
    private String captchaOutput;

    /** 图形认证通过凭证 */
    private String passToken;

    /** 图形认证生成时间戳 */
    private String genTime;
}
