package com.fileshare.server.admin;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fileshare.server.user.ClientIpResolver;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 普通用户侧 IP 黑名单过滤器。
 *
 * @author by AI.Coding
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 30)
public class IpBlacklistFilter extends OncePerRequestFilter {

    private static final String[] PROTECTED_PREFIXES = {
            "/api/users", "/api/files", "/api/private-shares", "/ws/private-chat"
    };

    private final BlacklistService blacklistService;
    private final ClientIpResolver clientIpResolver;
    private final ObjectMapper objectMapper;

    public IpBlacklistFilter(BlacklistService blacklistService, ClientIpResolver clientIpResolver,
                             ObjectMapper objectMapper) {
        this.blacklistService = blacklistService;
        this.clientIpResolver = clientIpResolver;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = getPath(request);
        for (String prefix : PROTECTED_PREFIXES) {
            if (path.equals(prefix) || path.startsWith(prefix + "/")) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String ipAddress = clientIpResolver.resolve(request);
        if (blacklistService.isBlacklisted(ipAddress)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
            Map<String, Object> body = new LinkedHashMap<String, Object>();
            body.put("code", "IP_BLACKLISTED");
            body.put("message", "访问受限，该 IP 已被管理员加入黑名单");
            response.getWriter().write(objectMapper.writeValueAsString(body));
            return;
        }
        filterChain.doFilter(request, response);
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
