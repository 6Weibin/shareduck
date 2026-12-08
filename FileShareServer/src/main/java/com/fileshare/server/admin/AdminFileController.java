package com.fileshare.server.admin;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import com.fileshare.server.file.DownloadFile;
import com.fileshare.server.preview.DocumentPreviewService;
import com.fileshare.server.preview.PreviewResponseFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 管理端全量文件接口。
 *
 * @author by AI.Coding
 */
@RestController
@RequestMapping("/api/admin/files")
public class AdminFileController {

    private final AdminFileService adminFileService;
    private final DocumentPreviewService documentPreviewService;

    public AdminFileController(AdminFileService adminFileService,
                               DocumentPreviewService documentPreviewService) {
        this.adminFileService = adminFileService;
        this.documentPreviewService = documentPreviewService;
    }

    @GetMapping
    public AdminFilePageResponse list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "all") String scope,
            @RequestParam(defaultValue = "uploadedAt") String sort,
            @RequestParam(defaultValue = "desc") String order) {
        return adminFileService.list(page, size, keyword, category, scope, sort, order);
    }

    /**
     * 管理员上传文件到公开共享区。
     *
     * @param file 上传文件
     * @return 文件响应
     */
    @PostMapping
    public ResponseEntity<AdminFileResponse> upload(@RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(adminFileService.upload(file));
    }

    @GetMapping("/{fileId}/download")
    public ResponseEntity<Resource> download(@PathVariable Long fileId) {
        DownloadFile download = adminFileService.prepareDownload(fileId);
        FileSystemResource resource = new FileSystemResource(download.getPath().toFile());
        MediaType mediaType = MediaTypeFactory.getMediaType(download.getRecord().getOriginalName())
                .orElse(MediaType.APPLICATION_OCTET_STREAM);
        return ResponseEntity.ok()
                .contentType(mediaType)
                .contentLength(download.getRecord().getSizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(download.getRecord().getOriginalName(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .body(resource);
    }

    @GetMapping("/{fileId}/preview")
    public ResponseEntity<Resource> preview(@PathVariable Long fileId) {
        DownloadFile preview = adminFileService.preparePreview(fileId);
        return PreviewResponseFactory.build(
                documentPreviewService.preview(preview.getRecord(), preview.getPath()));
    }

    @DeleteMapping("/{fileId}")
    public ResponseEntity<Void> delete(@PathVariable Long fileId) {
        adminFileService.delete(fileId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/batch-delete")
    public ResponseEntity<Map<String, Object>> batchDelete(
            @RequestBody(required = false) BatchDeleteRequest requestBody) {
        return ResponseEntity.ok(adminFileService.batchDelete(
                requestBody == null ? null : requestBody.getIds()));
    }
}
