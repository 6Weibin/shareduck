package com.fileshare.server.admin;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fileshare.server.config.RuntimeSettings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理端认证、设置、黑名单、文件管理与监控接口测试。
 *
 * @author by AI.Coding
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:admin-controller-tests;MODE=MySQL;DATABASE_TO_UPPER=false;DB_CLOSE_DELAY=-1",
        "fileshare.file.max-size=1MB",
        "fileshare.file.allowed-extensions[0]=txt",
        "fileshare.file.allowed-extensions[1]=md",
        "fileshare.file.allowed-extensions[2]=png",
        "fileshare.admin.initial-password=admin123"
})
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AdminControllerTests {

    private static final String ADMIN_PASSWORD = "admin123";

    @TempDir
    static Path storageDir;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RuntimeSettings runtimeSettings;

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("fileshare.file.storage-dir", () -> storageDir.toString());
    }

    @BeforeEach
    void setUp() throws Exception {
        jdbcTemplate.update("DELETE FROM fs_private_share");
        jdbcTemplate.update("DELETE FROM fs_private_message");
        jdbcTemplate.update("DELETE FROM fs_file");
        jdbcTemplate.update("DELETE FROM fs_user");
        jdbcTemplate.update("DELETE FROM fs_blacklist");
        jdbcTemplate.update("DELETE FROM fs_admin_session");
        runtimeSettings.saveAllowedExtensions(Arrays.asList("txt", "md", "png"));
        runtimeSettings.saveInactiveDays(15);
        Files.list(storageDir).forEach(path -> {
            try {
                Files.deleteIfExists(path);
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        });
    }

    @Test
    @Order(1)
    void adminEndpointsShouldRequireToken() throws Exception {
        mockMvc.perform(get("/api/admin/settings"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.code").value("ADMIN_UNAUTHORIZED"));
    }

    @Test
    @Order(2)
    void loginShouldRejectWrongPasswordAndLockAfterFiveFailures() throws Exception {
        String ip = "10.0.0.201";
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/admin/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"password\":\"wrong\"}")
                            .with(remoteAddr(ip)))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"" + ADMIN_PASSWORD + "\"}")
                        .with(remoteAddr(ip)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("ADMIN_LOCKED"));
    }

    @Test
    @Order(3)
    void settingsAndBlacklistShouldWorkAndApplyImmediately() throws Exception {
        String token = login("10.0.0.1");

        mockMvc.perform(get("/api/admin/settings").header(AdminAuthFilter.TOKEN_HEADER, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowedExtensions.length()").value(3))
                .andExpect(jsonPath("$.inactiveDays").value(15));

        mockMvc.perform(put("/api/admin/settings/file-types")
                        .header(AdminAuthFilter.TOKEN_HEADER, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"extensions\":[\"txt\",\"md\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.extensionCount").value(2));

        uploadFile("blocked.png", "image/png", "png".getBytes(), "10.0.0.1")
                .andExpect(status().isUnsupportedMediaType());
        uploadFile("allowed.md", "text/markdown", "# ok".getBytes(), "10.0.0.1")
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/admin/settings/file-types")
                        .header(AdminAuthFilter.TOKEN_HEADER, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"extensions\":[\"txt\",\"md\",\"png\"]}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/blacklist")
                        .header(AdminAuthFilter.TOKEN_HEADER, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ipAddress\":\"10.9.9.9\",\"reason\":\"test\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ipAddress").value("10.9.9.9"));

        mockMvc.perform(get("/api/users/current").with(remoteAddr("10.9.9.9")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("IP_BLACKLISTED"));

        mockMvc.perform(get("/api/admin/users").header(AdminAuthFilter.TOKEN_HEADER, token))
                .andExpect(status().isOk());

        Long blacklistId = jdbcTemplate.queryForObject(
                "SELECT id FROM fs_blacklist WHERE ip_address = ?", Long.class, "10.9.9.9");
        mockMvc.perform(delete("/api/admin/blacklist/" + blacklistId)
                        .header(AdminAuthFilter.TOKEN_HEADER, token))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/users/current").with(remoteAddr("10.9.9.9")))
                .andExpect(status().isOk());
    }

    @Test
    @Order(4)
    void adminFileListShouldIncludePrivateFilesAndAllowDeletingAll() throws Exception {
        String token = login("10.0.0.1");
        Long currentId = currentUserId("10.1.0.1");
        Long receiverId = currentUserId("10.1.0.2");

        uploadFile("public.txt", "text/plain", "public".getBytes(), "10.1.0.1")
                .andExpect(status().isOk());
        mockMvc.perform(multipart("/api/private-shares/conversations/" + receiverId + "/files")
                        .file(new MockMultipartFile("file", "private.txt", "text/plain", "private".getBytes()))
                        .with(remoteAddr("10.1.0.1")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/admin/files?page=1&size=20").header(AdminAuthFilter.TOKEN_HEADER, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items.length()").value(2));

        mockMvc.perform(get("/api/admin/files?scope=private").header(AdminAuthFilter.TOKEN_HEADER, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].scope").value("private"))
                .andExpect(jsonPath("$.items[0].recipientIpAddress").value("10.1.0.2"));

        assertThat(currentId).isNotNull();

        Long publicId = jdbcTemplate.queryForObject(
                "SELECT id FROM fs_file WHERE original_name = ?", Long.class, "public.txt");
        Long privateId = jdbcTemplate.queryForObject(
                "SELECT id FROM fs_file WHERE original_name = ?", Long.class, "private.txt");

        mockMvc.perform(delete("/api/admin/files/" + publicId).header(AdminAuthFilter.TOKEN_HEADER, token))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/admin/files/" + privateId).header(AdminAuthFilter.TOKEN_HEADER, token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/admin/files").header(AdminAuthFilter.TOKEN_HEADER, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    @Order(5)
    void adminUploadShouldUseSystemUser() throws Exception {
        String token = login("10.0.0.1");

        mockMvc.perform(multipart("/api/admin/files")
                        .file(new MockMultipartFile("file", "admin.txt", "text/plain", "admin".getBytes()))
                        .header(AdminAuthFilter.TOKEN_HEADER, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uploader").value("超级管理员"))
                .andExpect(jsonPath("$.scope").value("public"));

        String uploaderIp = jdbcTemplate.queryForObject(
                "SELECT uploader_ip_address FROM fs_file WHERE original_name = ?", String.class, "admin.txt");
        assertThat(uploaderIp).isEqualTo(AdminSystemUserService.ADMIN_IP);

        mockMvc.perform(get("/api/admin/files").header(AdminAuthFilter.TOKEN_HEADER, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    @Order(6)
    void monitorShouldReturnAvailableGroups() throws Exception {
        String token = login("10.0.0.1");

        mockMvc.perform(get("/api/admin/monitor").header(AdminAuthFilter.TOKEN_HEADER, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sampledAt").exists())
                .andExpect(jsonPath("$.files.available").value(true))
                .andExpect(jsonPath("$.deployment.available").value(true))
                .andExpect(jsonPath("$.deployment.port").value(8080))
                .andExpect(jsonPath("$.processes").isArray());
    }

    @Test
    @Order(7)
    void passwordChangeShouldInvalidateOtherSessions() throws Exception {
        String firstToken = login("10.0.0.50");
        String secondToken = login("10.0.0.50");

        mockMvc.perform(put("/api/admin/auth/password")
                        .header(AdminAuthFilter.TOKEN_HEADER, firstToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"admin123\",\"newPassword\":\"newpass123\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/admin/settings").header(AdminAuthFilter.TOKEN_HEADER, secondToken))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/settings").header(AdminAuthFilter.TOKEN_HEADER, firstToken))
                .andExpect(status().isOk());

        // 恢复初始密码，避免影响后续可能复用的测试上下文。
        mockMvc.perform(put("/api/admin/auth/password")
                        .header(AdminAuthFilter.TOKEN_HEADER, firstToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"newpass123\",\"newPassword\":\"admin123\"}"))
                .andExpect(status().isNoContent());
    }

    private String login(String ip) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/admin/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"" + ADMIN_PASSWORD + "\"}")
                        .with(remoteAddr(ip)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("token").asText();
    }

    private Long currentUserId(String ip) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/users/current").with(remoteAddr(ip)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private org.springframework.test.web.servlet.ResultActions uploadFile(
            String name, String contentType, byte[] content, String ip) throws Exception {
        return mockMvc.perform(multipart("/api/files")
                .file(new MockMultipartFile("file", name, contentType, content))
                .with(remoteAddr(ip)));
    }

    private org.springframework.test.web.servlet.request.RequestPostProcessor remoteAddr(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }

}
