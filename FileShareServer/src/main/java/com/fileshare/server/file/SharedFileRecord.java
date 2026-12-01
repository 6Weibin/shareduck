package com.fileshare.server.file;

import java.time.LocalDateTime;

/**
 * 共享文件数据库记录。
 *
 * @author by AI.Coding
 */
public class SharedFileRecord {

    private Long id;
    private String originalName;
    private String storageName;
    private String extension;
    private String contentType;
    private Long sizeBytes;
    private String category;
    private Long uploaderUserId;
    private String uploaderIpAddress;
    private String uploaderDisplayName;
    private Long downloadCount;
    private LocalDateTime uploadedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * 返回文件 ID。
     *
     * @return 文件 ID
     */
    public Long getId() {
        return id;
    }

    /**
     * 设置文件 ID。
     *
     * @param id 文件 ID
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * 返回原始文件名。
     *
     * @return 原始文件名
     */
    public String getOriginalName() {
        return originalName;
    }

    /**
     * 设置原始文件名。
     *
     * @param originalName 原始文件名
     */
    public void setOriginalName(String originalName) {
        this.originalName = originalName;
    }

    /**
     * 返回存储文件名。
     *
     * @return 存储文件名
     */
    public String getStorageName() {
        return storageName;
    }

    /**
     * 设置存储文件名。
     *
     * @param storageName 存储文件名
     */
    public void setStorageName(String storageName) {
        this.storageName = storageName;
    }

    /**
     * 返回文件扩展名。
     *
     * @return 文件扩展名
     */
    public String getExtension() {
        return extension;
    }

    /**
     * 设置文件扩展名。
     *
     * @param extension 文件扩展名
     */
    public void setExtension(String extension) {
        this.extension = extension;
    }

    /**
     * 返回 MIME 类型。
     *
     * @return MIME 类型
     */
    public String getContentType() {
        return contentType;
    }

    /**
     * 设置 MIME 类型。
     *
     * @param contentType MIME 类型
     */
    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    /**
     * 返回文件大小。
     *
     * @return 文件大小，单位字节
     */
    public Long getSizeBytes() {
        return sizeBytes;
    }

    /**
     * 设置文件大小。
     *
     * @param sizeBytes 文件大小，单位字节
     */
    public void setSizeBytes(Long sizeBytes) {
        this.sizeBytes = sizeBytes;
    }

    /**
     * 返回文件分类。
     *
     * @return 文件分类
     */
    public String getCategory() {
        return category;
    }

    /**
     * 设置文件分类。
     *
     * @param category 文件分类
     */
    public void setCategory(String category) {
        this.category = category;
    }

    /**
     * 返回上传者用户 ID。
     *
     * @return 上传者用户 ID
     */
    public Long getUploaderUserId() {
        return uploaderUserId;
    }

    /**
     * 设置上传者用户 ID。
     *
     * @param uploaderUserId 上传者用户 ID
     */
    public void setUploaderUserId(Long uploaderUserId) {
        this.uploaderUserId = uploaderUserId;
    }

    /**
     * 返回上传者 IP。
     *
     * @return 上传者 IP
     */
    public String getUploaderIpAddress() {
        return uploaderIpAddress;
    }

    /**
     * 设置上传者 IP。
     *
     * @param uploaderIpAddress 上传者 IP
     */
    public void setUploaderIpAddress(String uploaderIpAddress) {
        this.uploaderIpAddress = uploaderIpAddress;
    }

    /**
     * 返回上传者展示名。
     *
     * @return 上传者展示名
     */
    public String getUploaderDisplayName() {
        return uploaderDisplayName;
    }

    /**
     * 设置上传者展示名。
     *
     * @param uploaderDisplayName 上传者展示名
     */
    public void setUploaderDisplayName(String uploaderDisplayName) {
        this.uploaderDisplayName = uploaderDisplayName;
    }

    /**
     * 返回下载次数。
     *
     * @return 下载次数
     */
    public Long getDownloadCount() {
        return downloadCount;
    }

    /**
     * 设置下载次数。
     *
     * @param downloadCount 下载次数
     */
    public void setDownloadCount(Long downloadCount) {
        this.downloadCount = downloadCount;
    }

    /**
     * 返回上传时间。
     *
     * @return 上传时间
     */
    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }

    /**
     * 设置上传时间。
     *
     * @param uploadedAt 上传时间
     */
    public void setUploadedAt(LocalDateTime uploadedAt) {
        this.uploadedAt = uploadedAt;
    }

    /**
     * 返回文件过期时间。
     *
     * @return 文件过期时间
     */
    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    /**
     * 设置文件过期时间。
     *
     * @param expiresAt 文件过期时间
     */
    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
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
