package com.fileshare.server.private_share;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

/**
 * 点对点文本消息数据访问对象。
 *
 * @author by AI.Coding
 */
@Repository
public class PrivateMessageRepository {

    private static final int PREVIEW_MAX_LENGTH = 80;

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<PrivateTextMessageRecord> rowMapper = new PrivateTextMessageRowMapper();

    /**
     * 创建点对点文本消息数据访问对象。
     *
     * @param jdbcTemplate JDBC 模板
     */
    public PrivateMessageRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 创建文本消息并返回带展示名的完整记录。
     *
     * @param senderUserId 发送方用户 ID
     * @param receiverUserId 接收方用户 ID
     * @param content 消息正文
     * @param now 发送时间
     * @return 创建后的文本消息记录
     */
    public PrivateTextMessageRecord create(Long senderUserId, Long receiverUserId, String content, LocalDateTime now) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO fs_private_message (sender_user_id, receiver_user_id, content, receiver_read_at, sent_at, created_at, updated_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, senderUserId);
            statement.setLong(2, receiverUserId);
            statement.setString(3, content);
            statement.setTimestamp(4, null);
            statement.setTimestamp(5, Timestamp.valueOf(now));
            statement.setTimestamp(6, Timestamp.valueOf(now));
            statement.setTimestamp(7, Timestamp.valueOf(now));
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        return findById(key == null ? null : key.longValue());
    }

    /**
     * 按消息 ID 查询文本消息。
     *
     * @param id 消息 ID
     * @return 文本消息记录，未命中返回 null
     */
    public PrivateTextMessageRecord findById(Long id) {
        if (id == null) {
            return null;
        }
        List<PrivateTextMessageRecord> records = jdbcTemplate.query(selectMessageSql() + " WHERE pm.id = ?", rowMapper, id);
        return records.isEmpty() ? null : records.get(0);
    }

    /**
     * 查询两人会话的文本消息，按发送时间升序。
     *
     * @param currentUserId 当前用户 ID
     * @param peerUserId 对方用户 ID
     * @return 文本消息列表
     */
    public List<PrivateTextMessageRecord> findConversationMessages(Long currentUserId, Long peerUserId) {
        return jdbcTemplate.query(selectMessageSql()
                        + " WHERE ((pm.sender_user_id = ? AND pm.receiver_user_id = ?) "
                        + "OR (pm.sender_user_id = ? AND pm.receiver_user_id = ?)) "
                        + "ORDER BY pm.sent_at ASC, pm.id ASC",
                rowMapper, currentUserId, peerUserId, peerUserId, currentUserId);
    }

    /**
     * 查询当前用户相关的全部文本消息，按发送时间倒序。
     *
     * @param currentUserId 当前用户 ID
     * @return 文本消息列表
     */
    public List<PrivateTextMessageRecord> findRelatedMessages(Long currentUserId) {
        return jdbcTemplate.query(selectMessageSql()
                        + " WHERE pm.sender_user_id = ? OR pm.receiver_user_id = ? "
                        + "ORDER BY pm.sent_at DESC, pm.id DESC",
                rowMapper, currentUserId, currentUserId);
    }

    /**
     * 查询当前用户的文本消息会话摘要。
     *
     * @param currentUserId 当前用户 ID
     * @return 会话摘要列表
     */
    public List<PrivateShareConversationRecord> findConversations(Long currentUserId) {
        List<PrivateTextMessageRecord> messages = findRelatedMessages(currentUserId);
        Map<Long, PrivateShareConversationRecord> conversations = new LinkedHashMap<Long, PrivateShareConversationRecord>();
        for (PrivateTextMessageRecord message : messages) {
            Long peerUserId = peerUserId(message, currentUserId);
            if (!conversations.containsKey(peerUserId)) {
                conversations.put(peerUserId, buildConversation(message, currentUserId));
            }
        }
        return new ArrayList<PrivateShareConversationRecord>(conversations.values());
    }

    /**
     * 标记当前用户接收的对方文本消息为已读。
     *
     * @param currentUserId 当前用户 ID
     * @param peerUserId 对方用户 ID
     * @param readAt 已读时间
     * @return 更新行数
     */
    public int markRead(Long currentUserId, Long peerUserId, LocalDateTime readAt) {
        return jdbcTemplate.update(
                "UPDATE fs_private_message SET receiver_read_at = ?, updated_at = ? "
                        + "WHERE receiver_user_id = ? AND sender_user_id = ? AND receiver_read_at IS NULL",
                Timestamp.valueOf(readAt), Timestamp.valueOf(readAt), currentUserId, peerUserId);
    }

    /**
     * 查询当前用户对某个用户的文本消息未读数量。
     *
     * @param currentUserId 当前用户 ID
     * @param peerUserId 对方用户 ID
     * @return 未读数量
     */
    public long countUnread(Long currentUserId, Long peerUserId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM fs_private_message "
                        + "WHERE receiver_user_id = ? AND sender_user_id = ? AND receiver_read_at IS NULL",
                Long.class, currentUserId, peerUserId);
        return count == null ? 0L : count;
    }

    /**
     * 删除发送时间早于截止时间的文本消息。
     *
     * @param cutoff 截止时间
     * @param limit 单批次最大删除数量
     * @return 实际删除数量
     */
    public int deleteExpired(LocalDateTime cutoff, int limit) {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT id FROM fs_private_message WHERE sent_at <= ? ORDER BY sent_at ASC, id ASC LIMIT ?",
                Long.class, Timestamp.valueOf(cutoff), limit);
        if (ids.isEmpty()) {
            return 0;
        }
        StringBuilder placeholders = new StringBuilder();
        for (int index = 0; index < ids.size(); index++) {
            if (index > 0) {
                placeholders.append(",");
            }
            placeholders.append("?");
        }
        // 占位符数量由查询结果决定，值仍通过参数绑定，避免 SQL 拼接注入。
        return jdbcTemplate.update("DELETE FROM fs_private_message WHERE id IN (" + placeholders + ")", ids.toArray());
    }

    /**
     * 清空文本消息表，仅供测试使用。
     */
    void deleteAll() {
        jdbcTemplate.update("DELETE FROM fs_private_message");
    }

    /**
     * 构建单个文本消息会话摘要。
     *
     * @param message 最新文本消息
     * @param currentUserId 当前用户 ID
     * @return 会话摘要
     */
    private PrivateShareConversationRecord buildConversation(PrivateTextMessageRecord message, Long currentUserId) {
        PrivateShareConversationRecord record = new PrivateShareConversationRecord();
        record.setPeerUserId(peerUserId(message, currentUserId));
        record.setPeerDisplayName(peerDisplayName(message, currentUserId));
        record.setPeerIpAddress(peerIpAddress(message, currentUserId));
        record.setLastSharedAt(message.getSentAt());
        record.setLastMessageType(PrivateConversationMessageResponse.KIND_TEXT);
        record.setLastMessagePreview(buildPreview(message.getContent()));
        record.setUnreadCount(countUnread(currentUserId, record.getPeerUserId()));
        return record;
    }

    /**
     * 返回对方用户 ID。
     *
     * @param message 文本消息
     * @param currentUserId 当前用户 ID
     * @return 对方用户 ID
     */
    private Long peerUserId(PrivateTextMessageRecord message, Long currentUserId) {
        return message.getSenderUserId().equals(currentUserId) ? message.getReceiverUserId() : message.getSenderUserId();
    }

    /**
     * 返回对方展示名。
     *
     * @param message 文本消息
     * @param currentUserId 当前用户 ID
     * @return 对方展示名
     */
    private String peerDisplayName(PrivateTextMessageRecord message, Long currentUserId) {
        return message.getSenderUserId().equals(currentUserId)
                ? message.getReceiverDisplayName() : message.getSenderDisplayName();
    }

    /**
     * 返回对方 IP。
     *
     * @param message 文本消息
     * @param currentUserId 当前用户 ID
     * @return 对方 IP
     */
    private String peerIpAddress(PrivateTextMessageRecord message, Long currentUserId) {
        return message.getSenderUserId().equals(currentUserId)
                ? message.getReceiverIpAddress() : message.getSenderIpAddress();
    }

    /**
     * 生成会话摘要中的文本预览。
     *
     * @param content 消息正文
     * @return 单行截断预览
     */
    private String buildPreview(String content) {
        if (content == null) {
            return null;
        }
        String normalized = content.replaceAll("\\s+", " ").trim();
        return normalized.length() <= PREVIEW_MAX_LENGTH
                ? normalized : normalized.substring(0, PREVIEW_MAX_LENGTH) + "...";
    }

    /**
     * 返回文本消息查询 SQL。
     *
     * @return 查询 SQL
     */
    private String selectMessageSql() {
        return "SELECT pm.id, pm.sender_user_id, pm.receiver_user_id, pm.content, pm.receiver_read_at, pm.sent_at, "
                + "COALESCE(su.remark_name, su.ip_address) AS sender_display_name, su.ip_address AS sender_ip_address, "
                + "COALESCE(ru.remark_name, ru.ip_address) AS receiver_display_name, ru.ip_address AS receiver_ip_address "
                + "FROM fs_private_message pm "
                + "JOIN fs_user su ON pm.sender_user_id = su.id "
                + "JOIN fs_user ru ON pm.receiver_user_id = ru.id";
    }

    /**
     * 文本消息记录映射器。
     *
     * @author by AI.Coding
     */
    private static class PrivateTextMessageRowMapper implements RowMapper<PrivateTextMessageRecord> {

        /**
         * 将查询结果行转换为文本消息记录。
         *
         * @param rs 查询结果集
         * @param rowNum 行号
         * @return 文本消息记录
         * @throws SQLException SQL 异常
         */
        @Override
        public PrivateTextMessageRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
            PrivateTextMessageRecord record = new PrivateTextMessageRecord();
            record.setId(rs.getLong("id"));
            record.setSenderUserId(rs.getLong("sender_user_id"));
            record.setSenderDisplayName(rs.getString("sender_display_name"));
            record.setSenderIpAddress(rs.getString("sender_ip_address"));
            record.setReceiverUserId(rs.getLong("receiver_user_id"));
            record.setReceiverDisplayName(rs.getString("receiver_display_name"));
            record.setReceiverIpAddress(rs.getString("receiver_ip_address"));
            record.setContent(rs.getString("content"));
            record.setReceiverReadAt(toLocalDateTime(rs.getTimestamp("receiver_read_at")));
            record.setSentAt(toLocalDateTime(rs.getTimestamp("sent_at")));
            return record;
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
