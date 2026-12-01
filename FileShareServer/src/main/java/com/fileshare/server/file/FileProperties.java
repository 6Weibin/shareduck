package com.fileshare.server.file;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.unit.DataSize;

/**
 * 文件共享相关配置。
 *
 * @author by AI.Coding
 */
@Component
@ConfigurationProperties(prefix = "fileshare.file")
public class FileProperties implements InitializingBean {

    /**
     * 文件实体存储目录。
     */
    private String storageDir = "./data/uploads";

    /**
     * 单文件最大大小。
     */
    private DataSize maxSize = DataSize.ofGigabytes(2);

    /**
     * 公开共享文件保存分钟数。
     */
    private int publicRetentionMinutes = 7200;

    /**
     * 指定共享文件保存分钟数。
     */
    private int privateRetentionMinutes = 21600;

    /**
     * 过期清理任务间隔毫秒数。
     */
    private long cleanupIntervalMs = 60000L;

    /**
     * 单轮每类文件最大清理数量。
     */
    private int cleanupBatchSize = 100;

    /**
     * 允许上传的文件扩展名。
     */
    private List<String> allowedExtensions = new ArrayList<String>();

    /**
     * 返回文件存储目录。
     *
     * @return 文件存储目录
     */
    public String getStorageDir() {
        return storageDir;
    }

    /**
     * 设置文件存储目录。
     *
     * @param storageDir 文件存储目录
     */
    public void setStorageDir(String storageDir) {
        this.storageDir = storageDir;
    }

    /**
     * 返回单文件最大大小。
     *
     * @return 单文件最大大小
     */
    public DataSize getMaxSize() {
        return maxSize;
    }

    /**
     * 设置单文件最大大小。
     *
     * @param maxSize 单文件最大大小
     */
    public void setMaxSize(DataSize maxSize) {
        this.maxSize = maxSize;
    }

    /**
     * 返回公开共享文件保存分钟数。
     *
     * @return 公开共享文件保存分钟数
     */
    public int getPublicRetentionMinutes() {
        return publicRetentionMinutes;
    }

    /**
     * 设置公开共享文件保存分钟数。
     *
     * @param publicRetentionMinutes 公开共享文件保存分钟数
     */
    public void setPublicRetentionMinutes(int publicRetentionMinutes) {
        this.publicRetentionMinutes = publicRetentionMinutes;
    }

    /**
     * 返回指定共享文件保存分钟数。
     *
     * @return 指定共享文件保存分钟数
     */
    public int getPrivateRetentionMinutes() {
        return privateRetentionMinutes;
    }

    /**
     * 设置指定共享文件保存分钟数。
     *
     * @param privateRetentionMinutes 指定共享文件保存分钟数
     */
    public void setPrivateRetentionMinutes(int privateRetentionMinutes) {
        this.privateRetentionMinutes = privateRetentionMinutes;
    }

    /**
     * 返回清理任务间隔毫秒数。
     *
     * @return 清理任务间隔毫秒数
     */
    public long getCleanupIntervalMs() {
        return cleanupIntervalMs;
    }

    /**
     * 设置清理任务间隔毫秒数。
     *
     * @param cleanupIntervalMs 清理任务间隔毫秒数
     */
    public void setCleanupIntervalMs(long cleanupIntervalMs) {
        this.cleanupIntervalMs = cleanupIntervalMs;
    }

    /**
     * 返回单轮每类文件最大清理数量。
     *
     * @return 单轮每类文件最大清理数量
     */
    public int getCleanupBatchSize() {
        return cleanupBatchSize;
    }

    /**
     * 设置单轮每类文件最大清理数量。
     *
     * @param cleanupBatchSize 单轮每类文件最大清理数量
     */
    public void setCleanupBatchSize(int cleanupBatchSize) {
        this.cleanupBatchSize = cleanupBatchSize;
    }

    /**
     * 返回允许上传的扩展名。
     *
     * @return 允许上传的扩展名
     */
    public List<String> getAllowedExtensions() {
        return allowedExtensions;
    }

    /**
     * 设置允许上传的扩展名。
     *
     * @param allowedExtensions 允许上传的扩展名
     */
    public void setAllowedExtensions(List<String> allowedExtensions) {
        this.allowedExtensions = allowedExtensions;
    }

    /**
     * 校验文件保存和清理配置。
     */
    @Override
    public void afterPropertiesSet() {
        validatePositive(publicRetentionMinutes, "fileshare.file.public-retention-minutes");
        validatePositive(privateRetentionMinutes, "fileshare.file.private-retention-minutes");
        validatePositive(cleanupIntervalMs, "fileshare.file.cleanup-interval-ms");
        validatePositive(cleanupBatchSize, "fileshare.file.cleanup-batch-size");
    }

    /**
     * 校验配置值必须大于 0。
     *
     * @param value 配置值
     * @param propertyName 配置项名称
     */
    private void validatePositive(long value, String propertyName) {
        if (value <= 0) {
            throw new IllegalArgumentException(propertyName + " must be greater than 0");
        }
    }
}
