package com.fileshare.server.preview;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 在线预览支持的文件类型判断。
 *
 * @author by AI.Coding
 */
public final class PreviewTypes {

    private static final Set<String> IMAGE_EXTENSIONS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList("png", "jpg", "jpeg", "gif", "webp", "svg")));

    private static final Set<String> VIDEO_EXTENSIONS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList("mp4", "mov", "avi", "mkv", "webm")));

    private static final Set<String> MARKDOWN_EXTENSIONS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList("md", "markdown")));

    private static final Set<String> TEXT_EXTENSIONS = Collections.singleton("txt");

    private static final Set<String> OFFICE_EXTENSIONS = Collections.unmodifiableSet(
            new HashSet<String>(Arrays.asList("doc", "docx", "xls", "xlsx", "ppt", "pptx")));

    private PreviewTypes() {
    }

    /**
     * 判断扩展名是否支持在线预览。
     *
     * @param extension 文件扩展名
     * @return true 表示支持
     */
    public static boolean supports(String extension) {
        String normalized = normalize(extension);
        return isImage(normalized) || isVideo(normalized) || isPdf(normalized)
                || isMarkdown(normalized) || isText(normalized) || isOffice(normalized);
    }

    /**
     * 判断是否图片。
     *
     * @param extension 文件扩展名
     * @return true 表示图片
     */
    public static boolean isImage(String extension) {
        return IMAGE_EXTENSIONS.contains(normalize(extension));
    }

    /**
     * 判断是否视频。
     *
     * @param extension 文件扩展名
     * @return true 表示视频
     */
    public static boolean isVideo(String extension) {
        return VIDEO_EXTENSIONS.contains(normalize(extension));
    }

    /**
     * 判断是否 PDF。
     *
     * @param extension 文件扩展名
     * @return true 表示 PDF
     */
    public static boolean isPdf(String extension) {
        return "pdf".equals(normalize(extension));
    }

    /**
     * 判断是否 Markdown。
     *
     * @param extension 文件扩展名
     * @return true 表示 Markdown
     */
    public static boolean isMarkdown(String extension) {
        return MARKDOWN_EXTENSIONS.contains(normalize(extension));
    }

    /**
     * 判断是否纯文本。
     *
     * @param extension 文件扩展名
     * @return true 表示纯文本
     */
    public static boolean isText(String extension) {
        return TEXT_EXTENSIONS.contains(normalize(extension));
    }

    /**
     * 判断是否 Office 文档。
     *
     * @param extension 文件扩展名
     * @return true 表示 Office 文档
     */
    public static boolean isOffice(String extension) {
        return OFFICE_EXTENSIONS.contains(normalize(extension));
    }

    /**
     * 判断是否服务端渲染为 HTML 的文档类型。
     *
     * @param extension 文件扩展名
     * @return true 表示返回 HTML
     */
    public static boolean isHtmlRendered(String extension) {
        String normalized = normalize(extension);
        return isMarkdown(normalized) || isText(normalized) || isOffice(normalized);
    }

    /**
     * 规范化扩展名。
     *
     * @param extension 原始扩展名
     * @return 小写且不带点号的扩展名
     */
    private static String normalize(String extension) {
        if (extension == null) {
            return "";
        }
        String normalized = extension.trim().toLowerCase(Locale.ROOT);
        while (normalized.startsWith(".")) {
            normalized = normalized.substring(1);
        }
        return normalized;
    }
}