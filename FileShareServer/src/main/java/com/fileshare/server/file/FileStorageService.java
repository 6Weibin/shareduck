package com.fileshare.server.file;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * 本地文件存储服务。
 *
 * @author by AI.Coding
 */
@Service
public class FileStorageService {

    private final FileProperties fileProperties;

    /**
     * 创建本地文件存储服务。
     *
     * @param fileProperties 文件配置
     */
    public FileStorageService(FileProperties fileProperties) {
        this.fileProperties = fileProperties;
    }

    /**
     * 保存上传文件实体。
     *
     * @param file 上传文件
     * @param extension 文件扩展名
     * @return 存储文件信息
     */
    public StoredFile save(MultipartFile file, String extension) {
        Path storageDir = ensureStorageDir();
        String storageName = UUID.randomUUID().toString() + "." + extension;
        Path targetPath = storageDir.resolve(storageName).normalize();
        assertInsideStorageDir(storageDir, targetPath);
        try {
            // 文件实体只按内部 UUID 名保存，避免同名覆盖和特殊字符路径问题。
            file.transferTo(targetPath.toFile());
            return new StoredFile(storageName);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store uploaded file", ex);
        }
    }

    /**
     * 解析可读取文件路径。
     *
     * @param storageName 后端唯一存储文件名
     * @return 文件实体路径
     */
    public Path resolveReadablePath(String storageName) {
        Path storageDir = ensureStorageDir();
        Path path = storageDir.resolve(storageName).normalize();
        assertInsideStorageDir(storageDir, path);
        if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File content not found");
        }
        return path;
    }

    /**
     * 删除存储目录内的文件实体。
     *
     * @param storageName 后端唯一存储文件名
     * @return true 表示文件已不存在或删除成功
     */
    public boolean deleteIfExists(String storageName) {
        Path storageDir = ensureStorageDir();
        Path path = storageDir.resolve(storageName).normalize();
        assertInsideStorageDir(storageDir, path);
        try {
            // 过期清理允许实体文件已被手工删除，此时继续清理数据库残留。
            return Files.deleteIfExists(path) || !Files.exists(path);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to delete stored file", ex);
        }
    }

    /**
     * 确保存储目录可用。
     *
     * @return 标准化后的存储目录
     */
    public Path ensureStorageDir() {
        Path storageDir = Paths.get(fileProperties.getStorageDir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(storageDir);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Cannot create file storage directory", ex);
        }
        if (!Files.isDirectory(storageDir) || !Files.isWritable(storageDir)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "File storage directory is not writable");
        }
        return storageDir;
    }

    /**
     * 校验文件路径仍在存储目录内。
     *
     * @param storageDir 存储目录
     * @param path 文件路径
     */
    private void assertInsideStorageDir(Path storageDir, Path path) {
        if (!path.startsWith(storageDir)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file storage path");
        }
    }
}
