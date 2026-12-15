package com.jayyaya.redstoryplatform.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayyaya.redstoryplatform.common.ErrorCode;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthFilterTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ValueOperations<String, String> valueOps;
    @Mock
    private FilterChain filterChain;

    private JwtTokenProvider jwtTokenProvider;
    private JwtAuthFilter jwtAuthFilter;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("0123456789abcdef0123456789abcdef");
        properties.setAccessExpireSeconds(1800L);
        jwtTokenProvider = new JwtTokenProvider(properties);
        jwtAuthFilter = new JwtAuthFilter(jwtTokenProvider, new ObjectMapper(), stringRedisTemplate);
        lenient().when(stringRedisTemplate.opsForValue()).thenReturn(valueOps);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldRejectRevokedTokenWhenVersionIsBehindRedis() throws Exception {
        String token = jwtTokenProvider.createAccessToken(10001L, "learner01", "ROLE_USER", 1L, null);
        when(valueOps.get("auth:token_ver:10001")).thenReturn("2");

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertEquals(ErrorCode.ACCESS_TOKEN_INVALID.getHttpStatus().value(), response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    void shouldAllowValidUserTokenEvenIfUserAgentChanges() throws Exception {
        String token = jwtTokenProvider.createAccessToken(10001L, "learner01", "ROLE_USER", 2L, null);
        when(valueOps.get("auth:token_ver:10001")).thenReturn("2");

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        request.addHeader(HttpHeaders.USER_AGENT, "OtherClient/1.0");
        MockHttpServletResponse response = new MockHttpServletResponse();

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertEquals(200, response.getStatus());
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void shouldRejectAdminTokenWhenUserAgentFingerprintMismatches() throws Exception {
        String adminUaFp = JwtTokenProvider.computeUserAgentFingerprint("Mozilla/5.0 Chrome/130");
        String token = jwtTokenProvider.createAccessToken(1L, "admin", "ROLE_ADMIN", 0L, adminUaFp);
        when(valueOps.get("auth:token_ver:1")).thenReturn(null);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        request.addHeader(HttpHeaders.USER_AGENT, "curl/8.0");
        MockHttpServletResponse response = new MockHttpServletResponse();

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertEquals(ErrorCode.ACCESS_TOKEN_INVALID.getHttpStatus().value(), response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    void shouldAllowAdminTokenWhenUserAgentFingerprintMatches() throws Exception {
        String adminUa = "Mozilla/5.0 Chrome/130";
        String adminUaFp = JwtTokenProvider.computeUserAgentFingerprint(adminUa);
        String token = jwtTokenProvider.createAccessToken(1L, "admin", "ROLE_ADMIN", 0L, adminUaFp);
        when(valueOps.get("auth:token_ver:1")).thenReturn("0");

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        request.addHeader(HttpHeaders.USER_AGENT, adminUa);
        MockHttpServletResponse response = new MockHttpServletResponse();

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertEquals(200, response.getStatus());
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }
}
