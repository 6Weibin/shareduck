package com.fileshare.server.admin;

import java.time.LocalDateTime;

/**
 * 管理端全量文件列表项。
 *
 * @author by AI.Coding
 */
public class AdminFileResponse {

    private Long id;
    private String name;
    private Long size;
    private String type;
    private String uploader;
    private String uploaderIpAddress;
    private String scope;
    private String recipientName;
    private String recipientIpAddress;
    private LocalDateTime uploadedAt;
    private LocalDateTime expiresAt;
    private Long downloads;
    private String downloadUrl;
    private String previewUrl;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Long getSize() {
        return size;
    }

    public void setSize(Long size) {
        this.size = size;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getUploader() {
        return uploader;
    }

    public void setUploader(String uploader) {
        this.uploader = uploader;
    }

    public String getUploaderIpAddress() {
        return uploaderIpAddress;
    }

    public void setUploaderIpAddress(String uploaderIpAddress) {
        this.uploaderIpAddress = uploaderIpAddress;
    }

    public String getScope() {
        return scope;
    }

    public void setScope(String scope) {
        this.scope = scope;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public void setRecipientName(String recipientName) {
        this.recipientName = recipientName;
    }

    public String getRecipientIpAddress() {
        return recipientIpAddress;
    }

    public void setRecipientIpAddress(String recipientIpAddress) {
        this.recipientIpAddress = recipientIpAddress;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }

    public void setUploadedAt(LocalDateTime uploadedAt) {
        this.uploadedAt = uploadedAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Long getDownloads() {
        return downloads;
    }

    public void setDownloads(Long downloads) {
        this.downloads = downloads;
    }

    public String getDownloadUrl() {
        return downloadUrl;
    }

    public void setDownloadUrl(String downloadUrl) {
        this.downloadUrl = downloadUrl;
    }

    public String getPreviewUrl() {
        return previewUrl;
    }

    public void setPreviewUrl(String previewUrl) {
        this.previewUrl = previewUrl;
    }
}
