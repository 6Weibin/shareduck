package com.fileshare.server.file;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.servlet.http.HttpServletRequest;

import com.fileshare.server.preview.DocumentPreviewService;
import com.fileshare.server.preview.PreviewResponseFactory;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/**
 * 共享文件接口控制器。
 *
 * @author by AI.Coding
 */
@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileService fileService;
    private final DocumentPreviewService documentPreviewService;

    /**
     * 创建共享文件接口控制器。
     *
     * @param fileService 共享文件业务服务
     * @param documentPreviewService 文档预览服务
     */
    public FileController(FileService fileService, DocumentPreviewService documentPreviewService) {
        this.fileService = fileService;
        this.documentPreviewService = documentPreviewService;
    }

    /**
     * 上传共享文件。
     *
     * @param file 上传文件
     * @param request HTTP 请求
     * @return 上传后的文件对象
     */
    @PostMapping
    public SharedFileResponse upload(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
        return fileService.upload(file, request);
    }

    /**
     * 查询共享文件列表。
     *
     * @return 共享文件列表
     */
    @GetMapping
    public List<SharedFileResponse> listFiles() {
        return fileService.listFiles();
    }

    /**
     * 下载单个共享文件。
     *
     * @param fileId 文件 ID
     * @return 文件下载响应
     */
    @GetMapping("/{fileId}/download")
    public ResponseEntity<Resource> download(@PathVariable Long fileId) {
        DownloadFile downloadFile = fileService.prepareDownload(fileId);
        FileSystemResource resource = new FileSystemResource(downloadFile.getPath().toFile());
        return ResponseEntity.ok()
                .contentType(resolveMediaType(downloadFile.getRecord()))
                .contentLength(downloadFile.getRecord().getSizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition(downloadFile.getRecord().getOriginalName()))
                .body(resource);
    }

    /**
     * 在线预览共享文件，图片/视频/PDF 返回原文件，Markdown/TXT/Office 返回渲染后的 HTML。
     *
     * @param fileId 文件 ID
     * @return 文件预览响应
     */
    @GetMapping("/{fileId}/preview")
    public ResponseEntity<Resource> preview(@PathVariable Long fileId) {
        DownloadFile previewFile = fileService.preparePreview(fileId);
        return PreviewResponseFactory.build(
                documentPreviewService.preview(previewFile.getRecord(), previewFile.getPath()));
    }

    /**
     * 批量下载共享文件 zip。
     *
     * @param request 批量下载请求
     * @return zip 下载响应
     */
    @PostMapping("/batch-download")
    public ResponseEntity<StreamingResponseBody> batchDownload(@RequestBody(required = false) BatchDownloadRequest request) {
        BatchDownloadPlan plan = fileService.prepareBatchDownload(request == null ? null : request.getFileIds());
        StreamingResponseBody body = outputStream -> {
            try (ZipOutputStream zipOutputStream = new ZipOutputStream(outputStream, StandardCharsets.UTF_8)) {
                for (BatchDownloadFile file : plan.getFiles()) {
                    ZipEntry zipEntry = new ZipEntry(file.getEntryName());
                    zipOutputStream.putNextEntry(zipEntry);
                    // 每个实体文件在 prepare 阶段已经确认可读，这里只负责流式写入 zip。
                    Files.copy(file.getPath(), zipOutputStream);
                    zipOutputStream.closeEntry();
                }
            }
        };
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/zip"))
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition(plan.getFileName()))
                .body(body);
    }

    /**
     * 删除当前用户上传的文件。
     *
     * @param fileId 文件 ID
     * @param request HTTP 请求
     * @return 空响应
     */
    @DeleteMapping("/{fileId}")
    public ResponseEntity<Void> delete(@PathVariable Long fileId, HttpServletRequest request) {
        fileService.deleteOwnedFile(fileId, request);
        return ResponseEntity.noContent().build();
    }

    /**
     * 解析下载响应媒体类型。
     *
     * @param record 文件记录
     * @return 媒体类型
     */
    private MediaType resolveMediaType(SharedFileRecord record) {
        if (record.getContentType() == null || record.getContentType().trim().length() == 0) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        try {
            return MediaType.parseMediaType(record.getContentType());
        } catch (IllegalArgumentException ex) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    /**
     * 生成下载响应 Content-Disposition。
     *
     * @param fileName 下载文件名
     * @return 响应头值
     */
    private String contentDisposition(String fileName) {
        return ContentDisposition.attachment()
                .filename(fileName, StandardCharsets.UTF_8)
                .build()
                .toString();
    }
}
