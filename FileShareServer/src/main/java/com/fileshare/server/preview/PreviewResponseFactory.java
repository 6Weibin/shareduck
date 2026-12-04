package com.fileshare.server.preview;

import java.nio.charset.StandardCharsets;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

/**
 * 在线预览响应构建工具。
 *
 * @author by AI.Coding
 */
public final class PreviewResponseFactory {

    private static final String HTML_CONTENT_SECURITY_POLICY =
            "sandbox; default-src 'none'; style-src 'unsafe-inline'; img-src data:";

    private PreviewResponseFactory() {
    }

    /**
     * 构建预览响应。
     *
     * @param content 预览内容
     * @return 预览响应
     */
    public static ResponseEntity<Resource> build(PreviewContent content) {
        Resource resource = content.isHtml()
                ? new ByteArrayResource(content.getHtmlBytes())
                : new FileSystemResource(content.getFilePath());
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .contentType(content.getMediaType())
                .contentLength(content.getContentLength())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline()
                                .filename(content.getFileName(), StandardCharsets.UTF_8)
                                .build()
                                .toString());
        if (content.isHtml()) {
            // 服务端生成的 HTML 禁止脚本执行，避免 Markdown 原始 HTML 或文档内容触发 XSS。
            builder.header(HttpHeaders.CACHE_CONTROL, "no-store");
            builder.header("Content-Security-Policy", HTML_CONTENT_SECURITY_POLICY);
            builder.header("X-Content-Type-Options", "nosniff");
        } else {
            builder.header(HttpHeaders.CACHE_CONTROL, "private, max-age=300");
        }
        return builder.body(resource);
    }
}