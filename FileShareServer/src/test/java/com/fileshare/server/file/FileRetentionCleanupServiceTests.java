package com.fileshare.server.file;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Comparator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 文件保存期限清理服务测试。
 *
 * @author by AI.Coding
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:file-retention-cleanup-tests;MODE=MySQL;DATABASE_TO_UPPER=false;DB_CLOSE_DELAY=-1",
        "fileshare.file.public-retention-minutes=3",
        "fileshare.file.private-retention-minutes=3",
        "fileshare.file.cleanup-interval-ms=60000",
        "fileshare.file.cleanup-batch-size=20"
})
class FileRetentionCleanupServiceTests {

    /**
     * 文件存储临时目录。
     */
    @TempDir
    static Path storageDir;

    /**
     * 清理服务。
     */
    @Autowired
    private FileRetentionCleanupService cleanupService;

    /**
     * JDBC 模板。
     */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 注册测试文件存储目录。
     *
     * @param registry 动态配置注册器
     */
    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("fileshare.file.storage-dir", () -> storageDir.toString());
    }

    /**
     * 每个测试前清理数据和存储目录。
     *
     * @throws Exception 清理异常
     */
    @BeforeEach
    void setUp() throws Exception {
        jdbcTemplate.update("DELETE FROM fs_private_message");
        jdbcTemplate.update("DELETE FROM fs_private_share");
        jdbcTemplate.update("DELETE FROM fs_file");
        jdbcTemplate.update("DELETE FROM fs_user");
        cleanStorageDir();
    }

    /**
     * 验证过期公开文件会删除实体和元数据。
     *
     * @throws Exception 测试异常
     */
    @Test
    void cleanupExpiredPublicFilesShouldDeleteContentAndMetadata() throws Exception {
        Long userId = createUser("10.1.0.1");
        Long fileId = createFile(userId, "public.txt", "public.txt", LocalDateTime.now().minusMinutes(1));
        Files.write(storageDir.resolve("public.txt"), "public".getBytes());

        int cleaned = cleanupService.cleanupExpiredPublicFiles(LocalDateTime.now());

        assertThat(cleaned).isEqualTo(1);
        assertThat(countRows("fs_file", fileId)).isZero();
        assertThat(Files.exists(storageDir.resolve("public.txt"))).isFalse();
    }

    /**
     * 验证过期指定共享文件会删除关系、元数据和实体。
     *
     * @throws Exception 测试异常
     */
    @Test
    void cleanupExpiredPrivateFilesShouldDeleteShareContentAndMetadata() throws Exception {
        Long senderId = createUser("10.1.0.2");
        Long receiverId = createUser("10.1.0.3");
        Long fileId = createFile(senderId, "private.txt", "private.txt", LocalDateTime.now().minusMinutes(1));
        createPrivateShare(fileId, senderId, receiverId);
        Files.write(storageDir.resolve("private.txt"), "private".getBytes());

        int cleaned = cleanupService.cleanupExpiredPrivateFiles(LocalDateTime.now());

        assertThat(cleaned).isEqualTo(1);
        assertThat(countRows("fs_private_share", fileId)).isZero();
        assertThat(countRows("fs_file", fileId)).isZero();
        assertThat(Files.exists(storageDir.resolve("private.txt"))).isFalse();
    }

    /**
     * 验证历史公开文件按上传时间参与清理。
     */
    @Test
    void cleanupShouldUseUploadedAtForHistoricPublicFiles() {
        Long userId = createUser("10.1.0.4");
        Long fileId = createHistoricFile(userId, "old.txt", "old.txt", LocalDateTime.now().minusMinutes(5));

        int cleaned = cleanupService.cleanupExpiredPublicFiles(LocalDateTime.now());

        assertThat(cleaned).isEqualTo(1);
        assertThat(countRows("fs_file", fileId)).isZero();
    }

    /**
     * 验证实体文件缺失时仍清理数据库。
     */
    @Test
    void cleanupShouldDeleteMetadataWhenContentIsMissing() {
        Long userId = createUser("10.1.0.5");
        Long fileId = createFile(userId, "missing.txt", "missing.txt", LocalDateTime.now().minusMinutes(1));

        int cleaned = cleanupService.cleanupExpiredPublicFiles(LocalDateTime.now());

        assertThat(cleaned).isEqualTo(1);
        assertThat(countRows("fs_file", fileId)).isZero();
    }

    /**
     * 验证实体删除失败时保留数据库且继续清理其他文件。
     *
     * @throws Exception 测试异常
     */
    @Test
    void cleanupShouldKeepFailedFileAndContinueOtherFiles() throws Exception {
        Long userId = createUser("10.1.0.6");
        Long blockedId = createFile(userId, "blocked", "blocked", LocalDateTime.now().minusMinutes(1));
        Long normalId = createFile(userId, "normal.txt", "normal.txt", LocalDateTime.now().minusMinutes(1));
        Files.createDirectories(storageDir.resolve("blocked").resolve("child"));
        Files.write(storageDir.resolve("normal.txt"), "normal".getBytes());

        int cleaned = cleanupService.cleanupExpiredPublicFiles(LocalDateTime.now());

        assertThat(cleaned).isEqualTo(1);
        assertThat(countRows("fs_file", blockedId)).isEqualTo(1);
        assertThat(countRows("fs_file", normalId)).isZero();
    }

    /**
     * 清空临时存储目录。
     *
     * @throws Exception 清理异常
     */
    private void cleanStorageDir() throws Exception {
        if (!Files.exists(storageDir)) {
            return;
        }
        Files.walk(storageDir)
                .filter(path -> !path.equals(storageDir))
                .sorted(Comparator.reverseOrder())
                .forEach(this::deletePath);
    }

    /**
     * 删除单个路径。
     *
     * @param path 路径
     */
    private void deletePath(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    /**
     * 创建测试用户。
     *
     * @param ipAddress 用户 IP
     * @return 用户 ID
     */
    private Long createUser(String ipAddress) {
        LocalDateTime now = LocalDateTime.now();
        jdbcTemplate.update(
                "INSERT INTO fs_user (ip_address, first_seen_at, last_seen_at, last_heartbeat_at, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                ipAddress, timestamp(now), timestamp(now), timestamp(now), timestamp(now), timestamp(now));
        return jdbcTemplate.queryForObject("SELECT id FROM fs_user WHERE ip_address = ?", Long.class, ipAddress);
    }

    /**
     * 创建带显式过期时间的测试文件。
     *
     * @param userId 上传用户 ID
     * @param originalName 原始文件名
     * @param storageName 存储文件名
     * @param expiresAt 过期时间
     * @return 文件 ID
     */
    private Long createFile(Long userId, String originalName, String storageName, LocalDateTime expiresAt) {
        LocalDateTime uploadedAt = LocalDateTime.now().minusMinutes(5);
        insertFile(userId, originalName, storageName, uploadedAt, expiresAt);
        return findFileId(storageName);
    }

    /**
     * 创建没有显式过期时间的历史测试文件。
     *
     * @param userId 上传用户 ID
     * @param originalName 原始文件名
     * @param storageName 存储文件名
     * @param uploadedAt 上传时间
     * @return 文件 ID
     */
    private Long createHistoricFile(Long userId, String originalName, String storageName, LocalDateTime uploadedAt) {
        insertFile(userId, originalName, storageName, uploadedAt, null);
        return findFileId(storageName);
    }

    /**
     * 插入测试文件。
     *
     * @param userId 上传用户 ID
     * @param originalName 原始文件名
     * @param storageName 存储文件名
     * @param uploadedAt 上传时间
     * @param expiresAt 过期时间
     */
    private void insertFile(Long userId, String originalName, String storageName,
                            LocalDateTime uploadedAt, LocalDateTime expiresAt) {
        jdbcTemplate.update(
                "INSERT INTO fs_file (original_name, storage_name, extension, content_type, size_bytes, category, uploader_user_id, uploader_ip_address, download_count, uploaded_at, expires_at, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                originalName, storageName, "txt", "text/plain", 1L, "documents", userId,
                "10.1.0.1", 0L, timestamp(uploadedAt), timestamp(expiresAt), timestamp(uploadedAt), timestamp(uploadedAt));
    }

    /**
     * 验证过期文本消息会按私享保留期清理，新消息保留。
     */
    @Test
    void cleanupExpiredPrivateMessagesShouldDeleteOnlyExpiredMessages() {
        Long senderId = createUser("10.1.0.6");
        Long receiverId = createUser("10.1.0.7");
        insertMessage(senderId, receiverId, "old-message", LocalDateTime.now().minusMinutes(4));
        insertMessage(senderId, receiverId, "fresh-message", LocalDateTime.now());

        int cleaned = cleanupService.cleanupExpiredPrivateMessages(LocalDateTime.now());

        assertThat(cleaned).isEqualTo(1);
        Integer remaining = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM fs_private_message", Integer.class);
        assertThat(remaining).isEqualTo(1);
        String content = jdbcTemplate.queryForObject("SELECT content FROM fs_private_message", String.class);
        assertThat(content).isEqualTo("fresh-message");
    }

    /**
     * 创建指定共享关系。
     *
     * @param fileId 文件 ID
     * @param senderId 发送方 ID
     * @param receiverId 接收方 ID
     */
    private void createPrivateShare(Long fileId, Long senderId, Long receiverId) {
        LocalDateTime now = LocalDateTime.now().minusMinutes(5);
        jdbcTemplate.update(
                "INSERT INTO fs_private_share (file_id, sender_user_id, receiver_user_id, shared_at, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                fileId, senderId, receiverId, timestamp(now), timestamp(now), timestamp(now));
    }

    /**
     * 插入测试文本消息。
     *
     * @param senderId 发送方 ID
     * @param receiverId 接收方 ID
     * @param content 消息正文
     * @param sentAt 发送时间
     */
    private void insertMessage(Long senderId, Long receiverId, String content, LocalDateTime sentAt) {
        jdbcTemplate.update(
                "INSERT INTO fs_private_message (sender_user_id, receiver_user_id, content, receiver_read_at, sent_at, created_at, updated_at) VALUES (?, ?, ?, NULL, ?, ?, ?)",
                senderId, receiverId, content, timestamp(sentAt), timestamp(sentAt), timestamp(sentAt));
    }

    /**
     * 查询文件 ID。
     *
     * @param storageName 存储文件名
     * @return 文件 ID
     */
    private Long findFileId(String storageName) {
        return jdbcTemplate.queryForObject("SELECT id FROM fs_file WHERE storage_name = ?", Long.class, storageName);
    }

    /**
     * 查询指定表中文件关联行数。
     *
     * @param tableName 表名
     * @param fileId 文件 ID
     * @return 行数
     */
    private Integer countRows(String tableName, Long fileId) {
        String column = "fs_file".equals(tableName) ? "id" : "file_id";
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + tableName + " WHERE " + column + " = ?",
                Integer.class, fileId);
    }

    /**
     * 转换时间戳。
     *
     * @param value Java 时间
     * @return JDBC 时间戳
     */
    private Timestamp timestamp(LocalDateTime value) {
        return value == null ? null : Timestamp.valueOf(value);
    }
}
