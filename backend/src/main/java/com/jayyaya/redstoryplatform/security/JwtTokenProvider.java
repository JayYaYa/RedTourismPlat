package com.jayyaya.redstoryplatform.security;

import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Date;
import java.util.HexFormat;

/**
 * JWT 签发与解析工具。
 */
@Component
public class JwtTokenProvider {

    public static final String CLAIM_USERNAME = "username";
    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_TOKEN_VERSION = "ver";
    public static final String CLAIM_UA_FINGERPRINT = "ua";
    public static final String TOKEN_VERSION_KEY_PREFIX = "auth:token_ver:";

    private final JwtProperties jwtProperties;

    public JwtTokenProvider(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
    }

    public String createAccessToken(Long userId, String username, String role) {
        return createAccessToken(userId, username, role, 0L, null);
    }

    public String createAccessToken(Long userId, String username, String role, long tokenVersion, String uaFingerprint) {
        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(jwtProperties.getAccessExpireSeconds());

        var builder = Jwts.builder()
                .subject(String.valueOf(userId))
                .claim(CLAIM_USERNAME, username)
                .claim(CLAIM_ROLE, role)
                .claim(CLAIM_TOKEN_VERSION, tokenVersion)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry));

        if (StringUtils.hasText(uaFingerprint)) {
            builder.claim(CLAIM_UA_FINGERPRINT, uaFingerprint);
        }

        return builder.signWith(getSigningKey()).compact();
    }

    public long extractTokenVersion(Claims claims) {
        Number version = claims.get(CLAIM_TOKEN_VERSION, Number.class);
        return version != null ? version.longValue() : 0L;
    }

    public String extractUaFingerprint(Claims claims) {
        return claims.get(CLAIM_UA_FINGERPRINT, String.class);
    }

    /**
     * 计算 User-Agent 摘要指纹（用于管理端令牌防跨端重放）。
     */
    public static String computeUserAgentFingerprint(String userAgent) {
        String normalized = StringUtils.hasText(userAgent) ? userAgent.trim() : "unknown";
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(normalized.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash).substring(0, 16);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 算法不可用", ex);
        }
    }

    public Claims parseAccessToken(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.ACCESS_TOKEN_INVALID);
        }
    }

    private SecretKey getSigningKey() {
        String secret = jwtProperties.getSecret();
        if (!StringUtils.hasText(secret) || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET 未配置或长度不足 32 字节");
        }
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
}
