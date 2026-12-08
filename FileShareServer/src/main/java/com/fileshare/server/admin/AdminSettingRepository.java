package com.fileshare.server.admin;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 运行时应用设置数据访问对象。
 *
 * @author by AI.Coding
 */
@Repository
public class AdminSettingRepository {

    private final JdbcTemplate jdbcTemplate;

    public AdminSettingRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 查询单个设置值。
     *
     * @param key 设置键
     * @return 设置值，未配置时返回 null
     */
    public String find(String key) {
        List<String> values = jdbcTemplate.query(
                "SELECT setting_value FROM fs_app_setting WHERE setting_key = ?",
                (rs, rowNum) -> rs.getString("setting_value"),
                key);
        return values.isEmpty() ? null : values.get(0);
    }

    /**
     * 读取全部设置。
     *
     * @return 设置键值
     */
    public Map<String, String> findAll() {
        Map<String, String> values = new HashMap<String, String>();
        jdbcTemplate.query("SELECT setting_key, setting_value FROM fs_app_setting", rs -> {
            values.put(rs.getString("setting_key"), rs.getString("setting_value"));
        });
        return values;
    }

    /**
     * 保存设置值，已存在时覆盖。
     *
     * @param key 设置键
     * @param value 设置值
     * @param now 当前时间
     */
    public void save(String key, String value, LocalDateTime now) {
        int updated = jdbcTemplate.update(
                "UPDATE fs_app_setting SET setting_value = ?, updated_at = ? WHERE setting_key = ?",
                value, Timestamp.valueOf(now), key);
        if (updated > 0) {
            return;
        }
        try {
            jdbcTemplate.update(
                    "INSERT INTO fs_app_setting (setting_key, setting_value, updated_at) VALUES (?, ?, ?)",
                    key, value, Timestamp.valueOf(now));
        } catch (DuplicateKeyException ignored) {
            // 并发保存时后写入者重试更新。
            jdbcTemplate.update(
                    "UPDATE fs_app_setting SET setting_value = ?, updated_at = ? WHERE setting_key = ?",
                    value, Timestamp.valueOf(now), key);
        }
    }

    void deleteAll() {
        jdbcTemplate.update("DELETE FROM fs_app_setting");
    }
}
