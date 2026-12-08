package com.fileshare.server.user;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * IP 用户数据访问对象。
 *
 * @author by AI.Coding
 */
@Repository
public class UserRepository {

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<UserRecord> rowMapper = new UserRecordRowMapper();

    /**
     * 创建用户数据访问对象。
     *
     * @param jdbcTemplate JDBC 模板
     */
    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 按 IP 查询用户。
     *
     * @param ipAddress IP 地址
     * @return 用户记录，未命中时返回 null
     */
    public UserRecord findByIpAddress(String ipAddress) {
        List<UserRecord> records = jdbcTemplate.query(
                "SELECT * FROM fs_user WHERE ip_address = ?",
                rowMapper,
                ipAddress);
        return records.isEmpty() ? null : records.get(0);
    }

    /**
     * 按用户 ID 查询用户。
     *
     * @param id 用户 ID
     * @return 用户记录，未命中时返回 null
     */
    public UserRecord findById(Long id) {
        List<UserRecord> records = jdbcTemplate.query(
                "SELECT * FROM fs_user WHERE id = ?",
                rowMapper,
                id);
        return records.isEmpty() ? null : records.get(0);
    }

    /**
     * 创建用户记录。
     *
     * @param ipAddress IP 地址
     * @param now 当前时间
     * @return 创建后的用户记录
     */
    public UserRecord create(String ipAddress, LocalDateTime now) {
        try {
            // 使用唯一索引保护同 IP 只创建一条记录。
            jdbcTemplate.update(
                    "INSERT INTO fs_user (ip_address, first_seen_at, last_seen_at, created_at, updated_at) VALUES (?, ?, ?, ?, ?)",
                    ipAddress,
                    Timestamp.valueOf(now),
                    Timestamp.valueOf(now),
                    Timestamp.valueOf(now),
                    Timestamp.valueOf(now));
        } catch (DuplicateKeyException ignored) {
            // 并发访问同 IP 时，后续查询已有记录即可。
        }
        return findByIpAddress(ipAddress);
    }

    /**
     * 创建管理员系统用户，活跃时间置为很早，避免出现在普通用户列表。
     *
     * @param ipAddress 保留标识
     * @param remarkName 展示名
     * @param historicalAt 历史时间
     * @return 系统用户记录
     */
    public UserRecord createSystemUser(String ipAddress, String remarkName, LocalDateTime historicalAt) {
        try {
            jdbcTemplate.update(
                    "INSERT INTO fs_user (ip_address, remark_name, first_seen_at, last_seen_at, created_at, updated_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?)",
                    ipAddress,
                    remarkName,
                    Timestamp.valueOf(historicalAt),
                    Timestamp.valueOf(historicalAt),
                    Timestamp.valueOf(historicalAt),
                    Timestamp.valueOf(historicalAt));
        } catch (DuplicateKeyException ignored) {
            // 已存在时直接复用。
        }
        return findByIpAddress(ipAddress);
    }

    /**
     * 刷新最近访问时间。
     *
     * @param ipAddress IP 地址
     * @param now 当前时间
     * @return 更新后的用户记录
     */
    public UserRecord touchLastSeen(String ipAddress, LocalDateTime now) {
        jdbcTemplate.update(
                "UPDATE fs_user SET last_seen_at = ?, updated_at = ? WHERE ip_address = ?",
                Timestamp.valueOf(now),
                Timestamp.valueOf(now),
                ipAddress);
        return findByIpAddress(ipAddress);
    }

    /**
     * 刷新最近访问和心跳时间。
     *
     * @param ipAddress IP 地址
     * @param now 当前时间
     * @return 更新后的用户记录
     */
    public UserRecord touchHeartbeat(String ipAddress, LocalDateTime now) {
        jdbcTemplate.update(
                "UPDATE fs_user SET last_seen_at = ?, last_heartbeat_at = ?, updated_at = ? WHERE ip_address = ?",
                Timestamp.valueOf(now),
                Timestamp.valueOf(now),
                Timestamp.valueOf(now),
                ipAddress);
        return findByIpAddress(ipAddress);
    }

    /**
     * 更新备注名。
     *
     * @param ipAddress IP 地址
     * @param remarkName 备注名，null 表示清空
     * @param now 当前时间
     * @return 更新后的用户记录
     */
    public UserRecord updateRemark(String ipAddress, String remarkName, LocalDateTime now) {
        jdbcTemplate.update(
                "UPDATE fs_user SET remark_name = ?, last_seen_at = ?, updated_at = ? WHERE ip_address = ?",
                remarkName,
                Timestamp.valueOf(now),
                Timestamp.valueOf(now),
                ipAddress);
        return findByIpAddress(ipAddress);
    }

    /**
     * 将指定 IP 用户标记为离线。
     *
     * @param ipAddress IP 地址
     * @param now 当前时间
     */
    public void markOffline(String ipAddress, LocalDateTime now) {
        jdbcTemplate.update(
                "UPDATE fs_user SET last_heartbeat_at = NULL, updated_at = ? WHERE ip_address = ?",
                Timestamp.valueOf(now),
                ipAddress);
    }

    /**
     * 查询最近活跃时间不早于阈值的用户，当前请求 IP 始终返回。
     *
     * @param threshold 最近活跃时间阈值
     * @param currentIpAddress 当前请求 IP
     * @return 用户记录列表
     */
    public List<UserRecord> findUsersSeenSince(LocalDateTime threshold, String currentIpAddress) {
        return jdbcTemplate.query(
                "SELECT * FROM fs_user WHERE ip_address <> '__admin__' AND (last_seen_at >= ? OR ip_address = ?) "
                        + "ORDER BY COALESCE(last_heartbeat_at, last_seen_at, created_at) DESC, id DESC",
                rowMapper,
                Timestamp.valueOf(threshold),
                currentIpAddress);
    }

    /**
     * 清空用户表，仅供测试使用。
     */
    void deleteAll() {
        jdbcTemplate.update("DELETE FROM fs_user");
    }

    /**
     * 用户记录映射器。
     *
     * @author by AI.Coding
     */
    private static class UserRecordRowMapper implements RowMapper<UserRecord> {

        /**
         * 将查询结果行转换为用户记录。
         *
         * @param rs 查询结果集
         * @param rowNum 行号
         * @return 用户记录
         * @throws SQLException SQL 异常
         */
        @Override
        public UserRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
            UserRecord record = new UserRecord();
            record.setId(rs.getLong("id"));
            record.setIpAddress(rs.getString("ip_address"));
            record.setRemarkName(rs.getString("remark_name"));
            record.setFirstSeenAt(toLocalDateTime(rs.getTimestamp("first_seen_at")));
            record.setLastSeenAt(toLocalDateTime(rs.getTimestamp("last_seen_at")));
            record.setLastHeartbeatAt(toLocalDateTime(rs.getTimestamp("last_heartbeat_at")));
            record.setCreatedAt(toLocalDateTime(rs.getTimestamp("created_at")));
            record.setUpdatedAt(toLocalDateTime(rs.getTimestamp("updated_at")));
            return record;
        }

        /**
         * 将 JDBC 时间戳转换为 Java 8 时间类型。
         *
         * @param timestamp JDBC 时间戳
         * @return Java 时间，允许为空
         */
        private LocalDateTime toLocalDateTime(Timestamp timestamp) {
            return timestamp == null ? null : timestamp.toLocalDateTime();
        }
    }
}
