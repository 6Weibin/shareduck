package com.fileshare.server.admin;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * IP 黑名单数据访问对象。
 *
 * @author by AI.Coding
 */
@Repository
public class BlacklistRepository {

    private final JdbcTemplate jdbcTemplate;
    private final RowMapper<BlacklistRecord> rowMapper = (rs, rowNum) -> {
        BlacklistRecord record = new BlacklistRecord();
        record.setId(rs.getLong("id"));
        record.setIpAddress(rs.getString("ip_address"));
        record.setReason(rs.getString("reason"));
        record.setCreatedAt(rs.getTimestamp("created_at") == null
                ? null : rs.getTimestamp("created_at").toLocalDateTime());
        record.setUpdatedAt(rs.getTimestamp("updated_at") == null
                ? null : rs.getTimestamp("updated_at").toLocalDateTime());
        return record;
    };

    public BlacklistRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<BlacklistRecord> findAll() {
        return jdbcTemplate.query(
                "SELECT * FROM fs_blacklist ORDER BY created_at DESC, id DESC", rowMapper);
    }

    public BlacklistRecord findByIp(String ipAddress) {
        List<BlacklistRecord> records = jdbcTemplate.query(
                "SELECT * FROM fs_blacklist WHERE ip_address = ?", rowMapper, ipAddress);
        return records.isEmpty() ? null : records.get(0);
    }

    public BlacklistRecord findById(Long id) {
        List<BlacklistRecord> records = jdbcTemplate.query(
                "SELECT * FROM fs_blacklist WHERE id = ?", rowMapper, id);
        return records.isEmpty() ? null : records.get(0);
    }

    public void create(String ipAddress, String reason, LocalDateTime now) {
        try {
            jdbcTemplate.update(
                    "INSERT INTO fs_blacklist (ip_address, reason, created_at, updated_at) VALUES (?, ?, ?, ?)",
                    ipAddress, reason, Timestamp.valueOf(now), Timestamp.valueOf(now));
        } catch (DuplicateKeyException ex) {
            throw new AdminException(org.springframework.http.HttpStatus.CONFLICT,
                    "BLACKLIST_DUPLICATE", "该 IP 已在黑名单中");
        }
    }

    public int deleteById(Long id) {
        return jdbcTemplate.update("DELETE FROM fs_blacklist WHERE id = ?", id);
    }

    void deleteAll() {
        jdbcTemplate.update("DELETE FROM fs_blacklist");
    }
}
