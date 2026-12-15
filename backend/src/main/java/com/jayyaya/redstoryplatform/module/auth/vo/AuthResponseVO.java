package com.jayyaya.redstoryplatform.module.auth.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 注册/登录响应（Tokens + UserProfileVO）。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponseVO {

    private TokensVO tokens;
    private UserProfileVO user;
}
