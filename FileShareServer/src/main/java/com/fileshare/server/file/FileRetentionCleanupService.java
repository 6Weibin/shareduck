package com.fileshare.server.file;

import java.time.LocalDateTime;
import java.util.List;

import com.fileshare.server.private_share.PrivateShareFileRecord;
import com.fileshare.server.private_share.PrivateShareRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * 文件保存期限清理服务。
 *
 * @author by AI.Coding
 */
@Service
public class FileRetentionCleanupService {

    private static final Logger LOGGER = LoggerFactory.getLogger(FileRetentionCleanupService.class);

    private final FileProperties fileProperties;
    private final FileRepository fileRepository;
    private final PrivateShareRepository privateShareRepository;
    private final FileStorageService fileStorageService;

    /**
     * 创建文件保存期限清理服务。
     *
     * @param fileProperties 文件配置
     * @param fileRepository 文件仓库
     * @param privateShareRepository 指定共享仓库
     * @param fileStorageService 文件存储服务
     */
    public FileRetentionCleanupService(FileProperties fileProperties, FileRepository fileRepository,
                                       PrivateShareRepository privateShareRepository,
                                       FileStorageService fileStorageService) {
        this.fileProperties = fileProperties;
        this.fileRepository = fileRepository;
        this.privateShareRepository = privateShareRepository;
        this.fileStorageService = fileStorageService;
    }

    /**
     * 定时清理已到期的公开和指定共享文件。
     */
    @Scheduled(fixedDelayString = "${fileshare.file.cleanup-interval-ms:60000}",
            initialDelayString = "${fileshare.file.cleanup-interval-ms:60000}")
    public void cleanupExpiredFiles() {
        LocalDateTime now = LocalDateTime.now();
        int privateCount = cleanupExpiredPrivateFiles(now);
        int publicCount = cleanupExpiredPublicFiles(now);
        if (privateCount > 0 || publicCount > 0) {
            LOGGER.info("Cleaned expired files, private={}, public={}", privateCount, publicCount);
        }
    }

    /**
     * 清理过期公开共享文件。
     *
     * @param now 当前时间
     * @return 成功清理数量
     */
    public int cleanupExpiredPublicFiles(LocalDateTime now) {
        LocalDateTime fallbackBefore = now.minusMinutes(fileProperties.getPublicRetentionMinutes());
        List<SharedFileRecord> files = fileRepository.findExpiredPublicFiles(
                now, fallbackBefore, fileProperties.getCleanupBatchSize());
        int cleaned = 0;
        for (SharedFileRecord file : files) {
            if (cleanupPublicFile(file)) {
                cleaned++;
            }
        }
        return cleaned;
    }

    /**
     * 清理过期指定共享文件。
     *
     * @param now 当前时间
     * @return 成功清理数量
     */
    public int cleanupExpiredPrivateFiles(LocalDateTime now) {
        LocalDateTime fallbackBefore = now.minusMinutes(fileProperties.getPrivateRetentionMinutes());
        List<PrivateShareFileRecord> files = privateShareRepository.findExpiredPrivateFiles(
                now, fallbackBefore, fileProperties.getCleanupBatchSize());
        int cleaned = 0;
        for (PrivateShareFileRecord shareFile : files) {
            if (cleanupPrivateFile(shareFile)) {
                cleaned++;
            }
        }
        return cleaned;
    }

    /**
     * 清理单个公开共享文件。
     *
     * @param file 文件记录
     * @return true 表示清理成功
     */
    private boolean cleanupPublicFile(SharedFileRecord file) {
        try {
            fileStorageService.deleteIfExists(file.getStorageName());
            fileRepository.deleteById(file.getId());
            return true;
        } catch (RuntimeException ex) {
            LOGGER.warn("Failed to clean public file, fileId={}, storageName={}",
                    file.getId(), file.getStorageName(), ex);
            return false;
        }
    }

    /**
     * 清理单个指定共享文件。
     *
     * @param shareFile 指定共享文件记录
     * @return true 表示清理成功
     */
    private boolean cleanupPrivateFile(PrivateShareFileRecord shareFile) {
        SharedFileRecord file = shareFile.getFileRecord();
        try {
            fileStorageService.deleteIfExists(file.getStorageName());
            privateShareRepository.deleteByFileId(file.getId());
            fileRepository.deleteById(file.getId());
            return true;
        } catch (RuntimeException ex) {
            LOGGER.warn("Failed to clean private file, shareId={}, fileId={}",
                    shareFile.getShareId(), file.getId(), ex);
            return false;
        }
    }
}
