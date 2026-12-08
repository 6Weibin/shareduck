package com.fileshare.server.chat;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

/**
 * 点对点聊天 WebSocket 会话注册表。
 *
 * <p>会话保存在本机内存中，适用于当前单实例部署；多实例部署需要改为 Redis Pub/Sub 等跨节点广播。</p>
 *
 * @author by AI.Coding
 */
@Component
public class PrivateChatSessionRegistry {

    private static final Logger LOGGER = LoggerFactory.getLogger(PrivateChatSessionRegistry.class);

    private static final int SEND_TIME_LIMIT_MS = 10_000;
    private static final int SEND_BUFFER_SIZE_LIMIT = 512 * 1024;

    private final Map<Long, Map<String, WebSocketSession>> userSessions =
            new ConcurrentHashMap<Long, Map<String, WebSocketSession>>();
    private final ObjectMapper objectMapper;

    /**
     * 创建聊天会话注册表。
     *
     * @param objectMapper JSON 序列化器
     */
    public PrivateChatSessionRegistry(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 注册用户连接，同一用户支持多端/多标签页。
     *
     * @param userId 用户 ID
     * @param session 原始 WebSocket 会话
     */
    public void register(Long userId, WebSocketSession session) {
        // 装饰器保证并发写同一会话时串行发送，避免 Spring WebSocket 的并发写异常。
        WebSocketSession decoratedSession = new ConcurrentWebSocketSessionDecorator(
                session, SEND_TIME_LIMIT_MS, SEND_BUFFER_SIZE_LIMIT);
        userSessions.computeIfAbsent(userId, key -> new ConcurrentHashMap<String, WebSocketSession>())
                .put(session.getId(), decoratedSession);
    }

    /**
     * 注销用户连接。
     *
     * @param userId 用户 ID
     * @param sessionId 会话 ID
     */
    public void unregister(Long userId, String sessionId) {
        if (userId == null || sessionId == null) {
            return;
        }
        Map<String, WebSocketSession> sessions = userSessions.get(userId);
        if (sessions == null) {
            return;
        }
        sessions.remove(sessionId);
        if (sessions.isEmpty()) {
            userSessions.remove(userId, sessions);
        }
    }

    /**
     * 向指定用户的全部连接推送消息。
     *
     * @param userId 用户 ID
     * @param payload 消息体
     */
    public void sendToUser(Long userId, Object payload) {
        sendToUser(userId, payload, null);
    }

    /**
     * 向指定用户推送消息，可排除发起本次请求的会话。
     *
     * @param userId 用户 ID
     * @param payload 消息体
     * @param excludeSessionId 需要排除的会话 ID
     */
    public void sendToUser(Long userId, Object payload, String excludeSessionId) {
        if (userId == null) {
            return;
        }
        Map<String, WebSocketSession> sessions = userSessions.get(userId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        for (Map.Entry<String, WebSocketSession> entry : sessions.entrySet()) {
            if (excludeSessionId != null && excludeSessionId.equals(entry.getKey())) {
                continue;
            }
            sendToSession(entry.getValue(), payload);
        }
    }

    /**
     * 向单个会话推送消息。
     *
     * @param session WebSocket 会话
     * @param payload 消息体
     */
    public void sendToSession(WebSocketSession session, Object payload) {
        if (session == null || !session.isOpen()) {
            return;
        }
        try {
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
        } catch (JsonProcessingException ex) {
            LOGGER.warn("Failed to serialize websocket payload", ex);
        } catch (IOException | IllegalStateException ex) {
            // 单个连接异常不影响其他会话，前端会按重连策略恢复。
            LOGGER.debug("Failed to send websocket message, sessionId={}", session.getId(), ex);
            closeQuietly(session);
        }
    }

    /**
     * 关闭指定用户的全部连接，用于黑名单即时阻断。
     *
     * @param userId 用户 ID
     * @return 关闭的连接数
     */
    public int closeUserSessions(Long userId) {
        if (userId == null) {
            return 0;
        }
        Map<String, WebSocketSession> sessions = userSessions.remove(userId);
        if (sessions == null || sessions.isEmpty()) {
            return 0;
        }
        int closed = 0;
        for (WebSocketSession session : sessions.values()) {
            try {
                session.close(new CloseStatus(1008, "IP_BLACKLISTED"));
            } catch (IOException ignored) {
                // 连接已失效时无需二次处理。
            }
            closed++;
        }
        return closed;
    }

    /**
     * 静默关闭异常连接。
     *
     * @param session WebSocket 会话
     */
    private void closeQuietly(WebSocketSession session) {
        try {
            session.close(CloseStatus.SERVER_ERROR);
        } catch (IOException ignored) {
            // 连接已失效时无需二次处理。
        }
    }
}
