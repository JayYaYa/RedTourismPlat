package com.jayyaya.redstoryplatform.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.common.BusinessException;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import com.jayyaya.redstoryplatform.common.Result;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * JWT 认证过滤器：从 Authorization: Bearer 解析注册用户或管理员身份，
 * 并校验 Redis 令牌版本号（主动吊销）及管理端 User-Agent 指纹。
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;
    private final ObjectMapper objectMapper;
    private final StringRedisTemplate stringRedisTemplate;

    public JwtAuthFilter(JwtTokenProvider jwtTokenProvider,
                         ObjectMapper objectMapper,
                         StringRedisTemplate stringRedisTemplate) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.objectMapper = objectMapper;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (StringUtils.hasText(header) && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            if (StringUtils.hasText(token)) {
                try {
                    Claims claims = jwtTokenProvider.parseAccessToken(token);
                    Long userId = Long.valueOf(claims.getSubject());
                    String username = claims.get(JwtTokenProvider.CLAIM_USERNAME, String.class);
                    String role = claims.get(JwtTokenProvider.CLAIM_ROLE, String.class);

                    verifyTokenVersion(userId, claims);
                    verifyAdminFingerprint(userId, role, claims, request);

                    ActorContext principal = new ActorContext(ActorType.USER, userId, username, role);
                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                            principal,
                            null,
                            List.of(new SimpleGrantedAuthority(role))
                    );
                    SecurityContextHolder.getContext().setAuthentication(auth);
                } catch (BusinessException ex) {
                    SecurityContextHolder.clearContext();
                    writeUnauthorized(response, ex.getCode(), ex.getMessage());
                    return;
                }
            }
        }
        filterChain.doFilter(request, response);
    }

    private void verifyTokenVersion(Long userId, Claims claims) {
        String verStr = stringRedisTemplate.opsForValue().get(JwtTokenProvider.TOKEN_VERSION_KEY_PREFIX + userId);
        if (!StringUtils.hasText(verStr)) {
            return;
        }
        try {
            long activeVer = Long.parseLong(verStr);
            long tokenVer = jwtTokenProvider.extractTokenVersion(claims);
            if (tokenVer < activeVer) {
                throw new BusinessException(ErrorCode.ACCESS_TOKEN_INVALID);
            }
        } catch (NumberFormatException ex) {
            log.warn("Redis 令牌版本号格式异常, userId={}, value={}", userId, verStr);
        }
    }

    private void verifyAdminFingerprint(Long userId, String role, Claims claims, HttpServletRequest request) {
        if (!"ROLE_ADMIN".equals(role)) {
            return;
        }
        String tokenUa = jwtTokenProvider.extractUaFingerprint(claims);
        if (!StringUtils.hasText(tokenUa)) {
            return;
        }
        String currentUa = JwtTokenProvider.computeUserAgentFingerprint(request.getHeader(HttpHeaders.USER_AGENT));
        if (!tokenUa.equals(currentUa)) {
            log.warn("管理端令牌 User-Agent 指纹不匹配，疑似跨端重放, userId={}, ip={}", userId, request.getRemoteAddr());
            throw new BusinessException(ErrorCode.ACCESS_TOKEN_INVALID);
        }
    }

    private void writeUnauthorized(HttpServletResponse response, int code, String message) throws IOException {
        response.setStatus(ErrorCode.ACCESS_TOKEN_INVALID.getHttpStatus().value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(code, message)));
    }
}
