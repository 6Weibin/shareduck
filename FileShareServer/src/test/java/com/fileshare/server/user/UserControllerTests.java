package com.fileshare.server.user;

import java.sql.Timestamp;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * IP 用户接口测试。
 *
 * @author by AI.Coding
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:user-controller-tests;MODE=MySQL;DATABASE_TO_UPPER=false;DB_CLOSE_DELAY=-1",
        "fileshare.user.online-timeout-seconds=300"
})
@AutoConfigureMockMvc
class UserControllerTests {

    /**
     * MockMvc 用于验证用户接口行为。
     */
    @Autowired
    private MockMvc mockMvc;

    /**
     * JDBC 模板用于测试前置数据和断言数据库状态。
     */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 每个测试前清理用户表。
     */
    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM fs_user");
    }

    /**
     * 验证首次访问会创建 IP 用户。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void currentUserShouldCreateUserForFirstVisit() throws Exception {
        mockMvc.perform(get("/api/users/current").with(request -> {
                    request.setRemoteAddr("192.168.1.20");
                    return request;
                }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ipAddress").value("192.168.1.20"))
                .andExpect(jsonPath("$.displayName").value("192.168.1.20"))
                .andExpect(jsonPath("$.current").value(true));

        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM fs_user WHERE ip_address = ?", Integer.class, "192.168.1.20");
        assertThat(count).isEqualTo(1);
    }

    /**
     * 验证同 IP 重复访问不会创建重复记录。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void currentUserShouldReuseExistingIpUser() throws Exception {
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(get("/api/users/current").with(request -> {
                        request.setRemoteAddr("192.168.1.21");
                        return request;
                    }))
                    .andExpect(status().isOk());
        }

        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM fs_user WHERE ip_address = ?", Integer.class, "192.168.1.21");
        assertThat(count).isEqualTo(1);
    }

    /**
     * 验证心跳会刷新最近心跳时间并进入在线列表。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void heartbeatShouldRefreshLastHeartbeatAtAndOnlineList() throws Exception {
        mockMvc.perform(post("/api/users/current/heartbeat").with(request -> {
                    request.setRemoteAddr("192.168.1.22");
                    return request;
                }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("active"))
                .andExpect(jsonPath("$.lastHeartbeatAt").isNotEmpty());

        mockMvc.perform(get("/api/users/online").with(request -> {
                    request.setRemoteAddr("192.168.1.22");
                    return request;
                }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ipAddress").value("192.168.1.22"))
                .andExpect(jsonPath("$[0].current").value(true));
    }

    /**
     * 验证心跳超时用户会以离线状态出现在用户列表中。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void userListShouldIncludeExpiredHeartbeatAsOffline() throws Exception {
        LocalDateTime oldTime = LocalDateTime.now().minusMinutes(6);
        jdbcTemplate.update(
                "INSERT INTO fs_user (ip_address, first_seen_at, last_seen_at, last_heartbeat_at, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                "192.168.1.23",
                Timestamp.valueOf(oldTime),
                Timestamp.valueOf(oldTime),
                Timestamp.valueOf(oldTime),
                Timestamp.valueOf(oldTime),
                Timestamp.valueOf(oldTime));

        mockMvc.perform(get("/api/users/online").with(request -> {
                    request.setRemoteAddr("192.168.1.23");
                    return request;
                }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ipAddress").value("192.168.1.23"))
                .andExpect(jsonPath("$[0].status").value("offline"))
                .andExpect(jsonPath("$[0].current").value(true));
    }

    /**
     * 验证备注名会 trim 后保存。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void updateRemarkShouldTrimAndReturnDisplayName() throws Exception {
        mockMvc.perform(put("/api/users/current/remark")
                        .contentType("application/json")
                        .content("{\"remarkName\":\"  会议室电脑  \"}")
                        .with(request -> {
                            request.setRemoteAddr("192.168.1.24");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remarkName").value("会议室电脑"))
                .andExpect(jsonPath("$.displayName").value("会议室电脑"));
    }

    /**
     * 验证清空备注后展示名恢复为 IP。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void emptyRemarkShouldClearRemarkName() throws Exception {
        mockMvc.perform(put("/api/users/current/remark")
                        .contentType("application/json")
                        .content("{\"remarkName\":\"会议室电脑\"}")
                        .with(request -> {
                            request.setRemoteAddr("192.168.1.25");
                            return request;
                        }))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/users/current/remark")
                        .contentType("application/json")
                        .content("{\"remarkName\":\"   \"}")
                        .with(request -> {
                            request.setRemoteAddr("192.168.1.25");
                            return request;
                        }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remarkName").doesNotExist())
                .andExpect(jsonPath("$.displayName").value("192.168.1.25"));
    }

    /**
     * 验证超长备注返回 400。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void tooLongRemarkShouldReturnBadRequest() throws Exception {
        mockMvc.perform(put("/api/users/current/remark")
                        .contentType("application/json")
                        .content("{\"remarkName\":\"1234567890123456789012345678901\"}")
                        .with(request -> {
                            request.setRemoteAddr("192.168.1.26");
                            return request;
                        }))
                .andExpect(status().isBadRequest());
    }

    /**
     * 验证离线超过 15 天的用户从用户列表移除，未超阈值的用户保留。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void userListShouldHideUsersOfflineMoreThanFifteenDays() throws Exception {
        insertUser("192.168.1.30", LocalDateTime.now().minusDays(15).minusMinutes(1));
        insertUser("192.168.1.31", LocalDateTime.now().minusDays(14));

        mockMvc.perform(get("/api/users/online").with(request -> {
                    request.setRemoteAddr("192.168.1.32");
                    return request;
                }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].ipAddress").value("192.168.1.31"));
    }

    /**
     * 验证当前请求用户即使长期未活跃也始终出现在用户列表。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void userListShouldAlwaysIncludeCurrentUser() throws Exception {
        insertUser("192.168.1.33", LocalDateTime.now().minusDays(16));

        mockMvc.perform(get("/api/users/online").with(request -> {
                    request.setRemoteAddr("192.168.1.33");
                    return request;
                }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].ipAddress").value("192.168.1.33"))
                .andExpect(jsonPath("$[0].current").value(true));
    }

    /**
     * 插入指定最近活跃时间的用户。
     *
     * @param ipAddress 用户 IP
     * @param lastSeenAt 最近活跃时间
     */
    private void insertUser(String ipAddress, LocalDateTime lastSeenAt) {
        jdbcTemplate.update(
                "INSERT INTO fs_user (ip_address, first_seen_at, last_seen_at, last_heartbeat_at, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?)",
                ipAddress,
                Timestamp.valueOf(lastSeenAt),
                Timestamp.valueOf(lastSeenAt),
                Timestamp.valueOf(lastSeenAt),
                Timestamp.valueOf(lastSeenAt),
                Timestamp.valueOf(lastSeenAt));
    }
}
