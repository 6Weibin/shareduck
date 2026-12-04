package com.fileshare.server.chat;

import java.util.LinkedHashMap;
import java.util.Map;

import com.fileshare.server.private_share.PrivateConversationMessageResponse;
import com.fileshare.server.private_share.PrivateShareFileRecord;
import com.fileshare.server.private_share.PrivateTextMessageRecord;
import org.springframework.stereotype.Component;

/**
 * 聊天消息实时推送器，把已持久化的消息推送给在线收发双方。
 *
 * @author by AI.Coding
 */
@Component
public class PrivateChatNotifier {

    private final PrivateChatSessionRegistry sessionRegistry;

    /**
     * 创建聊天消息推送器。
     *
     * @param sessionRegistry WebSocket 会话注册表
     */
    public PrivateChatNotifier(PrivateChatSessionRegistry sessionRegistry) {
        this.sessionRegistry = sessionRegistry;
    }

    /**
     * 推送文本消息。
     *
     * @param record 已持久化的文本消息
     * @param excludeSessionId 不接收推送的发起会话 ID，可为 null
     */
    public void notifyText(PrivateTextMessageRecord record, String excludeSessionId) {
        sessionRegistry.sendToUser(record.getReceiverUserId(),
                messageEvent(PrivateConversationMessageResponse.fromText(record, record.getReceiverUserId())));
        sessionRegistry.sendToUser(record.getSenderUserId(),
                messageEvent(PrivateConversationMessageResponse.fromText(record, record.getSenderUserId())),
                excludeSessionId);
    }

    /**
     * 推送文件消息。
     *
     * @param record 已持久化的文件共享记录
     */
    public void notifyFile(PrivateShareFileRecord record) {
        sessionRegistry.sendToUser(record.getReceiverUserId(),
                messageEvent(PrivateConversationMessageResponse.fromFile(record, record.getReceiverUserId())));
        sessionRegistry.sendToUser(record.getSenderUserId(),
                messageEvent(PrivateConversationMessageResponse.fromFile(record, record.getSenderUserId())));
    }

    /**
     * 构建统一消息推送事件。
     *
     * @param message 消息响应
     * @return WebSocket 事件
     */
    private Map<String, Object> messageEvent(PrivateConversationMessageResponse message) {
        Map<String, Object> event = new LinkedHashMap<String, Object>();
        event.put("type", "message");
        event.put("message", message);
        return event;
    }
}
