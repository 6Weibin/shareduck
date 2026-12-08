package com.fileshare.server.admin;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * 管理员会话数据访问对象。
 *
 * @author by AI.Coding
 */
@Repository
public class AdminSessionRepository {

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<AdminSessionRecord> rowMapper = (rs, rowNum) -> {
        AdminSessionRecord record = new AdminSessionRecord();
        record.setTokenHash(rs.getString("token_hash"));
        record.setCreatedAt(rs.getTimestamp("created_at") == null
                ? null : rs.getTimestamp("created_at").toLocalDateTime());
        record.setLastAccessAt(rs.getTimestamp("last_access_at") == null
                ? null : rs.getTimestamp("last_access_at").toLocalDateTime());
        record.setExpiresAt(rs.getTimestamp("expires_at") == null
                ? null : rs.getTimestamp("expires_at").toLocalDateTime());
        return record;
    };

    public AdminSessionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void create(String tokenHash, LocalDateTime now, LocalDateTime expiresAt) {
        jdbcTemplate.update(
                "INSERT INTO fs_admin_session (token_hash, created_at, last_access_at, expires_at) VALUES (?, ?, ?, ?)",
                tokenHash, Timestamp.valueOf(now), Timestamp.valueOf(now), Timestamp.valueOf(expiresAt));
    }

    public AdminSessionRecord findByHash(String tokenHash) {
        List<AdminSessionRecord> records = jdbcTemplate.query(
                "SELECT * FROM fs_admin_session WHERE token_hash = ?", rowMapper, tokenHash);
        return records.isEmpty() ? null : records.get(0);
    }

    public void touch(String tokenHash, LocalDateTime now) {
        jdbcTemplate.update(
                "UPDATE fs_admin_session SET last_access_at = ? WHERE token_hash = ?",
                Timestamp.valueOf(now), tokenHash);
    }

    public void deleteByHash(String tokenHash) {
        jdbcTemplate.update("DELETE FROM fs_admin_session WHERE token_hash = ?", tokenHash);
    }

    public void deleteAllExcept(String tokenHash) {
        if (tokenHash == null) {
            jdbcTemplate.update("DELETE FROM fs_admin_session");
            return;
        }
        jdbcTemplate.update("DELETE FROM fs_admin_session WHERE token_hash <> ?", tokenHash);
    }

    public int deleteExpired(LocalDateTime now) {
        return jdbcTemplate.update(
                "DELETE FROM fs_admin_session WHERE expires_at <= ?", Timestamp.valueOf(now));
    }
}
