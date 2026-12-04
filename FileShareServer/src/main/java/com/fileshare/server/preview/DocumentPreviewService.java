package com.fileshare.server.preview;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.fileshare.server.file.SharedFileRecord;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.HtmlBlock;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.NodeRenderer;
import org.commonmark.renderer.html.HtmlRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

/**
 * 文档在线预览服务。
 *
 * <p>Markdown、TXT 与 Office 文档在服务端渲染为安全 HTML；PDF、图片和视频直接以内联方式返回原文件。</p>
 *
 * @author by AI.Coding
 */
@Service
public class DocumentPreviewService {

    private static final Logger LOGGER = LoggerFactory.getLogger(DocumentPreviewService.class);

    private static final List<org.commonmark.Extension> MARKDOWN_EXTENSIONS =
            Collections.unmodifiableList(Arrays.<org.commonmark.Extension>asList(TablesExtension.create()));

    private static final Parser MARKDOWN_PARSER = Parser.builder()
            .extensions(MARKDOWN_EXTENSIONS)
            .build();

    /**
     * 丢弃 Markdown 中的原始 HTML，避免注入脚本。
     */
    private static final NodeRenderer DROP_RAW_HTML_RENDERER = new NodeRenderer() {
        @Override
        public Set<Class<? extends Node>> getNodeTypes() {
            return new HashSet<Class<? extends Node>>(Arrays.asList(HtmlInline.class, HtmlBlock.class));
        }

        @Override
        public void render(Node node) {
            // 原始 HTML 不输出。
        }
    };

    private static final HtmlRenderer MARKDOWN_RENDERER = HtmlRenderer.builder()
            .extensions(MARKDOWN_EXTENSIONS)
            .sanitizeUrls(true)
            .nodeRendererFactory(context -> DROP_RAW_HTML_RENDERER)
            .build();

    private final PreviewProperties previewProperties;
    private final OfficePreviewRenderer officePreviewRenderer;

    /**
     * 创建文档预览服务。
     *
     * @param previewProperties 预览配置
     * @param officePreviewRenderer Office 渲染器
     */
    public DocumentPreviewService(PreviewProperties previewProperties,
                                  OfficePreviewRenderer officePreviewRenderer) {
        this.previewProperties = previewProperties;
        this.officePreviewRenderer = officePreviewRenderer;
    }

    /**
     * 生成文件预览内容。
     *
     * @param record 文件记录
     * @param path 实体文件路径
     * @return 预览内容
     */
    public PreviewContent preview(SharedFileRecord record, Path path) {
        String extension = normalizeExtension(record.getExtension());
        if (!PreviewTypes.supports(extension)) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Preview not supported");
        }
        try {
            if (PreviewTypes.isImage(extension) || PreviewTypes.isVideo(extension)) {
                return PreviewContent.binary(path, record.getSizeBytes(),
                        resolveMediaType(record, extension), record.getOriginalName());
            }
            if (PreviewTypes.isPdf(extension)) {
                return PreviewContent.binary(path, record.getSizeBytes(),
                        MediaType.APPLICATION_PDF, record.getOriginalName());
            }
            long fileSize = Files.size(path);
            if (PreviewTypes.isMarkdown(extension)) {
                if (fileSize > previewProperties.getTextMaxBytes()) {
                    return oversized(record, "Markdown");
                }
                String body = MARKDOWN_RENDERER.render(MARKDOWN_PARSER.parse(readText(path)));
                return htmlPage(record, "<article class=\"markdown\">" + body + "</article>");
            }
            if (PreviewTypes.isText(extension)) {
                if (fileSize > previewProperties.getTextMaxBytes()) {
                    return oversized(record, "文本");
                }
                String body = "<pre class=\"plain-text\">" + escape(readText(path)) + "</pre>";
                return htmlPage(record, body);
            }
            if (PreviewTypes.isOffice(extension)) {
                if (fileSize > previewProperties.getOfficeMaxBytes()) {
                    return oversized(record, "Office");
                }
                try {
                    String body = officePreviewRenderer.render(path, extension);
                    if (body == null || body.trim().isEmpty()) {
                        return noticePage(record, "暂无可展示的内容", "文档中没有可提取的文字或表格内容，请下载后查看。");
                    }
                    return htmlPage(record, "<article class=\"office\">" + body + "</article>");
                } catch (Exception ex) {
                    LOGGER.warn("Failed to render office preview, fileId={}, extension={}",
                            record.getId(), extension, ex);
                    return noticePage(record, "无法解析该文档", "文档可能已损坏或格式不受支持，请下载后查看。");
                }
            }
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Preview not supported");
        } catch (IOException ex) {
            LOGGER.warn("Failed to read file for preview, fileId={}", record.getId(), ex);
            return noticePage(record, "无法读取文件", "文件暂时不可读，请稍后重试或下载后查看。");
        }
    }

    /**
     * 读取文本文件，优先 UTF-8，失败时回退 GBK。
     *
     * @param path 文件路径
     * @return 文本内容
     * @throws IOException 读取异常
     */
    private String readText(Path path) throws IOException {
        byte[] bytes = Files.readAllBytes(path);
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException ex) {
            text = new String(bytes, Charset.forName("GBK"));
        }
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        return text;
    }

    /**
     * 构建 HTML 预览页。
     *
     * @param record 文件记录
     * @param body 页面正文
     * @return 预览内容
     */
    private PreviewContent htmlPage(SharedFileRecord record, String body) {
        String html = "<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"UTF-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
                + "<title>" + escape(record.getOriginalName()) + "</title>"
                + "<style>" + PAGE_STYLES + "</style></head><body><main>" + body + "</main></body></html>";
        return PreviewContent.html(html.getBytes(StandardCharsets.UTF_8), record.getOriginalName());
    }

    /**
     * 构建提示页。
     *
     * @param record 文件记录
     * @param title 提示标题
     * @param message 提示内容
     * @return 预览内容
     */
    private PreviewContent noticePage(SharedFileRecord record, String title, String message) {
        String body = "<div class=\"notice\"><strong>" + escape(title) + "</strong><p>"
                + escape(message) + "</p></div>";
        return htmlPage(record, body);
    }

    /**
     * 构建文件过大提示页。
     *
     * @param record 文件记录
     * @param type 文档类型
     * @return 预览内容
     */
    private PreviewContent oversized(SharedFileRecord record, String type) {
        return noticePage(record, "文件过大",
                type + " 文件超过在线预览大小限制（" + readableSize(previewProperties.getOfficeMaxBytes())
                        + "），请下载后查看。");
    }

    /**
     * 解析文件媒体类型。
     *
     * @param record 文件记录
     * @param extension 扩展名
     * @return 媒体类型
     */
    private MediaType resolveMediaType(SharedFileRecord record, String extension) {
        String contentType = record.getContentType();
        if (contentType != null && contentType.trim().length() > 0) {
            try {
                return MediaType.parseMediaType(contentType);
            } catch (IllegalArgumentException ignored) {
                // 客户端上报的 Content-Type 不可用时回退到扩展名映射。
            }
        }
        if ("png".equals(extension)) {
            return MediaType.IMAGE_PNG;
        }
        if ("jpg".equals(extension) || "jpeg".equals(extension)) {
            return MediaType.IMAGE_JPEG;
        }
        if ("gif".equals(extension)) {
            return MediaType.IMAGE_GIF;
        }
        if ("webp".equals(extension)) {
            return MediaType.parseMediaType("image/webp");
        }
        if ("svg".equals(extension)) {
            return MediaType.parseMediaType("image/svg+xml");
        }
        if ("mp4".equals(extension)) {
            return MediaType.parseMediaType("video/mp4");
        }
        if ("webm".equals(extension)) {
            return MediaType.parseMediaType("video/webm");
        }
        if ("mov".equals(extension)) {
            return MediaType.parseMediaType("video/quicktime");
        }
        if ("avi".equals(extension)) {
            return MediaType.parseMediaType("video/x-msvideo");
        }
        if ("mkv".equals(extension)) {
            return MediaType.parseMediaType("video/x-matroska");
        }
        return MediaType.APPLICATION_OCTET_STREAM;
    }

    /**
     * 规范化扩展名。
     *
     * @param extension 原始扩展名
     * @return 小写扩展名
     */
    private String normalizeExtension(String extension) {
        return extension == null ? "" : extension.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * 转义 HTML。
     *
     * @param value 原始文本
     * @return 转义结果
     */
    private String escape(String value) {
        return HtmlUtils.htmlEscape(value == null ? "" : value);
    }

    /**
     * 输出便于阅读的文件大小。
     *
     * @param bytes 字节数
     * @return 展示文本
     */
    private String readableSize(long bytes) {
        if (bytes >= 1024 * 1024) {
            return (bytes / (1024 * 1024)) + " MB";
        }
        return (bytes / 1024) + " KB";
    }

    /**
     * 预览页样式。
     */
    private static final String PAGE_STYLES =
            "*{box-sizing:border-box}"
                    + "html,body{margin:0;padding:0;background:#fff}"
                    + "body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI','PingFang SC','Hiragino Sans GB','Microsoft YaHei',sans-serif;"
                    + "color:#1a1d2e;line-height:1.75;font-size:14px}"
                    + "main{padding:28px 32px 64px;max-width:1080px;margin:0 auto}"
                    + "h1,h2,h3,h4{line-height:1.35;margin:1.2em 0 .6em;font-weight:700}"
                    + "h1{font-size:24px;border-bottom:1px solid #edf0f7;padding-bottom:10px}"
                    + "h2{font-size:20px}h3{font-size:16px}h4{font-size:15px}"
                    + "p{margin:.6em 0}"
                    + "ul,ol{padding-left:1.5em;margin:.6em 0}li{margin:.25em 0}"
                    + "pre{background:#f5f6fa;border:1px solid #edf0f7;border-radius:10px;padding:12px 14px;"
                    + "overflow:auto;font-size:12px;line-height:1.6}"
                    + "code{font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;font-size:.92em;"
                    + "background:#f5f6fa;border-radius:4px;padding:1px 4px}"
                    + "pre code{background:transparent;padding:0}"
                    + "blockquote{margin:.8em 0;padding:.2em 0 .2em 12px;border-left:3px solid #dde1ee;color:#5b6478}"
                    + "table{border-collapse:collapse;width:100%;margin:.8em 0;font-size:13px;background:#fff}"
                    + "th,td{border:1px solid #e0e4ef;padding:6px 10px;text-align:left;vertical-align:top}"
                    + "th{background:#f5f6fa;font-weight:600}"
                    + "img{max-width:100%;height:auto}a{color:#5b6af0}"
                    + "hr{border:none;border-top:1px solid #edf0f7;margin:1.4em 0}"
                    + ".sheet{overflow-x:auto;margin-bottom:24px}"
                    + ".sheet table{width:max-content;min-width:100%}"
                    + ".slide{border:1px solid #edf0f7;border-radius:12px;padding:14px 18px;"
                    + "margin:0 0 16px;background:#fbfcff}"
                    + ".slide h3{margin-top:0;color:#5b6af0;font-size:14px}"
                    + ".plain-text{white-space:pre-wrap;word-break:break-word;background:#f8f9fc;"
                    + "border:1px solid #edf0f7;border-radius:12px;padding:16px;font-size:13px;line-height:1.7}"
                    + ".notice{border:1px solid #fde68a;background:#fffbeb;border-radius:12px;"
                    + "padding:16px 18px;color:#92400e}"
                    + ".notice strong{display:block;margin-bottom:6px}"
                    + ".truncated{color:#9aa2b5;font-size:12px;margin-top:8px}";
}