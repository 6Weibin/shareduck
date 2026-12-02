package com.fileshare.server.private_share;

import java.time.LocalDateTime;

import com.fileshare.server.file.SharedFileRecord;

/**
 * 点对点会话消息响应，文件消息与文本消息共用同一结构。
 *
 * @author by AI.Coding
 */
public class PrivateConversationMessageResponse {

    /**
     * 文件消息类型。
     */
    public static final String KIND_FILE = "file";

    /**
     * 文本消息类型。
     */
    public static final String KIND_TEXT = "text";

    private Long id;
    private String kind;
    private Long senderUserId;
    private String senderDisplayName;
    private Long receiverUserId;
    private String receiverDisplayName;
    private LocalDateTime sentAt;
    private boolean mine;
    private boolean read;
    private String content;
    private Long fileId;
    private String name;
    private Long size;
    private String type;
    private Long downloads;
    private String downloadUrl;
    private String previewUrl;

    /**
     * 根据文件共享记录创建文件消息响应。
     *
     * @param record 共享文件记录
     * @param currentUserId 当前用户 ID
     * @return 会话消息响应
     */
    public static PrivateConversationMessageResponse fromFile(PrivateShareFileRecord record, Long currentUserId) {
        SharedFileRecord file = record.getFileRecord();
        PrivateConversationMessageResponse response = new PrivateConversationMessageResponse();
        response.setId(record.getShareId());
        response.setKind(KIND_FILE);
        response.setSenderUserId(record.getSenderUserId());
        response.setSenderDisplayName(record.getSenderDisplayName());
        response.setReceiverUserId(record.getReceiverUserId());
        response.setReceiverDisplayName(record.getReceiverDisplayName());
        response.setSentAt(record.getSharedAt());
        response.setMine(record.getSenderUserId().equals(currentUserId));
        response.setRead(record.getSenderUserId().equals(currentUserId) || record.getReceiverReadAt() != null);
        response.setFileId(file.getId());
        response.setName(file.getOriginalName());
        response.setSize(file.getSizeBytes());
        response.setType(file.getCategory());
        response.setDownloads(file.getDownloadCount());
        response.setDownloadUrl("/api/private-shares/files/" + record.getShareId() + "/download");
        response.setPreviewUrl(isPreviewable(file)
                ? "/api/private-shares/files/" + record.getShareId() + "/preview" : null);
        return response;
    }

    /**
     * 根据文本消息记录创建文本消息响应。
     *
     * @param record 文本消息记录
     * @param currentUserId 当前用户 ID
     * @return 会话消息响应
     */
    public static PrivateConversationMessageResponse fromText(PrivateTextMessageRecord record, Long currentUserId) {
        PrivateConversationMessageResponse response = new PrivateConversationMessageResponse();
        response.setId(record.getId());
        response.setKind(KIND_TEXT);
        response.setSenderUserId(record.getSenderUserId());
        response.setSenderDisplayName(record.getSenderDisplayName());
        response.setReceiverUserId(record.getReceiverUserId());
        response.setReceiverDisplayName(record.getReceiverDisplayName());
        response.setSentAt(record.getSentAt());
        response.setMine(record.getSenderUserId().equals(currentUserId));
        response.setRead(record.getSenderUserId().equals(currentUserId) || record.getReceiverReadAt() != null);
        response.setContent(record.getContent());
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
     * 返回消息记录 ID。
     *
     * @return 消息记录 ID
     */
    public Long getId() {
        return id;
    }

    /**
     * 设置消息记录 ID。
     *
     * @param id 消息记录 ID
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * 返回消息类型。
     *
     * @return file 或 text
     */
    public String getKind() {
        return kind;
    }

    /**
     * 设置消息类型。
     *
     * @param kind 消息类型
     */
    public void setKind(String kind) {
        this.kind = kind;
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
     * 返回消息发送时间。
     *
     * @return 发送时间
     */
    public LocalDateTime getSentAt() {
        return sentAt;
    }

    /**
     * 设置消息发送时间。
     *
     * @param sentAt 发送时间
     */
    public void setSentAt(LocalDateTime sentAt) {
        this.sentAt = sentAt;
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

    /**
     * 返回文本消息正文。
     *
     * @return 文本消息正文，文件消息返回 null
     */
    public String getContent() {
        return content;
    }

    /**
     * 设置文本消息正文。
     *
     * @param content 文本消息正文
     */
    public void setContent(String content) {
        this.content = content;
    }

    /**
     * 返回文件 ID。
     *
     * @return 文件 ID，文本消息返回 null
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
     * @return 文件名，文本消息返回 null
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
     * @return 文件大小，文本消息返回 null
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
     * @return 文件分类，文本消息返回 null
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
     * 返回下载次数。
     *
     * @return 下载次数，文本消息返回 null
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
     * @return 下载地址，文本消息返回 null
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
     * @return 预览地址，不可预览或文本消息返回 null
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
}
