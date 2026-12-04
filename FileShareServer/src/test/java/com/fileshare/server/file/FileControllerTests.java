package com.fileshare.server.file;

import java.io.ByteArrayInputStream;
import java.sql.Timestamp;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 共享文件接口测试。
 *
 * @author by AI.Coding
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:file-controller-tests;MODE=MySQL;DATABASE_TO_UPPER=false;DB_CLOSE_DELAY=-1",
        "fileshare.file.max-size=1KB",
        "fileshare.file.allowed-extensions[0]=txt",
        "fileshare.file.allowed-extensions[1]=png",
        "fileshare.file.allowed-extensions[2]=md"
})
@AutoConfigureMockMvc
class FileControllerTests {

    /**
     * 文件存储临时目录。
     */
    @TempDir
    static Path storageDir;

    /**
     * MockMvc 用于验证文件接口。
     */
    @Autowired
    private MockMvc mockMvc;

    /**
     * JDBC 模板用于断言数据库状态。
     */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 动态注册测试文件存储目录。
     *
     * @param registry 动态配置注册器
     */
    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("fileshare.file.storage-dir", () -> storageDir.toString());
    }

    /**
     * 每个测试前清理文件和用户表。
     *
     * @throws Exception 清理异常
     */
    @BeforeEach
    void setUp() throws Exception {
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
     * 验证上传成功会保存实体和元数据。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void uploadShouldStoreFileAndMetadata() throws Exception {
        MvcResult result = upload("hello.txt", "text/plain", "hello".getBytes(), "10.0.0.1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("hello.txt"))
                .andExpect(jsonPath("$.type").value("documents"))
                .andExpect(jsonPath("$.uploader").value("10.0.0.1"))
                .andExpect(jsonPath("$.downloads").value(0))
                .andExpect(jsonPath("$.downloadUrl").isNotEmpty())
                .andReturn();

        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM fs_file WHERE original_name = ?", Integer.class, "hello.txt");
        assertThat(count).isEqualTo(1);

        String storageName = jdbcTemplate.queryForObject("SELECT storage_name FROM fs_file WHERE original_name = ?", String.class, "hello.txt");
        assertThat(Files.exists(storageDir.resolve(storageName))).isTrue();
        assertThat(result.getResponse().getContentAsString()).contains("\"size\":5");
    }

    /**
     * 验证公开上传会写入默认保存期限。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void uploadShouldSetPublicExpiration() throws Exception {
        Long fileId = uploadAndReturnId("expires.txt", "keep".getBytes(), "10.0.0.11");

        Timestamp uploadedAt = jdbcTemplate.queryForObject(
                "SELECT uploaded_at FROM fs_file WHERE id = ?", Timestamp.class, fileId);
        Timestamp expiresAt = jdbcTemplate.queryForObject(
                "SELECT expires_at FROM fs_file WHERE id = ?", Timestamp.class, fileId);

        assertThat(expiresAt.toLocalDateTime()).isEqualTo(uploadedAt.toLocalDateTime().plusMinutes(7200));
    }

    /**
     * 验证超出大小限制的文件返回 413。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void uploadShouldRejectTooLargeFile() throws Exception {
        byte[] content = new byte[2048];

        upload("large.txt", "text/plain", content, "10.0.0.2")
                .andExpect(status().isPayloadTooLarge());
    }

    /**
     * 验证白名单外扩展名会追加 .fsbk 后允许上传。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void uploadShouldAppendFsbkForDisallowedExtension() throws Exception {
        upload("tool.pak", "application/octet-stream", "bad".getBytes(), "10.0.0.3")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("tool.pak.fsbk"))
                .andExpect(jsonPath("$.type").value("others"));

        String storageName = jdbcTemplate.queryForObject(
                "SELECT storage_name FROM fs_file WHERE original_name = ?", String.class, "tool.pak.fsbk");
        String extension = jdbcTemplate.queryForObject(
                "SELECT extension FROM fs_file WHERE original_name = ?", String.class, "tool.pak.fsbk");
        assertThat(extension).isEqualTo("fsbk");
        assertThat(storageName).endsWith(".fsbk");
        assertThat(Files.exists(storageDir.resolve(storageName))).isTrue();
    }

    /**
     * 验证同名文件上传不会覆盖存储文件。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void uploadShouldRenameStorageFileForSameOriginalName() throws Exception {
        upload("same.txt", "text/plain", "one".getBytes(), "10.0.0.4")
                .andExpect(status().isOk());
        upload("same.txt", "text/plain", "two".getBytes(), "10.0.0.4")
                .andExpect(status().isOk());

        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM fs_file WHERE original_name = ?", Integer.class, "same.txt");
        Integer distinctCount = jdbcTemplate.queryForObject("SELECT COUNT(DISTINCT storage_name) FROM fs_file WHERE original_name = ?", Integer.class, "same.txt");
        assertThat(count).isEqualTo(2);
        assertThat(distinctCount).isEqualTo(2);
    }

    /**
     * 验证文件列表按上传时间倒序，且上传者展示最新备注。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void listFilesShouldReturnUploadedFilesWithLatestUserRemark() throws Exception {
        upload("first.txt", "text/plain", "first".getBytes(), "10.0.0.5")
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/users/current/remark")
                        .contentType("application/json")
                        .content("{\"remarkName\":\"会议室电脑\"}")
                        .with(request -> {
                            request.setRemoteAddr("10.0.0.5");
                            return request;
                        }))
                .andExpect(status().isOk());
        upload("second.txt", "text/plain", "second".getBytes(), "10.0.0.6")
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/files"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("second.txt"))
                .andExpect(jsonPath("$[1].name").value("first.txt"))
                .andExpect(jsonPath("$[1].uploader").value("会议室电脑"));
    }

    /**
     * 验证单文件下载返回真实内容并增加下载次数。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void downloadShouldReturnContentAndIncrementCount() throws Exception {
        Long fileId = uploadAndReturnId("download.txt", "download".getBytes(), "10.0.0.7");

        mockMvc.perform(get("/api/files/{fileId}/download", fileId))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("download.txt")))
                .andExpect(content().bytes("download".getBytes()));

        Long downloads = jdbcTemplate.queryForObject("SELECT download_count FROM fs_file WHERE id = ?", Long.class, fileId);
        assertThat(downloads).isEqualTo(1L);
    }

    /**
     * 验证下载不存在文件返回 404。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void downloadShouldReturnNotFoundForMissingFile() throws Exception {
        mockMvc.perform(get("/api/files/{fileId}/download", 999L))
                .andExpect(status().isNotFound());
    }

    /**
     * 验证上传者可以删除公开文件并清理实体文件。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void uploaderShouldDeleteOwnPublicFile() throws Exception {
        Long fileId = uploadAndReturnId("delete-me.txt", "content".getBytes(), "10.0.0.12");
        String storageName = storageName(fileId);

        mockMvc.perform(delete("/api/files/{fileId}", fileId)
                        .with(request -> {
                            request.setRemoteAddr("10.0.0.12");
                            return request;
                        }))
                .andExpect(status().isNoContent());

        assertThat(fileCount(fileId)).isEqualTo(0);
        assertThat(Files.exists(storageDir.resolve(storageName))).isFalse();
        mockMvc.perform(get("/api/files/{fileId}/download", fileId))
                .andExpect(status().isNotFound());
    }

    /**
     * 验证非上传者不能删除公开文件。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void otherUserShouldNotDeletePublicFile() throws Exception {
        Long fileId = uploadAndReturnId("protected.txt", "content".getBytes(), "10.0.0.13");
        String storageName = storageName(fileId);

        mockMvc.perform(delete("/api/files/{fileId}", fileId)
                        .with(request -> {
                            request.setRemoteAddr("10.0.0.14");
                            return request;
                        }))
                .andExpect(status().isForbidden());

        assertThat(fileCount(fileId)).isEqualTo(1);
        assertThat(Files.exists(storageDir.resolve(storageName))).isTrue();
    }

    /**
     * 验证删除不存在的文件返回 404。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void deleteShouldReturnNotFoundForMissingFile() throws Exception {
        mockMvc.perform(delete("/api/files/{fileId}", 999L)
                        .with(request -> {
                            request.setRemoteAddr("10.0.0.15");
                            return request;
                        }))
                .andExpect(status().isNotFound());
    }

    /**
     * 验证批量下载返回 zip 并更新下载次数。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void batchDownloadShouldReturnZipAndIncrementCounts() throws Exception {
        Long firstId = uploadAndReturnId("a.txt", "a".getBytes(), "10.0.0.8");
        Long secondId = uploadAndReturnId("b.txt", "b".getBytes(), "10.0.0.8");

        MvcResult asyncResult = mockMvc.perform(post("/api/files/batch-download")
                        .contentType("application/json")
                        .content("{\"fileIds\":[" + firstId + "," + secondId + "]}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/zip"))
                .andReturn();
        asyncResult = mockMvc.perform(asyncDispatch(asyncResult))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/zip"))
                .andReturn();

        Set<String> entryNames = zipEntryNames(asyncResult.getResponse().getContentAsByteArray());
        assertThat(entryNames).contains("a.txt", "b.txt");
        assertThat(downloadCount(firstId)).isEqualTo(1L);
        assertThat(downloadCount(secondId)).isEqualTo(1L);
    }

    /**
     * 验证批量下载 zip 内同名条目会自动追加序号。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void batchDownloadShouldAvoidDuplicateZipEntryNames() throws Exception {
        Long firstId = uploadAndReturnId("same.txt", "a".getBytes(), "10.0.0.9");
        Long secondId = uploadAndReturnId("same.txt", "b".getBytes(), "10.0.0.9");

        MvcResult asyncResult = mockMvc.perform(post("/api/files/batch-download")
                        .contentType("application/json")
                        .content("{\"fileIds\":[" + firstId + "," + secondId + "]}"))
                .andExpect(status().isOk())
                .andExpect(request().asyncStarted())
                .andReturn();
        asyncResult = mockMvc.perform(asyncDispatch(asyncResult))
                .andExpect(status().isOk())
                .andReturn();

        Set<String> entryNames = zipEntryNames(asyncResult.getResponse().getContentAsByteArray());
        assertThat(entryNames).contains("same.txt", "same (1).txt");
    }

    /**
     * 验证批量下载包含不存在 ID 时返回 404。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void batchDownloadShouldReturnNotFoundForMissingId() throws Exception {
        Long fileId = uploadAndReturnId("exists.txt", "a".getBytes(), "10.0.0.10");

        mockMvc.perform(post("/api/files/batch-download")
                        .contentType("application/json")
                        .content("{\"fileIds\":[" + fileId + ",999]}"))
                .andExpect(status().isNotFound());
    }

    /**
     * 验证 Markdown 文件预览返回渲染后的 HTML，且不增加下载次数。
     *
     * @throws Exception MockMvc 异常
     */
    @Test
    void previewShouldRenderMarkdownHtmlWithoutIncrementingDownloads() throws Exception {
        upload("readme.md", "text/markdown",
                "# Hello\n\n<script>alert(1)</script>".getBytes(), "10.0.0.11")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.previewUrl").isNotEmpty());
        Long fileId = jdbcTemplate.queryForObject("SELECT id FROM fs_file", Long.class);

        mockMvc.perform(get("/api/files/{fileId}/preview", fileId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("<h1>Hello</h1>")))
                .andExpect(content().string(not(containsString("<script>"))))
                .andExpect(header().string("Content-Security-Policy", containsString("sandbox")));

        Long downloads = jdbcTemplate.queryForObject("SELECT download_count FROM fs_file WHERE id = ?", Long.class, fileId);
        assertThat(downloads).isZero();
    }

    /**
     * 执行上传请求。
     *
     * @param fileName 文件名
     * @param contentType MIME 类型
     * @param content 文件内容
     * @param remoteAddr 远端 IP
     * @return 结果断言对象
     * @throws Exception MockMvc 异常
     */
    private org.springframework.test.web.servlet.ResultActions upload(String fileName, String contentType, byte[] content, String remoteAddr) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", fileName, contentType, content);
        return mockMvc.perform(multipart("/api/files")
                .file(file)
                .with(request -> {
                    request.setRemoteAddr(remoteAddr);
                    return request;
                }));
    }

    /**
     * 上传文件并返回文件 ID。
     *
     * @param fileName 文件名
     * @param content 文件内容
     * @param remoteAddr 远端 IP
     * @return 文件 ID
     * @throws Exception MockMvc 异常
     */
    private Long uploadAndReturnId(String fileName, byte[] content, String remoteAddr) throws Exception {
        upload(fileName, "text/plain", content, remoteAddr)
                .andExpect(status().isOk());
        return jdbcTemplate.queryForObject("SELECT id FROM fs_file WHERE original_name = ? ORDER BY id DESC LIMIT 1", Long.class, fileName);
    }

    /**
     * 读取 zip 包条目名。
     *
     * @param zipContent zip 二进制内容
     * @return 条目名集合
     * @throws Exception zip 读取异常
     */
    private Set<String> zipEntryNames(byte[] zipContent) throws Exception {
        Set<String> entryNames = new HashSet<String>();
        try (ZipInputStream zipInputStream = new ZipInputStream(new ByteArrayInputStream(zipContent))) {
            ZipEntry entry;
            while ((entry = zipInputStream.getNextEntry()) != null) {
                entryNames.add(entry.getName());
            }
        }
        return entryNames;
    }

    /**
     * 查询下载次数。
     *
     * @param fileId 文件 ID
     * @return 下载次数
     */
    private Long downloadCount(Long fileId) {
        return jdbcTemplate.queryForObject("SELECT download_count FROM fs_file WHERE id = ?", Long.class, fileId);
    }

    /**
     * 查询存储文件名。
     *
     * @param fileId 文件 ID
     * @return 存储文件名
     */
    private String storageName(Long fileId) {
        return jdbcTemplate.queryForObject("SELECT storage_name FROM fs_file WHERE id = ?", String.class, fileId);
    }

    /**
     * 查询文件记录数量。
     *
     * @param fileId 文件 ID
     * @return 文件记录数量
     */
    private Integer fileCount(Long fileId) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM fs_file WHERE id = ?", Integer.class, fileId);
    }
}
