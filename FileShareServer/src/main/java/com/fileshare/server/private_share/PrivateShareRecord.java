package com.fileshare.server.private_share;

import java.time.LocalDateTime;

/**
 * 点对点共享数据库记录。
 *
 * @author by AI.Coding
 */
public class PrivateShareRecord {

    private Long id;
    private Long fileId;
    private Long senderUserId;
    private Long receiverUserId;
    private LocalDateTime receiverReadAt;
    private LocalDateTime sharedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * 返回共享记录 ID。
     *
     * @return 共享记录 ID
     */
    public Long getId() {
        return id;
    }

    /**
     * 设置共享记录 ID。
     *
     * @param id 共享记录 ID
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * 返回文件 ID。
     *
     * @return 文件 ID
     */
    public Long getFileId() {
        return fileId;
    }

    /**
     * 设置文件 ID。
     *
     * @param fileId 文件 ID
     */
    public void setFileId(Long fileId) {
        this.fileId = fileId;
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
     * 返回接收方查看时间。
     *
     * @return 接收方查看时间
     */
    public LocalDateTime getReceiverReadAt() {
        return receiverReadAt;
    }

    /**
     * 设置接收方查看时间。
     *
     * @param receiverReadAt 接收方查看时间
     */
    public void setReceiverReadAt(LocalDateTime receiverReadAt) {
        this.receiverReadAt = receiverReadAt;
    }

    /**
     * 返回共享时间。
     *
     * @return 共享时间
     */
    public LocalDateTime getSharedAt() {
        return sharedAt;
    }

    /**
     * 设置共享时间。
     *
     * @param sharedAt 共享时间
     */
    public void setSharedAt(LocalDateTime sharedAt) {
        this.sharedAt = sharedAt;
    }

    /**
     * 返回创建时间。
     *
     * @return 创建时间
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * 设置创建时间。
     *
     * @param createdAt 创建时间
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * 返回更新时间。
     *
     * @return 更新时间
     */
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /**
     * 设置更新时间。
     *
     * @param updatedAt 更新时间
     */
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
