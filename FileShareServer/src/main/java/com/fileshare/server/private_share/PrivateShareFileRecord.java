package com.fileshare.server.private_share;

import java.time.LocalDateTime;

import com.fileshare.server.file.SharedFileRecord;

/**
 * 点对点共享文件查询记录。
 *
 * @author by AI.Coding
 */
public class PrivateShareFileRecord {

    private Long shareId;
    private Long senderUserId;
    private String senderDisplayName;
    private String senderIpAddress;
    private Long receiverUserId;
    private String receiverDisplayName;
    private String receiverIpAddress;
    private LocalDateTime receiverReadAt;
    private LocalDateTime sharedAt;
    private SharedFileRecord fileRecord;

    /**
     * 返回共享记录 ID。
     *
     * @return 共享记录 ID
     */
    public Long getShareId() {
        return shareId;
    }

    /**
     * 设置共享记录 ID。
     *
     * @param shareId 共享记录 ID
     */
    public void setShareId(Long shareId) {
        this.shareId = shareId;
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
     * 返回文件记录。
     *
     * @return 文件记录
     */
    public SharedFileRecord getFileRecord() {
        return fileRecord;
    }

    /**
     * 设置文件记录。
     *
     * @param fileRecord 文件记录
     */
    public void setFileRecord(SharedFileRecord fileRecord) {
        this.fileRecord = fileRecord;
    }
}
