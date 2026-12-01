package com.fileshare.server.file;

import java.time.LocalDateTime;

/**
 * 前端共享文件响应对象。
 *
 * @author by AI.Coding
 */
public class SharedFileResponse {

    private Long id;
    private String name;
    private Long size;
    private String type;
    private String uploader;
    private String uploaderIpAddress;
    private LocalDateTime uploadedAt;
    private Long downloads;
    private String downloadUrl;
    private String previewUrl;

    /**
     * 根据文件记录创建响应对象。
     *
     * @param record 文件记录
     * @return 文件响应对象
     */
    public static SharedFileResponse from(SharedFileRecord record) {
        SharedFileResponse response = new SharedFileResponse();
        response.setId(record.getId());
        response.setName(record.getOriginalName());
        response.setSize(record.getSizeBytes());
        response.setType(record.getCategory());
        response.setUploader(resolveUploader(record));
        response.setUploaderIpAddress(record.getUploaderIpAddress());
        response.setUploadedAt(record.getUploadedAt());
        response.setDownloads(record.getDownloadCount());
        response.setDownloadUrl("/api/files/" + record.getId() + "/download");
        // 图片和视频可直接复用下载地址做预览，其他文件不暴露预览地址。
        response.setPreviewUrl(isPreviewable(record) ? response.getDownloadUrl() : null);
        return response;
    }

    /**
     * 解析上传者展示名。
     *
     * @param record 文件记录
     * @return 上传者展示名
     */
    private static String resolveUploader(SharedFileRecord record) {
        return record.getUploaderDisplayName() == null || record.getUploaderDisplayName().trim().length() == 0
                ? record.getUploaderIpAddress()
                : record.getUploaderDisplayName();
    }

    /**
     * 判断文件是否可用于前端预览。
     *
     * @param record 文件记录
     * @return true 表示可预览
     */
    private static boolean isPreviewable(SharedFileRecord record) {
        return "images".equals(record.getCategory()) || "videos".equals(record.getCategory());
    }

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
    public String getName() {
        return name;
    }

    /**
     * 设置原始文件名。
     *
     * @param name 原始文件名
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
     * 返回上传者展示名。
     *
     * @return 上传者展示名
     */
    public String getUploader() {
        return uploader;
    }

    /**
     * 设置上传者展示名。
     *
     * @param uploader 上传者展示名
     */
    public void setUploader(String uploader) {
        this.uploader = uploader;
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
}
