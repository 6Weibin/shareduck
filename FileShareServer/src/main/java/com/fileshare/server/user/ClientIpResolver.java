package com.fileshare.server.user;

import javax.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 客户端 IP 解析器。
 *
 * @author by AI.Coding
 */
@Component
public class ClientIpResolver {

    private static final String HEADER_X_FORWARDED_FOR = "X-Forwarded-For";
    private static final String HEADER_X_REAL_IP = "X-Real-IP";

    private final UserProperties userProperties;

    /**
     * 创建客户端 IP 解析器。
     *
     * @param userProperties 用户识别配置
     */
    public ClientIpResolver(UserProperties userProperties) {
        this.userProperties = userProperties;
    }

    /**
     * 从请求中解析客户端 IP。
     *
     * @param request HTTP 请求
     * @return 客户端 IP
     */
    public String resolve(HttpServletRequest request) {
        if (userProperties.isTrustProxyHeaders()) {
            String forwardedForIp = resolveForwardedFor(request.getHeader(HEADER_X_FORWARDED_FOR));
            if (StringUtils.hasText(forwardedForIp)) {
                return forwardedForIp.trim();
            }

            String realIp = request.getHeader(HEADER_X_REAL_IP);
            if (StringUtils.hasText(realIp)) {
                return realIp.trim();
            }
        }

        // 默认只信任 Servlet 容器提供的远端地址，避免伪造 Header 冒用身份。
        return request.getRemoteAddr() == null ? "" : request.getRemoteAddr().trim();
    }

    /**
     * 从 X-Forwarded-For 中提取第一个非空 IP。
     *
     * @param headerValue Header 原始值
     * @return 第一个非空 IP，未命中时返回 null
     */
    private String resolveForwardedFor(String headerValue) {
        if (!StringUtils.hasText(headerValue)) {
            return null;
        }
        String[] values = headerValue.split(",");
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }
}
