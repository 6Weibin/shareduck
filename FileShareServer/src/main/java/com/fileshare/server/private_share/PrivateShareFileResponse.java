package com.fileshare.server.private_share;

import java.time.LocalDateTime;

import com.fileshare.server.file.SharedFileRecord;

/**
 * 点对点共享文件消息响应。
 *
 * @author by AI.Coding
 */
public class PrivateShareFileResponse {

    private Long id;
    private Long fileId;
    private String name;
    private Long size;
    private String type;
    private Long senderUserId;
    private String senderDisplayName;
    private Long receiverUserId;
    private String receiverDisplayName;
    private LocalDateTime sharedAt;
    private Long downloads;
    private String downloadUrl;
    private String previewUrl;
    private boolean mine;
    private boolean read;

    /**
     * 根据共享文件记录创建响应。
     *
     * @param record 共享文件记录
     * @param currentUserId 当前用户 ID
     * @return 文件消息响应
     */
    public static PrivateShareFileResponse from(PrivateShareFileRecord record, Long currentUserId) {
        SharedFileRecord file = record.getFileRecord();
        PrivateShareFileResponse response = new PrivateShareFileResponse();
        response.setId(record.getShareId());
        response.setFileId(file.getId());
        response.setName(file.getOriginalName());
        response.setSize(file.getSizeBytes());
        response.setType(file.getCategory());
        response.setSenderUserId(record.getSenderUserId());
        response.setSenderDisplayName(record.getSenderDisplayName());
        response.setReceiverUserId(record.getReceiverUserId());
        response.setReceiverDisplayName(record.getReceiverDisplayName());
        response.setSharedAt(record.getSharedAt());
        response.setDownloads(file.getDownloadCount());
        response.setDownloadUrl("/api/private-shares/files/" + record.getShareId() + "/download");
        response.setPreviewUrl(isPreviewable(file) ? response.getDownloadUrl() : null);
        response.setMine(record.getSenderUserId().equals(currentUserId));
        response.setRead(record.getSenderUserId().equals(currentUserId) || record.getReceiverReadAt() != null);
        return response;
    }

    /**
     * 判断文件是否可预览。
     *
     * @param record 文件记录
     * @return true 表示可预览
     */
    private static boolean isPreviewable(SharedFileRecord record) {
        return "images".equals(record.getCategory()) || "videos".equals(record.getCategory());
    }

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
     * 返回文件名。
     *
     * @return 文件名
     */
    public String getName() {
        return name;
    }

    /**
     * 设置文件名。
     *
     * @param name 文件名
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * 返回文件大小。
     *
     * @return 文件大小
     */
    public Long getSize() {
        return size;
    }

    /**
     * 设置文件大小。
     *
     * @param size 文件大小
     */
    public void setSize(Long size) {
        this.size = size;
    }

    /**
     * 返回文件分类。
     *
     * @return 文件分类
     */
    public String getType() {
        return type;
    }

    /**
     * 设置文件分类。
     *
     * @param type 文件分类
     */
    public void setType(String type) {
        this.type = type;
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
     * 返回下载次数。
     *
     * @return 下载次数
     */
    public Long getDownloads() {
        return downloads;
    }

    /**
     * 设置下载次数。
     *
     * @param downloads 下载次数
     */
    public void setDownloads(Long downloads) {
        this.downloads = downloads;
    }

    /**
     * 返回下载地址。
     *
     * @return 下载地址
     */
    public String getDownloadUrl() {
        return downloadUrl;
    }

    /**
     * 设置下载地址。
     *
     * @param downloadUrl 下载地址
     */
    public void setDownloadUrl(String downloadUrl) {
        this.downloadUrl = downloadUrl;
    }

    /**
     * 返回预览地址。
     *
     * @return 预览地址
     */
    public String getPreviewUrl() {
        return previewUrl;
    }

    /**
     * 设置预览地址。
     *
     * @param previewUrl 预览地址
     */
    public void setPreviewUrl(String previewUrl) {
        this.previewUrl = previewUrl;
    }

    /**
     * 返回是否当前用户发送。
     *
     * @return true 表示当前用户发送
     */
    public boolean isMine() {
        return mine;
    }

    /**
     * 设置是否当前用户发送。
     *
     * @param mine true 表示当前用户发送
     */
    public void setMine(boolean mine) {
        this.mine = mine;
    }

    /**
     * 返回当前用户是否已查看。
     *
     * @return true 表示已查看
     */
    public boolean isRead() {
        return read;
    }

    /**
     * 设置当前用户是否已查看。
     *
     * @param read true 表示已查看
     */
    public void setRead(boolean read) {
        this.read = read;
    }
}
