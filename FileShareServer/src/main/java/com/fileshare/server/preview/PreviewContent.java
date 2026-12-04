package com.fileshare.server.preview;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import org.springframework.http.MediaType;

/**
 * 在线预览响应内容，二选一：实体文件或服务端生成的 HTML。
 *
 * @author by AI.Coding
 */
public class PreviewContent {

    private final Path filePath;
    private final byte[] htmlBytes;
    private final MediaType mediaType;
    private final String fileName;
    private final long contentLength;

    /**
     * 创建预览内容。
     *
     * @param filePath 实体文件路径
     * @param htmlBytes 生成的 HTML 字节
     * @param mediaType 媒体类型
     * @param fileName 文件名
     * @param contentLength 内容长度
     */
    private PreviewContent(Path filePath, byte[] htmlBytes, MediaType mediaType, String fileName, long contentLength) {
        this.filePath = filePath;
        this.htmlBytes = htmlBytes;
        this.mediaType = mediaType;
        this.fileName = fileName;
        this.contentLength = contentLength;
    }

    /**
     * 创建实体文件预览内容。
     *
     * @param filePath 实体文件路径
     * @param contentLength 内容长度
     * @param mediaType 媒体类型
     * @param fileName 文件名
     * @return 预览内容
     */
    public static PreviewContent binary(Path filePath, long contentLength, MediaType mediaType, String fileName) {
        return new PreviewContent(filePath, null, mediaType, fileName, contentLength);
    }

    /**
     * 创建服务端渲染的 HTML 预览内容。
     *
     * @param htmlBytes HTML 字节
     * @param fileName 文件名
     * @return 预览内容
     */
    public static PreviewContent html(byte[] htmlBytes, String fileName) {
        return new PreviewContent(null, htmlBytes,
                new MediaType("text", "html", StandardCharsets.UTF_8), fileName, htmlBytes.length);
    }

    /**
     * 判断是否为生成的 HTML 内容。
     *
     * @return true 表示 HTML
     */
    public boolean isHtml() {
        return htmlBytes != null;
    }

    /**
     * 返回实体文件路径。
     *
     * @return 文件路径，HTML 内容返回 null
     */
    public Path getFilePath() {
        return filePath;
    }

    /**
     * 返回 HTML 字节。
     *
     * @return HTML 字节，实体文件返回 null
     */
    public byte[] getHtmlBytes() {
        return htmlBytes;
    }

    /**
     * 返回媒体类型。
     *
     * @return 媒体类型
     */
    public MediaType getMediaType() {
        return mediaType;
    }

    /**
     * 返回文件名。
     *
     * @return 文件名
     */
    public String getFileName() {
        return fileName;
    }

    /**
     * 返回内容长度。
     *
     * @return 字节数
     */
    public long getContentLength() {
        return contentLength;
    }
}