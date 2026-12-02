package com.fileshare.server.private_share;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fileshare.server.file.SharedFileRecord;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * 点对点共享数据访问对象。
 *
 * @author by AI.Coding
 */
@Repository
public class PrivateShareRepository {

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<PrivateShareFileRecord> fileRowMapper = new PrivateShareFileRecordRowMapper();

    /**
     * 创建点对点共享数据访问对象。
     *
     * @param jdbcTemplate JDBC 模板
     */
    public PrivateShareRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 创建点对点共享记录。
     *
     * @param record 共享记录
     * @return 创建后的共享文件记录
     */
    public PrivateShareFileRecord create(PrivateShareRecord record) {
        jdbcTemplate.update(
                "INSERT INTO fs_private_share (file_id, sender_user_id, receiver_user_id, receiver_read_at, shared_at, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
                record.getFileId(), record.getSenderUserId(), record.getReceiverUserId(),
                toTimestamp(record.getReceiverReadAt()), Timestamp.valueOf(record.getSharedAt()),
                Timestamp.valueOf(record.getCreatedAt()), Timestamp.valueOf(record.getUpdatedAt()));
        return findByFileId(record.getFileId());
    }

    /**
     * 查询当前用户的会话摘要。
     *
     * @param currentUserId 当前用户 ID
     * @return 会话摘要列表
     */
    public List<PrivateShareConversationRecord> findConversations(Long currentUserId) {
        List<PrivateShareFileRecord> files = findRelatedFiles(currentUserId);
        Map<Long, PrivateShareConversationRecord> conversations = new LinkedHashMap<Long, PrivateShareConversationRecord>();
        for (PrivateShareFileRecord file : files) {
            Long peerUserId = peerUserId(file, currentUserId);
            if (!conversations.containsKey(peerUserId)) {
                conversations.put(peerUserId, buildConversation(file, currentUserId));
            }
        }
        return new ArrayList<PrivateShareConversationRecord>(conversations.values());
    }

    /**
     * 查询两人会话文件。
     *
     * @param currentUserId 当前用户 ID
     * @param peerUserId 对方用户 ID
     * @return 会话文件列表
     */
    public List<PrivateShareFileRecord> findConversationFiles(Long currentUserId, Long peerUserId) {
        return jdbcTemplate.query(selectFileSql()
                        + " WHERE ((ps.sender_user_id = ? AND ps.receiver_user_id = ?) "
                        + "OR (ps.sender_user_id = ? AND ps.receiver_user_id = ?)) "
                        + "ORDER BY ps.shared_at ASC, ps.id ASC",
                fileRowMapper, currentUserId, peerUserId, peerUserId, currentUserId);
    }

    /**
     * 查询当前用户可访问的共享文件。
     *
     * @param shareId 共享记录 ID
     * @param currentUserId 当前用户 ID
     * @return 共享文件记录，未命中返回 null
     */
    public PrivateShareFileRecord findAccessibleShare(Long shareId, Long currentUserId) {
        List<PrivateShareFileRecord> records = jdbcTemplate.query(selectFileSql()
                        + " WHERE ps.id = ? AND (ps.sender_user_id = ? OR ps.receiver_user_id = ?)",
                fileRowMapper, shareId, currentUserId, currentUserId);
        return records.isEmpty() ? null : records.get(0);
    }

    /**
     * 标记当前用户接收的对方文件为已读。
     *
     * @param currentUserId 当前用户 ID
     * @param peerUserId 对方用户 ID
     * @param readAt 已读时间
     * @return 更新行数
     */
    public int markRead(Long currentUserId, Long peerUserId, LocalDateTime readAt) {
        return jdbcTemplate.update(
                "UPDATE fs_private_share SET receiver_read_at = ?, updated_at = ? WHERE receiver_user_id = ? AND sender_user_id = ? AND receiver_read_at IS NULL",
                Timestamp.valueOf(readAt), Timestamp.valueOf(readAt), currentUserId, peerUserId);
    }

    /**
     * 查询当前用户对某个用户的未读数量。
     *
     * @param currentUserId 当前用户 ID
     * @param peerUserId 对方用户 ID
     * @return 未读数量
     */
    public long countUnread(Long currentUserId, Long peerUserId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM fs_private_share WHERE receiver_user_id = ? AND sender_user_id = ? AND receiver_read_at IS NULL",
                Long.class, currentUserId, peerUserId);
        return count == null ? 0L : count;
    }

    /**
     * 判断文件是否已经绑定私有共享记录。
     *
     * @param fileId 文件 ID
     * @return true 表示存在私有共享记录
     */
    public boolean existsByFileId(Long fileId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM fs_private_share WHERE file_id = ?",
                Long.class, fileId);
        return count != null && count > 0;
    }

    /**
     * 查询过期指定共享文件。
     *
     * @param now 当前时间
     * @param fallbackBefore 历史文件兜底过期时间
     * @param limit 最大查询数量
     * @return 过期指定共享文件列表
     */
    public List<PrivateShareFileRecord> findExpiredPrivateFiles(LocalDateTime now, LocalDateTime fallbackBefore, int limit) {
        return jdbcTemplate.query(selectFileSql()
                        + " WHERE f.expires_at <= ? OR (f.expires_at IS NULL AND f.uploaded_at <= ?) "
                        + "ORDER BY f.uploaded_at ASC, f.id ASC LIMIT ?",
                fileRowMapper, Timestamp.valueOf(now), Timestamp.valueOf(fallbackBefore), limit);
    }

    /**
     * 按文件 ID 删除指定共享关系。
     *
     * @param fileId 文件 ID
     */
    public void deleteByFileId(Long fileId) {
        jdbcTemplate.update("DELETE FROM fs_private_share WHERE file_id = ?", fileId);
    }

    /**
     * 清空私有共享表，仅供测试使用。
     */
    void deleteAll() {
        jdbcTemplate.update("DELETE FROM fs_private_share");
    }

    /**
     * 按文件 ID 查询共享记录。
     *
     * @param fileId 文件 ID
     * @return 共享文件记录
     */
    private PrivateShareFileRecord findByFileId(Long fileId) {
        List<PrivateShareFileRecord> records = jdbcTemplate.query(selectFileSql() + " WHERE ps.file_id = ?", fileRowMapper, fileId);
        return records.isEmpty() ? null : records.get(0);
    }

    /**
     * 查询当前用户相关的所有共享文件。
     *
     * @param currentUserId 当前用户 ID
     * @return 共享文件列表
     */
    private List<PrivateShareFileRecord> findRelatedFiles(Long currentUserId) {
        return jdbcTemplate.query(selectFileSql()
                        + " WHERE ps.sender_user_id = ? OR ps.receiver_user_id = ? "
                        + "ORDER BY ps.shared_at DESC, ps.id DESC",
                fileRowMapper, currentUserId, currentUserId);
    }

    /**
     * 构建会话摘要。
     *
     * @param file 最新共享文件
     * @param currentUserId 当前用户 ID
     * @return 会话摘要
     */
    private PrivateShareConversationRecord buildConversation(PrivateShareFileRecord file, Long currentUserId) {
        PrivateShareConversationRecord record = new PrivateShareConversationRecord();
        record.setPeerUserId(peerUserId(file, currentUserId));
        record.setPeerDisplayName(peerDisplayName(file, currentUserId));
        record.setPeerIpAddress(peerIpAddress(file, currentUserId));
        record.setLastSharedAt(file.getSharedAt());
        record.setLastFileName(file.getFileRecord().getOriginalName());
        record.setLastMessageType(PrivateConversationMessageResponse.KIND_FILE);
        record.setLastMessagePreview(file.getFileRecord().getOriginalName());
        record.setUnreadCount(countUnread(currentUserId, record.getPeerUserId()));
        return record;
    }

    /**
     * 返回对方用户 ID。
     *
     * @param file 共享文件
     * @param currentUserId 当前用户 ID
     * @return 对方用户 ID
     */
    private Long peerUserId(PrivateShareFileRecord file, Long currentUserId) {
        return file.getSenderUserId().equals(currentUserId) ? file.getReceiverUserId() : file.getSenderUserId();
    }

    /**
     * 返回对方展示名。
     *
     * @param file 共享文件
     * @param currentUserId 当前用户 ID
     * @return 对方展示名
     */
    private String peerDisplayName(PrivateShareFileRecord file, Long currentUserId) {
        return file.getSenderUserId().equals(currentUserId) ? file.getReceiverDisplayName() : file.getSenderDisplayName();
    }

    /**
     * 返回对方 IP。
     *
     * @param file 共享文件
     * @param currentUserId 当前用户 ID
     * @return 对方 IP
     */
    private String peerIpAddress(PrivateShareFileRecord file, Long currentUserId) {
        return file.getSenderUserId().equals(currentUserId) ? file.getReceiverIpAddress() : file.getSenderIpAddress();
    }

    /**
     * 返回共享文件查询 SQL。
     *
     * @return 共享文件查询 SQL
     */
    private String selectFileSql() {
        return "SELECT ps.id AS ps_id, ps.sender_user_id, ps.receiver_user_id, ps.receiver_read_at, ps.shared_at, "
                + "f.*, COALESCE(fu.remark_name, fu.ip_address) AS uploader_display_name, "
                + "COALESCE(su.remark_name, su.ip_address) AS sender_display_name, su.ip_address AS sender_ip_address, "
                + "COALESCE(ru.remark_name, ru.ip_address) AS receiver_display_name, ru.ip_address AS receiver_ip_address "
                + "FROM fs_private_share ps "
                + "JOIN fs_file f ON ps.file_id = f.id "
                + "LEFT JOIN fs_user fu ON f.uploader_user_id = fu.id "
                + "JOIN fs_user su ON ps.sender_user_id = su.id "
                + "JOIN fs_user ru ON ps.receiver_user_id = ru.id";
    }

    /**
     * 转换时间戳。
     *
     * @param value Java 时间
     * @return JDBC 时间戳
     */
    private Timestamp toTimestamp(LocalDateTime value) {
        return value == null ? null : Timestamp.valueOf(value);
    }

    /**
     * 点对点共享文件映射器。
     *
     * @author by AI.Coding
     */
    private static class PrivateShareFileRecordRowMapper implements RowMapper<PrivateShareFileRecord> {

        /**
         * 将查询结果行转换为共享文件记录。
         *
         * @param rs 查询结果集
         * @param rowNum 行号
         * @return 共享文件记录
         * @throws SQLException SQL 异常
         */
        @Override
        public PrivateShareFileRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
            PrivateShareFileRecord record = new PrivateShareFileRecord();
            record.setShareId(rs.getLong("ps_id"));
            record.setSenderUserId(rs.getLong("sender_user_id"));
            record.setSenderDisplayName(rs.getString("sender_display_name"));
            record.setSenderIpAddress(rs.getString("sender_ip_address"));
            record.setReceiverUserId(rs.getLong("receiver_user_id"));
            record.setReceiverDisplayName(rs.getString("receiver_display_name"));
            record.setReceiverIpAddress(rs.getString("receiver_ip_address"));
            record.setReceiverReadAt(toLocalDateTime(rs.getTimestamp("receiver_read_at")));
            record.setSharedAt(toLocalDateTime(rs.getTimestamp("shared_at")));
            record.setFileRecord(mapFile(rs));
            return record;
        }

        /**
         * 映射文件记录。
         *
         * @param rs 查询结果集
         * @return 文件记录
         * @throws SQLException SQL 异常
         */
        private SharedFileRecord mapFile(ResultSet rs) throws SQLException {
            SharedFileRecord file = new SharedFileRecord();
            file.setId(rs.getLong("id"));
            file.setOriginalName(rs.getString("original_name"));
            file.setStorageName(rs.getString("storage_name"));
            file.setExtension(rs.getString("extension"));
            file.setContentType(rs.getString("content_type"));
            file.setSizeBytes(rs.getLong("size_bytes"));
            file.setCategory(rs.getString("category"));
            file.setUploaderUserId(rs.getLong("uploader_user_id"));
            file.setUploaderIpAddress(rs.getString("uploader_ip_address"));
            file.setUploaderDisplayName(rs.getString("uploader_display_name"));
            file.setDownloadCount(rs.getLong("download_count"));
            file.setUploadedAt(toLocalDateTime(rs.getTimestamp("uploaded_at")));
            file.setExpiresAt(toLocalDateTime(rs.getTimestamp("expires_at")));
            file.setCreatedAt(toLocalDateTime(rs.getTimestamp("created_at")));
            file.setUpdatedAt(toLocalDateTime(rs.getTimestamp("updated_at")));
            return file;
        }

        /**
         * 转换 JDBC 时间戳。
         *
         * @param timestamp JDBC 时间戳
         * @return Java 时间
         */
        private LocalDateTime toLocalDateTime(Timestamp timestamp) {
            return timestamp == null ? null : timestamp.toLocalDateTime();
        }
    }
}
