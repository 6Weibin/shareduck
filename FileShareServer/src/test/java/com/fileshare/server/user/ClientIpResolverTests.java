package com.fileshare.server.user;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 客户端 IP 解析器测试。
 *
 * @author by AI.Coding
 */
class ClientIpResolverTests {

    /**
     * 验证默认不信任代理 Header。
     */
    @Test
    void shouldIgnoreProxyHeadersByDefault() {
        UserProperties properties = new UserProperties();
        properties.setTrustProxyHeaders(false);
        ClientIpResolver resolver = new ClientIpResolver(properties);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "192.168.1.10");

        String ipAddress = resolver.resolve(request);

        // 默认只取 remoteAddr，避免客户端伪造 Header。
        assertThat(ipAddress).isEqualTo("10.0.0.1");
    }

    /**
     * 验证启用代理 Header 后优先读取 X-Forwarded-For。
     */
    @Test
    void shouldUseFirstForwardedForIpWhenProxyHeadersTrusted() {
        UserProperties properties = new UserProperties();
        properties.setTrustProxyHeaders(true);
        ClientIpResolver resolver = new ClientIpResolver(properties);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", " 192.168.1.10, 192.168.1.11 ");

        String ipAddress = resolver.resolve(request);

        // 多个代理 IP 只取第一个非空值作为用户身份。
        assertThat(ipAddress).isEqualTo("192.168.1.10");
    }

    /**
     * 验证启用代理 Header 后可回退到 X-Real-IP。
     */
    @Test
    void shouldFallbackToRealIpWhenForwardedForMissing() {
        UserProperties properties = new UserProperties();
        properties.setTrustProxyHeaders(true);
        ClientIpResolver resolver = new ClientIpResolver(properties);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Real-IP", " 192.168.1.12 ");

        String ipAddress = resolver.resolve(request);

        // X-Forwarded-For 不存在时使用 X-Real-IP。
        assertThat(ipAddress).isEqualTo("192.168.1.12");
    }
}
