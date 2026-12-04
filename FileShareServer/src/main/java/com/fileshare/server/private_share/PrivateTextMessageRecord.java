package com.fileshare.server.private_share;

import java.time.LocalDateTime;

/**
 * 点对点文本消息数据库记录。
 *
 * @author by AI.Coding
 */
public class PrivateTextMessageRecord {

    private Long id;
    private Long senderUserId;
    private String senderDisplayName;
    private String senderIpAddress;
    private Long receiverUserId;
    private String receiverDisplayName;
    private String receiverIpAddress;
    private String content;
    private LocalDateTime receiverReadAt;
    private LocalDateTime sentAt;

    /**
     * 返回消息 ID。
     *
     * @return 消息 ID
     */
    public Long getId() {
        return id;
    }

    /**
     * 设置消息 ID。
     *
     * @param id 消息 ID
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * 返回发送方用户 ID。
     *
     * @return 发送方用户 ID
     */
    public Long getSenderUserId() {
        return senderUserId;
    }

    /**
     * 设置发送方用户 ID。
     *
     * @param senderUserId 发送方用户 ID
     */
    public void setSenderUserId(Long senderUserId) {
        this.senderUserId = senderUserId;
    }

    /**
     * 返回发送方展示名。
     *
     * @return 发送方展示名
     */
    public String getSenderDisplayName() {
        return senderDisplayName;
    }

    /**
     * 设置发送方展示名。
     *
     * @param senderDisplayName 发送方展示名
     */
    public void setSenderDisplayName(String senderDisplayName) {
        this.senderDisplayName = senderDisplayName;
    }

    /**
     * 返回发送方 IP。
     *
     * @return 发送方 IP
     */
    public String getSenderIpAddress() {
        return senderIpAddress;
    }

    /**
     * 设置发送方 IP。
     *
     * @param senderIpAddress 发送方 IP
     */
    public void setSenderIpAddress(String senderIpAddress) {
        this.senderIpAddress = senderIpAddress;
    }

    /**
     * 返回接收方用户 ID。
     *
     * @return 接收方用户 ID
     */
    public Long getReceiverUserId() {
        return receiverUserId;
    }

    /**
     * 设置接收方用户 ID。
     *
     * @param receiverUserId 接收方用户 ID
     */
    public void setReceiverUserId(Long receiverUserId) {
        this.receiverUserId = receiverUserId;
    }

    /**
     * 返回接收方展示名。
     *
     * @return 接收方展示名
     */
    public String getReceiverDisplayName() {
        return receiverDisplayName;
    }

    /**
     * 设置接收方展示名。
     *
     * @param receiverDisplayName 接收方展示名
     */
    public void setReceiverDisplayName(String receiverDisplayName) {
        this.receiverDisplayName = receiverDisplayName;
    }

    /**
     * 返回接收方 IP。
     *
     * @return 接收方 IP
     */
    public String getReceiverIpAddress() {
        return receiverIpAddress;
    }

    /**
     * 设置接收方 IP。
     *
     * @param receiverIpAddress 接收方 IP
     */
    public void setReceiverIpAddress(String receiverIpAddress) {
        this.receiverIpAddress = receiverIpAddress;
    }

    /**
     * 返回消息正文。
     *
     * @return 消息正文
     */
    public String getContent() {
        return content;
    }

    /**
     * 设置消息正文。
     *
     * @param content 消息正文
     */
    public void setContent(String content) {
        this.content = content;
    }

    /**
     * 返回接收方已读时间。
     *
     * @return 已读时间，未读时返回 null
     */
    public LocalDateTime getReceiverReadAt() {
        return receiverReadAt;
    }

    /**
     * 设置接收方已读时间。
     *
     * @param receiverReadAt 已读时间
     */
    public void setReceiverReadAt(LocalDateTime receiverReadAt) {
        this.receiverReadAt = receiverReadAt;
    }

    /**
     * 返回发送时间。
     *
     * @return 发送时间
     */
    public LocalDateTime getSentAt() {
        return sentAt;
    }

    /**
     * 设置发送时间。
     *
     * @param sentAt 发送时间
     */
    public void setSentAt(LocalDateTime sentAt) {
        this.sentAt = sentAt;
    }
}
