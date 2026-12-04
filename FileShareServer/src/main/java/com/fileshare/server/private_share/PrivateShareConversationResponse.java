package com.fileshare.server.private_share;

import java.time.LocalDateTime;

/**
 * 点对点共享会话摘要响应。
 *
 * @author by AI.Coding
 */
public class PrivateShareConversationResponse {

    private Long peerUserId;
    private String peerDisplayName;
    private String peerIpAddress;
    private LocalDateTime lastSharedAt;
    private String lastFileName;
    private String lastMessageType;
    private String lastMessagePreview;
    private Long unreadCount;

    /**
     * 根据会话记录创建响应。
     *
     * @param record 会话记录
     * @return 会话响应
     */
    public static PrivateShareConversationResponse from(PrivateShareConversationRecord record) {
        PrivateShareConversationResponse response = new PrivateShareConversationResponse();
        response.setPeerUserId(record.getPeerUserId());
        response.setPeerDisplayName(record.getPeerDisplayName());
        response.setPeerIpAddress(record.getPeerIpAddress());
        response.setLastSharedAt(record.getLastSharedAt());
        response.setLastFileName(record.getLastFileName());
        response.setLastMessageType(record.getLastMessageType());
        response.setLastMessagePreview(record.getLastMessagePreview());
        response.setUnreadCount(record.getUnreadCount());
        return response;
    }

    /**
     * 返回对方用户 ID。
     *
     * @return 对方用户 ID
     */
    public Long getPeerUserId() {
        return peerUserId;
    }

    /**
     * 设置对方用户 ID。
     *
     * @param peerUserId 对方用户 ID
     */
    public void setPeerUserId(Long peerUserId) {
        this.peerUserId = peerUserId;
    }

    /**
     * 返回对方展示名。
     *
     * @return 对方展示名
     */
    public String getPeerDisplayName() {
        return peerDisplayName;
    }

    /**
     * 设置对方展示名。
     *
     * @param peerDisplayName 对方展示名
     */
    public void setPeerDisplayName(String peerDisplayName) {
        this.peerDisplayName = peerDisplayName;
    }

    /**
     * 返回对方 IP。
     *
     * @return 对方 IP
     */
    public String getPeerIpAddress() {
        return peerIpAddress;
    }

    /**
     * 设置对方 IP。
     *
     * @param peerIpAddress 对方 IP
     */
    public void setPeerIpAddress(String peerIpAddress) {
        this.peerIpAddress = peerIpAddress;
    }

    /**
     * 返回最近共享时间。
     *
     * @return 最近共享时间
     */
    public LocalDateTime getLastSharedAt() {
        return lastSharedAt;
    }

    /**
     * 设置最近共享时间。
     *
     * @param lastSharedAt 最近共享时间
     */
    public void setLastSharedAt(LocalDateTime lastSharedAt) {
        this.lastSharedAt = lastSharedAt;
    }

    /**
     * 返回最近文件名。
     *
     * @return 最近文件名
     */
    public String getLastFileName() {
        return lastFileName;
    }

    /**
     * 设置最近文件名。
     *
     * @param lastFileName 最近文件名
     */
    public void setLastFileName(String lastFileName) {
        this.lastFileName = lastFileName;
    }

    /**
     * 返回最近消息类型。
     *
     * @return file 或 text，无消息时返回 null
     */
    public String getLastMessageType() {
        return lastMessageType;
    }

    /**
     * 设置最近消息类型。
     *
     * @param lastMessageType 最近消息类型
     */
    public void setLastMessageType(String lastMessageType) {
        this.lastMessageType = lastMessageType;
    }

    /**
     * 返回最近消息预览。
     *
     * @return 文件名或文本消息摘要，无消息时返回 null
     */
    public String getLastMessagePreview() {
        return lastMessagePreview;
    }

    /**
     * 设置最近消息预览。
     *
     * @param lastMessagePreview 最近消息预览
     */
    public void setLastMessagePreview(String lastMessagePreview) {
        this.lastMessagePreview = lastMessagePreview;
    }

    /**
     * 返回未读数量。
     *
     * @return 未读数量
     */
    public Long getUnreadCount() {
        return unreadCount;
    }

    /**
     * 设置未读数量。
     *
     * @param unreadCount 未读数量
     */
    public void setUnreadCount(Long unreadCount) {
        this.unreadCount = unreadCount;
    }
}
