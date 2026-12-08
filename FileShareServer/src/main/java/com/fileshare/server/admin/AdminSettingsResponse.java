package com.fileshare.server.admin;

import java.util.ArrayList;
import java.util.List;

/**
 * 管理端设置响应。
 *
 * @author by AI.Coding
 */
public class AdminSettingsResponse {

    private List<String> allowedExtensions = new ArrayList<String>();
    private List<String> defaultExtensions = new ArrayList<String>();
    private int extensionCount;
    private int inactiveDays;
    private int defaultInactiveDays;
    private long maxFileSizeBytes;
    private long publicRetentionDays;
    private long privateRetentionDays;
    private long cleanupIntervalMs;
    private int cleanupBatchSize;

    public List<String> getAllowedExtensions() {
        return allowedExtensions;
    }

    public void setAllowedExtensions(List<String> allowedExtensions) {
        this.allowedExtensions = allowedExtensions;
    }

    public List<String> getDefaultExtensions() {
        return defaultExtensions;
    }

    public void setDefaultExtensions(List<String> defaultExtensions) {
        this.defaultExtensions = defaultExtensions;
    }

    public int getExtensionCount() {
        return extensionCount;
    }

    public void setExtensionCount(int extensionCount) {
        this.extensionCount = extensionCount;
    }

    public int getInactiveDays() {
        return inactiveDays;
    }

    public void setInactiveDays(int inactiveDays) {
        this.inactiveDays = inactiveDays;
    }

    public int getDefaultInactiveDays() {
        return defaultInactiveDays;
    }

    public void setDefaultInactiveDays(int defaultInactiveDays) {
        this.defaultInactiveDays = defaultInactiveDays;
    }

    public long getMaxFileSizeBytes() {
        return maxFileSizeBytes;
    }

    public void setMaxFileSizeBytes(long maxFileSizeBytes) {
        this.maxFileSizeBytes = maxFileSizeBytes;
    }

    public long getPublicRetentionDays() {
        return publicRetentionDays;
    }

    public void setPublicRetentionDays(long publicRetentionDays) {
        this.publicRetentionDays = publicRetentionDays;
    }

    public long getPrivateRetentionDays() {
        return privateRetentionDays;
    }

    public void setPrivateRetentionDays(long privateRetentionDays) {
        this.privateRetentionDays = privateRetentionDays;
    }

    public long getCleanupIntervalMs() {
        return cleanupIntervalMs;
    }

    public void setCleanupIntervalMs(long cleanupIntervalMs) {
        this.cleanupIntervalMs = cleanupIntervalMs;
    }

    public int getCleanupBatchSize() {
        return cleanupBatchSize;
    }

    public void setCleanupBatchSize(int cleanupBatchSize) {
        this.cleanupBatchSize = cleanupBatchSize;
    }
}
