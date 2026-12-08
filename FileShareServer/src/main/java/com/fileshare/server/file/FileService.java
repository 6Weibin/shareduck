package com.fileshare.server.file;

import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import javax.servlet.http.HttpServletRequest;

import com.fileshare.server.config.RuntimeSettings;
import com.fileshare.server.private_share.PrivateShareRepository;
import com.fileshare.server.user.UserRecord;
import com.fileshare.server.user.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * 共享文件业务服务。
 *
 * @author by AI.Coding
 */
@Service
public class FileService {

    private static final String CATEGORY_IMAGES = "images";
    private static final String CATEGORY_DOCUMENTS = "documents";
    private static final String CATEGORY_VIDEOS = "videos";
    private static final String CATEGORY_ARCHIVES = "archives";
    private static final String CATEGORY_OTHERS = "others";

    private final FileProperties fileProperties;
    private final FileRepository fileRepository;
    private final FileStorageService fileStorageService;
    private final PrivateShareRepository privateShareRepository;
    private final UserService userService;
    private final RuntimeSettings runtimeSettings;

    /**
     * 创建共享文件业务服务。
     *
     * @param fileProperties 文件配置
     * @param fileRepository 文件仓库
     * @param fileStorageService 文件存储服务
     * @param privateShareRepository 指定共享仓库
     * @param userService 用户业务服务
     * @param runtimeSettings 运行时设置
     */
    public FileService(FileProperties fileProperties, FileRepository fileRepository,
                       FileStorageService fileStorageService, PrivateShareRepository privateShareRepository,
                       UserService userService, RuntimeSettings runtimeSettings) {
        this.fileProperties = fileProperties;
        this.fileRepository = fileRepository;
        this.fileStorageService = fileStorageService;
        this.privateShareRepository = privateShareRepository;
        this.userService = userService;
        this.runtimeSettings = runtimeSettings;
    }

    /**
     * 上传共享文件。
     *
     * @param file 上传文件
     * @param request HTTP 请求
     * @return 文件响应对象
     */
    public SharedFileResponse upload(MultipartFile file, HttpServletRequest request) {
        UserRecord uploader = userService.getOrCreateCurrentUserRecord(request);
        SharedFileRecord created = createFileRecord(file, uploader);
        return SharedFileResponse.from(created);
    }

    /**
     * 创建文件元数据并保存实体文件，供公共上传和指定共享上传复用。
     *
     * @param file 上传文件
     * @param uploader 上传用户
     * @return 创建后的文件记录
     */
    public SharedFileRecord createFileRecord(MultipartFile file, UserRecord uploader) {
        return createFileRecord(file, uploader, fileProperties.getPublicRetentionMinutes());
    }

    /**
     * 创建带指定保存分钟数的文件元数据并保存实体文件。
     *
     * @param file 上传文件
     * @param uploader 上传用户
     * @param retentionMinutes 保存分钟数
     * @return 创建后的文件记录
     */
    public SharedFileRecord createFileRecord(MultipartFile file, UserRecord uploader, int retentionMinutes) {
        validateFilePresent(file);
        String originalName = normalizeOriginalName(file.getOriginalFilename());
        String uploadedExtension = resolveExtension(originalName);
        validateExtension(uploadedExtension);
        String safeOriginalName = originalName;
        String storageExtension = uploadedExtension;
        validateSize(file.getSize());

        StoredFile storedFile = fileStorageService.save(file, storageExtension);
        LocalDateTime now = LocalDateTime.now();
        SharedFileRecord record = new SharedFileRecord();
        record.setOriginalName(safeOriginalName);
        record.setStorageName(storedFile.getStorageName());
        record.setExtension(storageExtension);
        record.setContentType(file.getContentType());
        record.setSizeBytes(file.getSize());
        record.setCategory(resolveCategory(storageExtension));
        record.setUploaderUserId(uploader.getId());
        record.setUploaderIpAddress(uploader.getIpAddress());
        record.setDownloadCount(0L);
        record.setUploadedAt(now);
        // 文件有效期统一按分钟配置计算，便于短周期自动清理验证。
        record.setExpiresAt(now.plusMinutes(retentionMinutes));
        record.setCreatedAt(now);
        record.setUpdatedAt(now);
        return fileRepository.create(record);
    }

    /**
     * 查询共享文件列表。
     *
     * @return 文件响应列表
     */
    public List<SharedFileResponse> listFiles() {
        return fileRepository.findPublicFilesOrderByUploadedAtDesc().stream()
                .map(SharedFileResponse::from)
                .collect(Collectors.toList());
    }

    /**
     * 准备单文件下载。
     *
     * @param fileId 文件 ID
     * @return 单文件下载准备结果
     */
    public DownloadFile prepareDownload(Long fileId) {
        return preparePublicDownload(fileId);
    }

    /**
     * 准备公共文件下载。
     *
     * @param fileId 文件 ID
     * @return 单文件下载准备结果
     */
    public DownloadFile preparePublicDownload(Long fileId) {
        SharedFileRecord record = findExistingPublicFile(fileId);
        Path path = fileStorageService.resolveReadablePath(record.getStorageName());
        fileRepository.incrementDownloadCount(fileId);
        return new DownloadFile(record, path);
    }

    /**
     * 准备公共文件在线预览，预览不计入下载次数。
     *
     * @param fileId 文件 ID
     * @return 预览文件准备结果
     */
    public DownloadFile preparePreview(Long fileId) {
        SharedFileRecord record = findExistingPublicFile(fileId);
        Path path = fileStorageService.resolveReadablePath(record.getStorageName());
        return new DownloadFile(record, path);
    }

    /**
     * 准备批量 zip 下载。
     *
     * @param fileIds 文件 ID 列表
     * @return 批量下载计划
     */
    public BatchDownloadPlan prepareBatchDownload(List<Long> fileIds) {
        List<Long> normalizedIds = normalizeFileIds(fileIds);
        List<SharedFileRecord> records = fileRepository.findPublicByIds(normalizedIds);
        if (records.size() != normalizedIds.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Some files do not exist");
        }

        List<BatchDownloadFile> files = new ArrayList<BatchDownloadFile>();
        Set<String> usedEntryNames = new HashSet<String>();
        for (Long fileId : normalizedIds) {
            SharedFileRecord record = findRecord(records, fileId);
            Path path = fileStorageService.resolveReadablePath(record.getStorageName());
            String entryName = uniqueEntryName(record.getOriginalName(), usedEntryNames);
            files.add(new BatchDownloadFile(record, path, entryName));
        }

        // 所有元数据和文件可读性均已校验后再更新下载次数，避免失败请求污染统计。
        fileRepository.incrementDownloadCounts(normalizedIds);
        return new BatchDownloadPlan("fileshare-" + new SimpleDateFormat("yyyyMMddHHmmss").format(new Date()) + ".zip", files);
    }

    /**
     * 删除当前用户上传的文件。
     *
     * @param fileId 文件 ID
     * @param request HTTP 请求
     */
    @Transactional
    public void deleteOwnedFile(Long fileId, HttpServletRequest request) {
        UserRecord current = userService.getOrCreateCurrentUserRecord(request);
        SharedFileRecord record = findExistingFile(fileId);
        validateUploader(current, record);
        // 先删除实体文件，只有文件系统删除成功或文件已不存在时，才继续清理数据库记录。
        fileStorageService.deleteIfExists(record.getStorageName());
        privateShareRepository.deleteByFileId(record.getId());
        fileRepository.deleteById(record.getId());
    }

    /**
     * 管理员跨上传者删除任意文件。
     *
     * @param fileId 文件 ID
     */
    @Transactional
    public void deleteFileAsAdmin(Long fileId) {
        SharedFileRecord record = findExistingFile(fileId);
        fileStorageService.deleteIfExists(record.getStorageName());
        privateShareRepository.deleteByFileId(record.getId());
        fileRepository.deleteById(record.getId());
    }

    /**
     * 管理员下载任意文件，不受公开/私享归属限制。
     *
     * @param fileId 文件 ID
     * @return 下载准备结果
     */
    public DownloadFile prepareAdminDownload(Long fileId) {
        SharedFileRecord record = findExistingFile(fileId);
        Path path = fileStorageService.resolveReadablePath(record.getStorageName());
        fileRepository.incrementDownloadCount(fileId);
        return new DownloadFile(record, path);
    }

    /**
     * 管理员预览任意文件，不增加下载次数。
     *
     * @param fileId 文件 ID
     * @return 预览准备结果
     */
    public DownloadFile prepareAdminPreview(Long fileId) {
        SharedFileRecord record = findExistingFile(fileId);
        Path path = fileStorageService.resolveReadablePath(record.getStorageName());
        return new DownloadFile(record, path);
    }

    /**
     * 校验上传文件存在。
     *
     * @param file 上传文件
     */
    private void validateFilePresent(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is required");
        }
    }

    /**
     * 规范化原始文件名。
     *
     * @param originalFilename 原始文件名
     * @return 清理后的文件名
     */
    private String normalizeOriginalName(String originalFilename) {
        String cleaned = StringUtils.cleanPath(originalFilename == null ? "" : originalFilename);
        if (!StringUtils.hasText(cleaned) || cleaned.contains("..")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file name");
        }
        return cleaned;
    }

    /**
     * 解析文件扩展名。
     *
     * @param fileName 文件名
     * @return 小写扩展名
     */
    private String resolveExtension(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == fileName.length() - 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File extension is required");
        }
        return fileName.substring(dotIndex + 1).toLowerCase(Locale.ENGLISH);
    }

    /**
     * 校验扩展名是否在运行时上传白名单内。
     *
     * @param extension 文件扩展名
     */
    private void validateExtension(String extension) {
        if (!runtimeSettings.isAllowedExtension(extension)) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "不支持的文件类型（." + extension + "），请联系管理员");
        }
    }

    /**
     * 校验文件大小。
     *
     * @param size 文件大小
     */
    private void validateSize(long size) {
        if (size > fileProperties.getMaxSize().toBytes()) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "File is too large");
        }
    }

    /**
     * 根据扩展名解析文件分类。
     *
     * @param extension 文件扩展名
     * @return 文件分类
     */
    private String resolveCategory(String extension) {
        if (matches(extension, "png", "jpg", "jpeg", "gif", "webp", "svg")) {
            return CATEGORY_IMAGES;
        }
        if (matches(extension, "pdf", "doc", "docx", "txt", "md", "xls", "xlsx", "ppt", "pptx")) {
            return CATEGORY_DOCUMENTS;
        }
        if (matches(extension, "mp4", "mov", "avi", "mkv", "webm")) {
            return CATEGORY_VIDEOS;
        }
        if (matches(extension, "zip", "tar", "gz", "rar", "7z", "bz2")) {
            return CATEGORY_ARCHIVES;
        }
        return CATEGORY_OTHERS;
    }

    /**
     * 判断扩展名是否命中候选集合。
     *
     * @param extension 文件扩展名
     * @param candidates 候选扩展名
     * @return true 表示命中
     */
    private boolean matches(String extension, String... candidates) {
        for (String candidate : candidates) {
            if (candidate.equals(extension)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 查询存在的文件记录。
     *
     * @param fileId 文件 ID
     * @return 文件记录
     */
    private SharedFileRecord findExistingFile(Long fileId) {
        SharedFileRecord record = fileRepository.findById(fileId);
        if (record == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found");
        }
        return record;
    }

    /**
     * 校验当前用户是否为文件上传者。
     *
     * @param current 当前用户
     * @param record 文件记录
     */
    private void validateUploader(UserRecord current, SharedFileRecord record) {
        if (!current.getId().equals(record.getUploaderUserId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only uploader can delete this file");
        }
    }

    /**
     * 查询存在的公共文件记录。
     *
     * @param fileId 文件 ID
     * @return 文件记录
     */
    private SharedFileRecord findExistingPublicFile(Long fileId) {
        SharedFileRecord record = fileRepository.findPublicById(fileId);
        if (record == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found");
        }
        return record;
    }

    /**
     * 规范化批量下载文件 ID。
     *
     * @param fileIds 原始文件 ID 列表
     * @return 去重后的文件 ID 列表
     */
    private List<Long> normalizeFileIds(List<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fileIds is required");
        }
        LinkedHashSet<Long> normalizedIds = new LinkedHashSet<Long>();
        for (Long fileId : fileIds) {
            if (fileId != null) {
                normalizedIds.add(fileId);
            }
        }
        if (normalizedIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fileIds is required");
        }
        return new ArrayList<Long>(normalizedIds);
    }

    /**
     * 从记录列表中查找指定文件。
     *
     * @param records 文件记录列表
     * @param fileId 文件 ID
     * @return 文件记录
     */
    private SharedFileRecord findRecord(List<SharedFileRecord> records, Long fileId) {
        for (SharedFileRecord record : records) {
            if (record.getId().equals(fileId)) {
                return record;
            }
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found");
    }

    /**
     * 生成 zip 内不重复条目名。
     *
     * @param originalName 原始文件名
     * @param usedEntryNames 已使用条目名
     * @return 唯一条目名
     */
    private String uniqueEntryName(String originalName, Set<String> usedEntryNames) {
        String baseName = originalName;
        String extensionPart = "";
        int dotIndex = originalName.lastIndexOf('.');
        if (dotIndex > 0) {
            baseName = originalName.substring(0, dotIndex);
            extensionPart = originalName.substring(dotIndex);
        }
        String entryName = originalName;
        int index = 1;
        while (usedEntryNames.contains(entryName)) {
            entryName = baseName + " (" + index + ")" + extensionPart;
            index++;
        }
        usedEntryNames.add(entryName);
        return entryName;
    }
}
