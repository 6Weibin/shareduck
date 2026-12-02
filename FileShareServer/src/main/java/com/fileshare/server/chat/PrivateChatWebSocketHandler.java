package com.fileshare.server.chat;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fileshare.server.private_share.PrivateConversationMessageResponse;
import com.fileshare.server.private_share.PrivateShareReadResponse;
import com.fileshare.server.private_share.PrivateShareService;
import com.fileshare.server.private_share.PrivateTextMessageRecord;
import com.fileshare.server.user.UserRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.server.ResponseStatusException;

/**
 * 点对点聊天 WebSocket 处理器。
 *
 * <p>入站协议（JSON）：</p>
 * <ul>
 *     <li>发送文本：{"type":"send","peerUserId":2,"content":"hi","clientMessageId":"c1"}</li>
 *     <li>标记已读：{"type":"read","peerUserId":2}</li>
 *     <li>心跳：{"type":"ping"}</li>
 * </ul>
 * <p>出站事件：connected / message / sent / read / error / pong。</p>
 *
 * @author by AI.Coding
 */
@Component
public class PrivateChatWebSocketHandler extends TextWebSocketHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(PrivateChatWebSocketHandler.class);

    private static final int MAX_TEXT_MESSAGE_SIZE = 64 * 1024;

    private final PrivateShareService privateShareService;
    private final PrivateChatSessionRegistry sessionRegistry;
    private final PrivateChatNotifier chatNotifier;
    private final ObjectMapper objectMapper;

    /**
     * 创建聊天 WebSocket 处理器。
     *
     * @param privateShareService 点对点共享业务服务
     * @param sessionRegistry 会话注册表
     * @param chatNotifier 实时推送器
     * @param objectMapper JSON 序列化器
     */
    public PrivateChatWebSocketHandler(PrivateShareService privateShareService,
                                       PrivateChatSessionRegistry sessionRegistry,
                                       PrivateChatNotifier chatNotifier,
                                       ObjectMapper objectMapper) {
        this.privateShareService = privateShareService;
        this.sessionRegistry = sessionRegistry;
        this.chatNotifier = chatNotifier;
        this.objectMapper = objectMapper;
    }

    /**
     * 连接建立后注册会话并返回连接成功事件。
     *
     * @param session WebSocket 会话
     */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        session.setTextMessageSizeLimit(MAX_TEXT_MESSAGE_SIZE);
        UserRecord user = currentUser(session);
        if (user == null) {
            closeQuietly(session, CloseStatus.NOT_ACCEPTABLE);
            return;
        }
        sessionRegistry.register(user.getId(), session);
        Map<String, Object> connected = new LinkedHashMap<String, Object>();
        connected.put("type", "connected");
        connected.put("userId", user.getId());
        connected.put("serverTime", LocalDateTime.now().toString());
        sessionRegistry.sendToSession(session, connected);
    }

    /**
     * 处理客户端发送的 JSON 指令。
     *
     * @param session WebSocket 会话
     * @param message 文本消息
     */
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        UserRecord user = currentUser(session);
        if (user == null) {
            closeQuietly(session, CloseStatus.NOT_ACCEPTABLE);
            return;
        }
        JsonNode payload;
        try {
            payload = objectMapper.readTree(message.getPayload());
        } catch (IOException ex) {
            sendError(session, null, "Invalid message payload");
            return;
        }
        String type = payload.path("type").asText("");
        if ("send".equals(type)) {
            handleSend(session, user, payload);
        } else if ("read".equals(type)) {
            handleRead(session, user, payload);
        } else if ("ping".equals(type)) {
            Map<String, Object> pong = new LinkedHashMap<String, Object>();
            pong.put("type", "pong");
            sessionRegistry.sendToSession(session, pong);
        } else {
            sendError(session, null, "Unsupported message type");
        }
    }

    /**
     * 处理发送文本消息：先落库作为历史，再实时推送给双方。
     *
     * @param session 发起会话
     * @param user 当前用户
     * @param payload 请求体
     */
    private void handleSend(WebSocketSession session, UserRecord user, JsonNode payload) {
        String clientMessageId = textValue(payload, "clientMessageId");
        try {
            PrivateTextMessageRecord record = privateShareService.sendTextRecord(
                    user, longValue(payload, "peerUserId"), textValue(payload, "content"));
            chatNotifier.notifyText(record, session.getId());

            Map<String, Object> ack = new LinkedHashMap<String, Object>();
            ack.put("type", "sent");
            if (clientMessageId != null) {
                ack.put("clientMessageId", clientMessageId);
            }
            ack.put("message", PrivateConversationMessageResponse.fromText(record, user.getId()));
            sessionRegistry.sendToSession(session, ack);
        } catch (ResponseStatusException ex) {
            sendError(session, clientMessageId, resolveReason(ex));
        } catch (RuntimeException ex) {
            LOGGER.warn("Failed to send private chat message, userId={}", user.getId(), ex);
            sendError(session, clientMessageId, "Message send failed");
        }
    }

    /**
     * 处理已读上报：更新历史状态并通知对方。
     *
     * @param session 发起会话
     * @param user 当前用户
     * @param payload 请求体
     */
    private void handleRead(WebSocketSession session, UserRecord user, JsonNode payload) {
        try {
            Long peerUserId = longValue(payload, "peerUserId");
            PrivateShareReadResponse readResponse = privateShareService.markRead(user, peerUserId);
            Map<String, Object> event = new LinkedHashMap<String, Object>();
            event.put("type", "read");
            event.put("readerUserId", user.getId());
            event.put("peerUserId", peerUserId);
            event.put("unreadCount", readResponse.getUnreadCount());
            // 当前标签页回执、同用户其他标签页同步、对方已读回执。
            sessionRegistry.sendToSession(session, event);
            sessionRegistry.sendToUser(user.getId(), event, session.getId());
            sessionRegistry.sendToUser(peerUserId, event);
        } catch (ResponseStatusException ex) {
            sendError(session, null, resolveReason(ex));
        } catch (RuntimeException ex) {
            LOGGER.warn("Failed to mark private chat read, userId={}", user.getId(), ex);
            sendError(session, null, "Mark read failed");
        }
    }

    /**
     * 连接关闭后注销会话。
     *
     * @param session WebSocket 会话
     * @param status 关闭状态
     */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        UserRecord user = currentUser(session);
        if (user != null) {
            sessionRegistry.unregister(user.getId(), session.getId());
        }
    }

    /**
     * 传输异常时记录并关闭连接。
     *
     * @param session WebSocket 会话
     * @param exception 异常
     */
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        LOGGER.debug("Private chat transport error, sessionId={}", session.getId(), exception);
        closeQuietly(session, CloseStatus.SERVER_ERROR);
    }

    /**
     * 返回会话绑定的当前用户。
     *
     * @param session WebSocket 会话
     * @return 用户记录，缺失时返回 null
     */
    private UserRecord currentUser(WebSocketSession session) {
        Object user = session.getAttributes().get(PrivateChatHandshakeInterceptor.ATTR_USER);
        return user instanceof UserRecord ? (UserRecord) user : null;
    }

    /**
     * 发送错误事件。
     *
     * @param session WebSocket 会话
     * @param clientMessageId 客户端消息 ID
     * @param error 错误信息
     */
    private void sendError(WebSocketSession session, String clientMessageId, String error) {
        Map<String, Object> event = new LinkedHashMap<String, Object>();
        event.put("type", "error");
        if (clientMessageId != null) {
            event.put("clientMessageId", clientMessageId);
        }
        event.put("error", error);
        sessionRegistry.sendToSession(session, event);
    }

    /**
     * 读取字符串字段。
     *
     * @param payload 请求体
     * @param field 字段名
     * @return 字段值，缺失时返回 null
     */
    private String textValue(JsonNode payload, String field) {
        JsonNode node = payload.get(field);
        return node == null || node.isNull() ? null : node.asText();
    }

    /**
     * 读取长整型字段。
     *
     * @param payload 请求体
     * @param field 字段名
     * @return 字段值，缺失时返回 null
     */
    private Long longValue(JsonNode payload, String field) {
        JsonNode node = payload.get(field);
        return node == null || node.isNull() ? null : node.asLong();
    }

    /**
     * 提取业务异常原因。
     *
     * @param ex 业务异常
     * @return 错误信息
     */
    private String resolveReason(ResponseStatusException ex) {
        String reason = ex.getReason();
        if (reason != null && reason.length() > 0) {
            return reason;
        }
        HttpStatus status = ex.getStatus();
        return status == null ? "Request failed" : "Request failed: " + status.value();
    }

    /**
     * 静默关闭会话。
     *
     * @param session WebSocket 会话
     * @param status 关闭状态
     */
    private void closeQuietly(WebSocketSession session, CloseStatus status) {
        try {
            session.close(status);
        } catch (IOException ignored) {
            // 会话已关闭时无需处理。
        }
    }
}
