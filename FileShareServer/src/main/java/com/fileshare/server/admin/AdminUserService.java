package com.fileshare.server.admin;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.fileshare.server.user.UserProperties;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 管理端用户列表服务。
 *
 * @author by AI.Coding
 */
@Service
public class AdminUserService {

    private final JdbcTemplate jdbcTemplate;
    private final UserProperties userProperties;
    private final BlacklistRepository blacklistRepository;

    public AdminUserService(JdbcTemplate jdbcTemplate, UserProperties userProperties,
                            BlacklistRepository blacklistRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.userProperties = userProperties;
        this.blacklistRepository = blacklistRepository;
    }

    /**
     * 查询全部普通用户，包含在线状态、文件数和拉黑标记。
     *
     * @return 用户列表
     */
    public List<AdminUserResponse> listUsers() {
        Set<String> blacklistedIps = new HashSet<String>();
        blacklistRepository.findAll().forEach(record -> blacklistedIps.add(record.getIpAddress()));

        LocalDateTime activeSince = LocalDateTime.now().minusSeconds(userProperties.getOnlineTimeoutSeconds());
        List<AdminUserResponse> users = new ArrayList<AdminUserResponse>();
        jdbcTemplate.query(
                "SELECT u.*, (SELECT COUNT(*) FROM fs_file f WHERE f.uploader_user_id = u.id) AS file_count "
                        + "FROM fs_user u WHERE u.ip_address <> '__admin__' "
                        + "ORDER BY COALESCE(u.last_heartbeat_at, u.last_seen_at, u.created_at) DESC, u.id DESC",
                rs -> {
                    AdminUserResponse response = new AdminUserResponse();
                    response.setId(rs.getLong("id"));
                    response.setIpAddress(rs.getString("ip_address"));
                    response.setRemarkName(rs.getString("remark_name"));
                    response.setDisplayName(rs.getString("remark_name") == null
                            || rs.getString("remark_name").trim().length() == 0
                            ? rs.getString("ip_address") : rs.getString("remark_name"));
                    Timestamp heartbeat = rs.getTimestamp("last_heartbeat_at");
                    response.setLastHeartbeatAt(heartbeat == null ? null : heartbeat.toLocalDateTime());
                    response.setOnline(heartbeat != null && heartbeat.toLocalDateTime().isAfter(activeSince));
                    Timestamp firstSeen = rs.getTimestamp("first_seen_at");
                    response.setFirstSeenAt(firstSeen == null ? null : firstSeen.toLocalDateTime());
                    Timestamp lastSeen = rs.getTimestamp("last_seen_at");
                    response.setLastSeenAt(lastSeen == null ? null : lastSeen.toLocalDateTime());
                    response.setFileCount(rs.getLong("file_count"));
                    response.setBlacklisted(blacklistedIps.contains(response.getIpAddress()));
                    users.add(response);
                });
        return users;
    }
}
