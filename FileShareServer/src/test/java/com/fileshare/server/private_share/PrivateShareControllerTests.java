package com.fileshare.server.private_share;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 点对点共享接口测试。
 *
 * @author by AI.Coding
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:private-share-tests;MODE=MySQL;DATABASE_TO_UPPER=false;DB_CLOSE_DELAY=-1",
        "fileshare.file.max-size=1KB",
        "fileshare.file.allowed-extensions[0]=txt",
        "fileshare.file.allowed-extensions[1]=png"
})
@AutoConfigureMockMvc
class PrivateShareControllerTests {

    /**
     * 文件存储临时目录。
     */
    @TempDir
    static Path storageDir;

    /**
     * MockMvc 用于验证接口。
     */
    @Autowired
    private MockMvc mockMvc;

    /**
     * JDBC 模板用于断言数据库状态。
     */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 注册测试文件存储目录。
     *
     * @param registry 动态配置注册器
     */
    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("fileshare.file.storage-dir", () -> storageDir.toString());
    }

    /**
     * 每个测试前清理数据。
     *
     * @throws Exception 清理异常
     */
    @BeforeEach
    void setUp() throws Exception {
        jdbcTemplate.update("DELETE FROM fs_private_share");
        jdbcTemplate.update("DELETE FROM fs_file");
        jdbcTemplate.update("DELETE FROM fs_user");
        Files.list(storageDir).forEach(path -> {
            try {
                Files.deleteIfExists(path);
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        });
    }

    /**
     * 验证指定共享文件不进入公共文件列表，且双方会话可见。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void privateUploadShouldBeVisibleOnlyInConversationAndHiddenFromPublicList() throws Exception {
        Long receiverId = createUser("10.0.0.2");

        uploadPrivate(receiverId, "secret.txt", "secret".getBytes(), "10.0.0.1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("secret.txt"))
                .andExpect(jsonPath("$.mine").value(true))
                .andExpect(jsonPath("$.read").value(true));

        mockMvc.perform(get("/api/files").with(request -> remote(request, "10.0.0.3")))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
        mockMvc.perform(get("/api/private-shares/conversations/{peerUserId}/files", receiverId)
                        .with(request -> remote(request, "10.0.0.1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("secret.txt"));
    }

    /**
     * 验证接收方会话未读数量和已读清零。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void conversationsShouldExposeUnreadCountAndMarkReadShouldClearIt() throws Exception {
        Long senderId = createUser("10.0.0.1");
        Long receiverId = createUser("10.0.0.2");
        uploadPrivate(receiverId, "todo.txt", "todo".getBytes(), "10.0.0.1")
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/private-shares/conversations")
                        .with(request -> remote(request, "10.0.0.2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].peerUserId").value(senderId))
                .andExpect(jsonPath("$[0].unreadCount").value(1));
        mockMvc.perform(post("/api/private-shares/conversations/{peerUserId}/read", senderId)
                        .with(request -> remote(request, "10.0.0.2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.peerUserId").value(senderId))
                .andExpect(jsonPath("$.unreadCount").value(0));
    }

    /**
     * 验证第三方不能下载指定共享文件。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void thirdPartyShouldNotDownloadPrivateFile() throws Exception {
        Long receiverId = createUser("10.0.0.2");
        createUser("10.0.0.3");
        uploadPrivate(receiverId, "secret.txt", "secret".getBytes(), "10.0.0.1")
                .andExpect(status().isOk());
        Long shareId = jdbcTemplate.queryForObject("SELECT id FROM fs_private_share", Long.class);

        mockMvc.perform(get("/api/private-shares/files/{shareId}/download", shareId)
                        .with(request -> remote(request, "10.0.0.3")))
                .andExpect(status().isNotFound());
    }

    /**
     * 验证接收方可下载指定共享文件并增加下载次数。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void receiverShouldDownloadPrivateFileAndIncrementCount() throws Exception {
        Long receiverId = createUser("10.0.0.2");
        uploadPrivate(receiverId, "secret.txt", "secret".getBytes(), "10.0.0.1")
                .andExpect(status().isOk());
        Long shareId = jdbcTemplate.queryForObject("SELECT id FROM fs_private_share", Long.class);
        Long fileId = jdbcTemplate.queryForObject("SELECT file_id FROM fs_private_share WHERE id = ?", Long.class, shareId);

        mockMvc.perform(get("/api/private-shares/files/{shareId}/download", shareId)
                        .with(request -> remote(request, "10.0.0.2")))
                .andExpect(status().isOk())
                .andExpect(content().bytes("secret".getBytes()));
        Long downloads = jdbcTemplate.queryForObject("SELECT download_count FROM fs_file WHERE id = ?", Long.class, fileId);
        assertThat(downloads).isEqualTo(1L);
    }

    /**
     * 验证发送者可以删除自己指定共享的文件。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void senderShouldDeleteOwnPrivateFile() throws Exception {
        Long receiverId = createUser("10.0.0.2");
        uploadPrivate(receiverId, "secret.txt", "secret".getBytes(), "10.0.0.1")
                .andExpect(status().isOk());
        Long fileId = jdbcTemplate.queryForObject("SELECT id FROM fs_file", Long.class);
        String storageName = jdbcTemplate.queryForObject("SELECT storage_name FROM fs_file WHERE id = ?", String.class, fileId);

        mockMvc.perform(delete("/api/files/{fileId}", fileId)
                        .with(request -> remote(request, "10.0.0.1")))
                .andExpect(status().isNoContent());

        assertThat(fileCount()).isEqualTo(0L);
        assertThat(privateShareCount()).isEqualTo(0L);
        assertThat(Files.exists(storageDir.resolve(storageName))).isFalse();
        mockMvc.perform(get("/api/private-shares/conversations/{peerUserId}/files", receiverId)
                        .with(request -> remote(request, "10.0.0.1")))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    /**
     * 验证接收者不能删除发送者共享的文件。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void receiverShouldNotDeleteSenderPrivateFile() throws Exception {
        Long receiverId = createUser("10.0.0.2");
        uploadPrivate(receiverId, "secret.txt", "secret".getBytes(), "10.0.0.1")
                .andExpect(status().isOk());
        Long fileId = jdbcTemplate.queryForObject("SELECT id FROM fs_file", Long.class);
        String storageName = jdbcTemplate.queryForObject("SELECT storage_name FROM fs_file WHERE id = ?", String.class, fileId);

        mockMvc.perform(delete("/api/files/{fileId}", fileId)
                        .with(request -> remote(request, "10.0.0.2")))
                .andExpect(status().isForbidden());

        assertThat(fileCount()).isEqualTo(1L);
        assertThat(privateShareCount()).isEqualTo(1L);
        assertThat(Files.exists(storageDir.resolve(storageName))).isTrue();
    }

    /**
     * 验证不能指定共享给自己。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void uploadShouldRejectSelfPeer() throws Exception {
        Long currentId = createUser("10.0.0.1");

        uploadPrivate(currentId, "self.txt", "self".getBytes(), "10.0.0.1")
                .andExpect(status().isBadRequest());
    }

    /**
     * 验证指定共享上传的白名单外扩展名会追加 .fsbk。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void privateUploadShouldAppendFsbkForDisallowedExtension() throws Exception {
        Long receiverId = createUser("10.0.0.2");

        uploadPrivate(receiverId, "tool.pak", "bad".getBytes(), "10.0.0.1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("tool.pak.fsbk"));

        String extension = jdbcTemplate.queryForObject(
                "SELECT extension FROM fs_file WHERE original_name = ?", String.class, "tool.pak.fsbk");
        assertThat(extension).isEqualTo("fsbk");
    }

    /**
     * 验证指定共享上传会写入私有保存期限。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void privateUploadShouldSetPrivateExpiration() throws Exception {
        Long receiverId = createUser("10.0.0.2");
        uploadPrivate(receiverId, "expires.txt", "secret".getBytes(), "10.0.0.1")
                .andExpect(status().isOk());
        Long fileId = jdbcTemplate.queryForObject("SELECT id FROM fs_file", Long.class);

        Timestamp uploadedAt = jdbcTemplate.queryForObject(
                "SELECT uploaded_at FROM fs_file WHERE id = ?", Timestamp.class, fileId);
        Timestamp expiresAt = jdbcTemplate.queryForObject(
                "SELECT expires_at FROM fs_file WHERE id = ?", Timestamp.class, fileId);

        assertThat(expiresAt.toLocalDateTime()).isEqualTo(uploadedAt.toLocalDateTime().plusMinutes(21600));
    }

    /**
     * 创建用户并返回用户 ID。
     *
     * @param remoteAddr 远端 IP
     * @return 用户 ID
     * @throws Exception MockMvc 异常
     */
    private Long createUser(String remoteAddr) throws Exception {
        mockMvc.perform(post("/api/users/current/heartbeat")
                        .with(request -> remote(request, remoteAddr)))
                .andExpect(status().isOk());
        return jdbcTemplate.queryForObject("SELECT id FROM fs_user WHERE ip_address = ?", Long.class, remoteAddr);
    }

    /**
     * 执行点对点上传。
     *
     * @param peerUserId 对方用户 ID
     * @param fileName 文件名
     * @param content 文件内容
     * @param remoteAddr 远端 IP
     * @return 结果断言对象
     * @throws Exception MockMvc 异常
     */
    private org.springframework.test.web.servlet.ResultActions uploadPrivate(Long peerUserId, String fileName,
                                                                             byte[] content, String remoteAddr) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", fileName, "text/plain", content);
        return mockMvc.perform(multipart("/api/private-shares/conversations/{peerUserId}/files", peerUserId)
                .file(file)
                .with(request -> remote(request, remoteAddr)));
    }

    /**
     * 设置请求远端 IP。
     *
     * @param request 请求
     * @param remoteAddr 远端 IP
     * @return 请求
     */
    private MockHttpServletRequest remote(MockHttpServletRequest request, String remoteAddr) {
        request.setRemoteAddr(remoteAddr);
        return request;
    }

    /**
     * 查询文件记录数量。
     *
     * @return 文件记录数量
     */
    private Long fileCount() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM fs_file", Long.class);
    }

    /**
     * 查询指定共享记录数量。
     *
     * @return 指定共享记录数量
     */
    private Long privateShareCount() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM fs_private_share", Long.class);
    }
}
