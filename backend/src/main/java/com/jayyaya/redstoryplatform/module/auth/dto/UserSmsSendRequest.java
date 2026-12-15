package com.jayyaya.redstoryplatform.module.auth.dto;

import lombok.Data;

/**
 * 已登录用户向当前绑定手机号发送验证码请求（含前置图形认证参数）。
 */
@Data
public class UserSmsSendRequest {

    private String lotNumber;
    private String captchaOutput;
    private String passToken;
    private String genTime;
}
