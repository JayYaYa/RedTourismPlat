package com.jayyaya.redstoryplatform.module.auth.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 发送短信验证码响应。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SmsSendVO {

    private Integer cooldownSeconds;
    private Integer expireSeconds;
}
