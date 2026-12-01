package com.fileshare.server.file;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * 共享文件数据访问对象。
 *
 * @author by AI.Coding
 */
@Repository
public class FileRepository {

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<SharedFileRecord> rowMapper = new SharedFileRecordRowMapper();

    /**
     * 创建共享文件数据访问对象。
     *
     * @param jdbcTemplate JDBC 模板
     */
    public FileRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 创建共享文件记录。
     *
     * @param record 文件记录
     * @return 创建后的文件记录
     */
    public SharedFileRecord create(SharedFileRecord record) {
        jdbcTemplate.update(
                "INSERT INTO fs_file (original_name, storage_name, extension, content_type, size_bytes, category, uploader_user_id, uploader_ip_address, download_count, uploaded_at, expires_at, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                record.getOriginalName(),
                record.getStorageName(),
                record.getExtension(),
                record.getContentType(),
                record.getSizeBytes(),
                record.getCategory(),
                record.getUploaderUserId(),
                record.getUploaderIpAddress(),
                record.getDownloadCount(),
                Timestamp.valueOf(record.getUploadedAt()),
                toTimestamp(record.getExpiresAt()),
                Timestamp.valueOf(record.getCreatedAt()),
                Timestamp.valueOf(record.getUpdatedAt()));
        return findByStorageName(record.getStorageName());
    }

    /**
     * 查询所有文件，按上传时间倒序。
     *
     * @return 文件记录列表
     */
    public List<SharedFileRecord> findAllOrderByUploadedAtDesc() {
        return jdbcTemplate.query(selectSql() + " ORDER BY f.uploaded_at DESC, f.id DESC", rowMapper);
    }

    /**
     * 查询公共文件，按上传时间倒序。
     *
     * @return 公共文件记录列表
     */
    public List<SharedFileRecord> findPublicFilesOrderByUploadedAtDesc() {
        return jdbcTemplate.query(selectSql() + publicOnlySql() + " ORDER BY f.uploaded_at DESC, f.id DESC", rowMapper);
    }

    /**
     * 按 ID 查询文件。
     *
     * @param id 文件 ID
     * @return 文件记录，未命中返回 null
     */
    public SharedFileRecord findById(Long id) {
        List<SharedFileRecord> records = jdbcTemplate.query(selectSql() + " WHERE f.id = ?", rowMapper, id);
        return records.isEmpty() ? null : records.get(0);
    }

    /**
     * 按 ID 查询公共文件。
     *
     * @param id 文件 ID
     * @return 公共文件记录，未命中返回 null
     */
    public SharedFileRecord findPublicById(Long id) {
        List<SharedFileRecord> records = jdbcTemplate.query(selectSql() + publicOnlySql() + " AND f.id = ?", rowMapper, id);
        return records.isEmpty() ? null : records.get(0);
    }

    /**
     * 按 ID 列表查询文件。
     *
     * @param ids 文件 ID 列表
     * @return 文件记录列表
     */
    public List<SharedFileRecord> findByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> placeholders = new ArrayList<String>();
        for (int i = 0; i < ids.size(); i++) {
            placeholders.add("?");
        }
        String sql = selectSql() + " WHERE f.id IN (" + String.join(",", placeholders) + ")";
        return jdbcTemplate.query(sql, rowMapper, ids.toArray());
    }

    /**
     * 按 ID 列表查询公共文件。
     *
     * @param ids 文件 ID 列表
     * @return 公共文件记录列表
     */
    public List<SharedFileRecord> findPublicByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> placeholders = new ArrayList<String>();
        for (int i = 0; i < ids.size(); i++) {
            placeholders.add("?");
        }
        String sql = selectSql() + publicOnlySql() + " AND f.id IN (" + String.join(",", placeholders) + ")";
        return jdbcTemplate.query(sql, rowMapper, ids.toArray());
    }

    /**
     * 增加单个文件下载次数。
     *
     * @param id 文件 ID
     */
    public void incrementDownloadCount(Long id) {
        jdbcTemplate.update(
                "UPDATE fs_file SET download_count = download_count + 1, updated_at = ? WHERE id = ?",
                Timestamp.valueOf(LocalDateTime.now()),
                id);
    }

    /**
     * 批量增加文件下载次数。
     *
     * @param ids 文件 ID 列表
     */
    public void incrementDownloadCounts(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        for (Long id : ids) {
            // 当前批量下载数量通常较小，逐条更新保持实现简单清晰。
            incrementDownloadCount(id);
        }
    }

    /**
     * 更新文件过期时间。
     *
     * @param fileId 文件 ID
     * @param expiresAt 过期时间
     */
    public void updateExpiresAt(Long fileId, LocalDateTime expiresAt) {
        jdbcTemplate.update(
                "UPDATE fs_file SET expires_at = ?, updated_at = ? WHERE id = ?",
                toTimestamp(expiresAt),
                Timestamp.valueOf(LocalDateTime.now()),
                fileId);
    }

    /**
     * 查询过期公开文件。
     *
     * @param now 当前时间
     * @param fallbackBefore 历史文件兜底过期时间
     * @param limit 最大查询数量
     * @return 过期公开文件列表
     */
    public List<SharedFileRecord> findExpiredPublicFiles(LocalDateTime now, LocalDateTime fallbackBefore, int limit) {
        return jdbcTemplate.query(selectSql()
                        + publicOnlySql()
                        + " AND (f.expires_at <= ? OR (f.expires_at IS NULL AND f.uploaded_at <= ?)) "
                        + "ORDER BY f.uploaded_at ASC, f.id ASC LIMIT ?",
                rowMapper, Timestamp.valueOf(now), Timestamp.valueOf(fallbackBefore), limit);
    }

    /**
     * 删除文件元数据。
     *
     * @param fileId 文件 ID
     */
    public void deleteById(Long fileId) {
        jdbcTemplate.update("DELETE FROM fs_file WHERE id = ?", fileId);
    }

    /**
     * 清空文件表，仅供测试使用。
     */
    void deleteAll() {
        jdbcTemplate.update("DELETE FROM fs_file");
    }

    /**
     * 按存储文件名查询文件。
     *
     * @param storageName 存储文件名
     * @return 文件记录
     */
    private SharedFileRecord findByStorageName(String storageName) {
        List<SharedFileRecord> records = jdbcTemplate.query(selectSql() + " WHERE f.storage_name = ?", rowMapper, storageName);
        return records.isEmpty() ? null : records.get(0);
    }

    /**
     * 转换 Java 时间为 JDBC 时间戳。
     *
     * @param value Java 时间
     * @return JDBC 时间戳
     */
    private Timestamp toTimestamp(LocalDateTime value) {
        return value == null ? null : Timestamp.valueOf(value);
    }

    /**
     * 返回文件查询 SQL。
     *
     * @return 文件查询 SQL
     */
    private String selectSql() {
        return "SELECT f.*, COALESCE(u.remark_name, u.ip_address) AS uploader_display_name "
                + "FROM fs_file f LEFT JOIN fs_user u ON f.uploader_user_id = u.id";
    }

    /**
     * 返回公共文件过滤 SQL。
     *
     * @return 公共文件过滤 SQL
     */
    private String publicOnlySql() {
        return " WHERE NOT EXISTS (SELECT 1 FROM fs_private_share ps WHERE ps.file_id = f.id)";
    }

    /**
     * 共享文件记录映射器。
     *
     * @author by AI.Coding
     */
    private static class SharedFileRecordRowMapper implements RowMapper<SharedFileRecord> {

        /**
         * 将查询结果行转换为共享文件记录。
         *
         * @param rs 查询结果集
         * @param rowNum 行号
         * @return 共享文件记录
         * @throws SQLException SQL 异常
         */
        @Override
        public SharedFileRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
            SharedFileRecord record = new SharedFileRecord();
            record.setId(rs.getLong("id"));
            record.setOriginalName(rs.getString("original_name"));
            record.setStorageName(rs.getString("storage_name"));
            record.setExtension(rs.getString("extension"));
            record.setContentType(rs.getString("content_type"));
            record.setSizeBytes(rs.getLong("size_bytes"));
            record.setCategory(rs.getString("category"));
            record.setUploaderUserId(rs.getLong("uploader_user_id"));
            record.setUploaderIpAddress(rs.getString("uploader_ip_address"));
            record.setUploaderDisplayName(rs.getString("uploader_display_name"));
            record.setDownloadCount(rs.getLong("download_count"));
            record.setUploadedAt(toLocalDateTime(rs.getTimestamp("uploaded_at")));
            record.setExpiresAt(toLocalDateTime(rs.getTimestamp("expires_at")));
            record.setCreatedAt(toLocalDateTime(rs.getTimestamp("created_at")));
            record.setUpdatedAt(toLocalDateTime(rs.getTimestamp("updated_at")));
            return record;
        }

        /**
         * 将 JDBC 时间戳转换为 Java 时间。
         *
         * @param timestamp JDBC 时间戳
         * @return Java 时间
         */
        private LocalDateTime toLocalDateTime(Timestamp timestamp) {
            return timestamp == null ? null : timestamp.toLocalDateTime();
        }
    }
}
