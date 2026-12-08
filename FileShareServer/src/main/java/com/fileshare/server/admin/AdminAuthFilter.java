package com.fileshare.server.admin;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 管理接口 token 认证过滤器。
 *
 * @author by AI.Coding
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class AdminAuthFilter extends OncePerRequestFilter {

    public static final String TOKEN_HEADER = "X-Admin-Token";
    public static final String TOKEN_ATTRIBUTE = "fileshare.admin.token";
    private static final String LOGIN_PATH = "/api/admin/auth/login";

    private final AdminAuthService authService;
    private final ObjectMapper objectMapper;

    public AdminAuthFilter(AdminAuthService authService, ObjectMapper objectMapper) {
        this.authService = authService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = getPath(request);
        return !path.startsWith("/api/admin/")
                || "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        String path = getPath(request);
        if (LOGIN_PATH.equals(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = request.getHeader(TOKEN_HEADER);
        AdminSessionRecord session = authService.validate(token);
        if (session == null) {
            writeUnauthorized(response);
            return;
        }
        request.setAttribute(TOKEN_ATTRIBUTE, token);
        filterChain.doFilter(request, response);
    }

    private void writeUnauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("code", "ADMIN_UNAUTHORIZED");
        body.put("message", "登录已失效，请重新登录");
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }

    private String getPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && contextPath.length() > 0 && uri.startsWith(contextPath)) {
            return uri.substring(contextPath.length());
        }
        return uri;
    }
}
