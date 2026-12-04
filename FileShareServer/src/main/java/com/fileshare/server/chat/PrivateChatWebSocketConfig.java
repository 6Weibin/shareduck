package com.fileshare.server.chat;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * 点对点聊天 WebSocket 配置。
 *
 * @author by AI.Coding
 */
@Configuration
@EnableWebSocket
public class PrivateChatWebSocketConfig implements WebSocketConfigurer {

    /**
     * 聊天 WebSocket 路径。
     */
    public static final String CHAT_PATH = "/ws/private-chat";

    private final PrivateChatWebSocketHandler chatHandler;
    private final PrivateChatHandshakeInterceptor handshakeInterceptor;

    /**
     * 创建聊天 WebSocket 配置。
     *
     * @param chatHandler 聊天处理器
     * @param handshakeInterceptor 握手拦截器
     */
    public PrivateChatWebSocketConfig(PrivateChatWebSocketHandler chatHandler,
                                      PrivateChatHandshakeInterceptor handshakeInterceptor) {
        this.chatHandler = chatHandler;
        this.handshakeInterceptor = handshakeInterceptor;
    }

    /**
     * 注册聊天 WebSocket 端点。
     *
     * @param registry WebSocket 注册表
     */
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // 页面与接口同源部署；内网多端访问通过 allowedOriginPatterns 放行局域网地址。
        registry.addHandler(chatHandler, CHAT_PATH)
                .addInterceptors(handshakeInterceptor)
                .setAllowedOriginPatterns("*");
    }
}
