package com.fileshare.server.chat;

import java.util.Map;

import javax.servlet.http.HttpServletRequest;

import com.fileshare.server.admin.BlacklistService;
import com.fileshare.server.user.ClientIpResolver;
import com.fileshare.server.user.UserRecord;
import com.fileshare.server.user.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

/**
 * 聊天 WebSocket 握手拦截器，在握手阶段完成 IP 用户识别。
 *
 * @author by AI.Coding
 */
@Component
public class PrivateChatHandshakeInterceptor implements HandshakeInterceptor {

    /**
     * 会话属性中的当前用户。
     */
    public static final String ATTR_USER = "privateChatUser";

    private static final Logger LOGGER = LoggerFactory.getLogger(PrivateChatHandshakeInterceptor.class);

    private final ClientIpResolver clientIpResolver;
    private final UserService userService;
    private final BlacklistService blacklistService;

    /**
     * 创建聊天握手拦截器。
     *
     * @param clientIpResolver 客户端 IP 解析器
     * @param userService 用户服务
     * @param blacklistService 黑名单服务
     */
    public PrivateChatHandshakeInterceptor(ClientIpResolver clientIpResolver, UserService userService,
                                           BlacklistService blacklistService) {
        this.clientIpResolver = clientIpResolver;
        this.userService = userService;
        this.blacklistService = blacklistService;
    }

    /**
     * 握手前解析客户端 IP 并绑定用户，身份规则与 HTTP 接口保持一致。
     *
     * @param request 握手请求
     * @param response 握手响应
     * @param wsHandler WebSocket 处理器
     * @param attributes 会话属性
     * @return true 表示允许握手
     */
    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        if (!(request instanceof ServletServerHttpRequest)) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }
        try {
            HttpServletRequest servletRequest = ((ServletServerHttpRequest) request).getServletRequest();
            String ipAddress = clientIpResolver.resolve(servletRequest);
            if (!StringUtils.hasText(ipAddress)) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }
            // 过滤器和握手阶段双重校验，避免升级请求绕过普通接口拦截。
            if (blacklistService.isBlacklisted(ipAddress)) {
                response.setStatusCode(HttpStatus.FORBIDDEN);
                return false;
            }
            UserRecord user = userService.getOrCreateCurrentUserRecord(servletRequest);
            attributes.put(ATTR_USER, user);
            return true;
        } catch (RuntimeException ex) {
            LOGGER.warn("Rejected private chat handshake", ex);
            response.setStatusCode(HttpStatus.INTERNAL_SERVER_ERROR);
            return false;
        }
    }

    /**
     * 握手完成后无需额外处理。
     *
     * @param request 握手请求
     * @param response 握手响应
     * @param wsHandler WebSocket 处理器
     * @param exception 握手异常
     */
    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // 当前无额外握手后处理。
    }
}
