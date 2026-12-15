package com.jayyaya.redstoryplatform.module.auth.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 前端图形认证公开配置（严禁包含 appKey）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CaptchaConfigVO {

    private Boolean enabled;
    private Boolean mockEnabled;
    private String schemeCode;
    private String appId;
    private String sdkUrl;
}
