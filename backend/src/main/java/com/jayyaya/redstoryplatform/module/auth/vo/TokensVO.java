package com.jayyaya.redstoryplatform.module.auth.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 双令牌响应。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TokensVO {

    private String accessToken;
    private String refreshToken;
    private String tokenType;
    private long expiresIn;
}
