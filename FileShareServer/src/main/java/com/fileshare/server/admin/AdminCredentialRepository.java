package com.fileshare.server.admin;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 管理员密码凭据数据访问对象。
 *
 * @author by AI.Coding
 */
@Repository
public class AdminCredentialRepository {

    private static final int CREDENTIAL_ID = 1;

    private final JdbcTemplate jdbcTemplate;

    public AdminCredentialRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 查询当前密码哈希。
     *
     * @return 密码哈希，未初始化时返回 null
     */
    public String findPasswordHash() {
        List<String> hashes = jdbcTemplate.query(
                "SELECT password_hash FROM fs_admin_credential WHERE id = ?",
                (rs, rowNum) -> rs.getString("password_hash"),
                CREDENTIAL_ID);
        return hashes.isEmpty() ? null : hashes.get(0);
    }

    /**
     * 保存密码哈希；首次初始化时插入，之后覆盖。
     *
     * @param passwordHash bcrypt 哈希
     * @param now 当前时间
     */
    public void savePasswordHash(String passwordHash, LocalDateTime now) {
        int updated = jdbcTemplate.update(
                "UPDATE fs_admin_credential SET password_hash = ?, updated_at = ? WHERE id = ?",
                passwordHash, Timestamp.valueOf(now), CREDENTIAL_ID);
        if (updated > 0) {
            return;
        }
        try {
            jdbcTemplate.update(
                    "INSERT INTO fs_admin_credential (id, password_hash, updated_at) VALUES (?, ?, ?)",
                    CREDENTIAL_ID, passwordHash, Timestamp.valueOf(now));
        } catch (DuplicateKeyException ignored) {
            // 并发初始化时以先写入的密码为准。
        }
    }
}
