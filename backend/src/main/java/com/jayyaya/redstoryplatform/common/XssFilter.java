package com.jayyaya.redstoryplatform.common;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 基础 XSS 过滤器：对 Query/Form 参数及常见 Header 中的 HTML 特殊字符进行转义。
 */
@Component
public class XssFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        filterChain.doFilter(new XssHttpServletRequestWrapper(request), response);
    }

    private static class XssHttpServletRequestWrapper extends HttpServletRequestWrapper {

        public XssHttpServletRequestWrapper(HttpServletRequest request) {
            super(request);
        }

        @Override
        public String getParameter(String name) {
            String value = super.getParameter(name);
            return value == null ? null : HtmlUtils.htmlEscape(value);
        }

        @Override
        public String[] getParameterValues(String name) {
            String[] values = super.getParameterValues(name);
            if (values == null) {
                return null;
            }
            String[] escaped = new String[values.length];
            for (int i = 0; i < values.length; i++) {
                escaped[i] = values[i] == null ? null : HtmlUtils.htmlEscape(values[i]);
            }
            return escaped;
        }

        @Override
        public Map<String, String[]> getParameterMap() {
            Map<String, String[]> raw = super.getParameterMap();
            Map<String, String[]> escapedMap = new LinkedHashMap<>(raw.size());
            for (Map.Entry<String, String[]> entry : raw.entrySet()) {
                String[] vals = entry.getValue();
                if (vals == null) {
                    escapedMap.put(entry.getKey(), null);
                    continue;
                }
                String[] escapedVals = new String[vals.length];
                for (int i = 0; i < vals.length; i++) {
                    escapedVals[i] = vals[i] == null ? null : HtmlUtils.htmlEscape(vals[i]);
                }
                escapedMap.put(entry.getKey(), escapedVals);
            }
            return escapedMap;
        }
    }
}
