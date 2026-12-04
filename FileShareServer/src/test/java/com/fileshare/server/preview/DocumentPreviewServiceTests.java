package com.fileshare.server.preview;

import java.awt.geom.Rectangle2D;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.fileshare.server.file.SharedFileRecord;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTextBox;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 文档预览渲染测试。
 *
 * @author by AI.Coding
 */
class DocumentPreviewServiceTests {

    /**
     * 测试临时目录。
     */
    @TempDir
    Path tempDir;

    /**
     * 验证 Markdown 渲染标题、表格并丢弃原始 HTML。
     *
     * @throws Exception 测试异常
     */
    @Test
    void markdownShouldRenderAndDropRawHtml() throws Exception {
        Path path = tempDir.resolve("readme.md");
        Files.write(path, ("# Hello\n\n- one\n- two\n\n<script>alert(1)</script>\n\n"
                + "| A | B |\n|---|---|\n| 1 | 2 |").getBytes(StandardCharsets.UTF_8));
        DocumentPreviewService service = newService();

        PreviewContent content = service.preview(record("readme.md", "md", Files.size(path)), path);
        String html = new String(content.getHtmlBytes(), StandardCharsets.UTF_8);

        assertThat(content.getMediaType().getType()).isEqualTo("text");
        assertThat(content.getMediaType().getSubtype()).isEqualTo("html");
        assertThat(content.getMediaType().getCharset()).isEqualTo(StandardCharsets.UTF_8);
        assertThat(html).contains("<h1>Hello</h1>");
        assertThat(html).contains("<li>one</li>");
        assertThat(html).contains("<table>");
        assertThat(html).doesNotContain("<script>");
        assertThat(html).doesNotContain("alert(1)");
    }

    /**
     * 验证纯文本预览会转义 HTML。
     *
     * @throws Exception 测试异常
     */
    @Test
    void textShouldEscapeHtml() throws Exception {
        Path path = tempDir.resolve("note.txt");
        Files.write(path, "<script>alert(1)</script>\n第二行".getBytes(StandardCharsets.UTF_8));
        DocumentPreviewService service = newService();

        PreviewContent content = service.preview(record("note.txt", "txt", Files.size(path)), path);
        String html = new String(content.getHtmlBytes(), StandardCharsets.UTF_8);

        assertThat(html).contains("&lt;script&gt;");
        assertThat(html).doesNotContain("<script>");
        assertThat(html).contains("第二行");
    }

    /**
     * 验证 Excel 预览输出单元格内容。
     *
     * @throws Exception 测试异常
     */
    @Test
    void xlsxShouldRenderCellValues() throws Exception {
        Path path = tempDir.resolve("data.xlsx");
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("数据");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("姓名");
            header.createCell(1).setCellValue("张三");
            try (OutputStream outputStream = Files.newOutputStream(path)) {
                workbook.write(outputStream);
            }
        }
        DocumentPreviewService service = newService();

        PreviewContent content = service.preview(record("data.xlsx", "xlsx", Files.size(path)), path);
        String html = new String(content.getHtmlBytes(), StandardCharsets.UTF_8);

        assertThat(html).contains("数据");
        assertThat(html).contains("姓名");
        assertThat(html).contains("张三");
    }

    /**
     * 验证 Word 预览输出段落文本。
     *
     * @throws Exception 测试异常
     */
    @Test
    void docxShouldRenderParagraphs() throws Exception {
        Path path = tempDir.resolve("doc.docx");
        try (XWPFDocument document = new XWPFDocument();
             OutputStream outputStream = Files.newOutputStream(path)) {
            XWPFParagraph paragraph = document.createParagraph();
            paragraph.createRun().setText("Hello Word");
            document.write(outputStream);
        }
        DocumentPreviewService service = newService();

        PreviewContent content = service.preview(record("doc.docx", "docx", Files.size(path)), path);
        String html = new String(content.getHtmlBytes(), StandardCharsets.UTF_8);

        assertThat(html).contains("Hello Word");
    }

    /**
     * 验证 PPT 预览输出幻灯片文本。
     *
     * @throws Exception 测试异常
     */
    @Test
    void pptxShouldRenderSlideText() throws Exception {
        Path path = tempDir.resolve("slides.pptx");
        try (XMLSlideShow slideShow = new XMLSlideShow();
             OutputStream outputStream = Files.newOutputStream(path)) {
            XSLFSlide slide = slideShow.createSlide();
            XSLFTextBox textBox = slide.createTextBox();
            textBox.setAnchor(new Rectangle2D.Double(50, 50, 400, 100));
            textBox.setText("Hello PPT");
            slideShow.write(outputStream);
        }
        DocumentPreviewService service = newService();

        PreviewContent content = service.preview(record("slides.pptx", "pptx", Files.size(path)), path);
        String html = new String(content.getHtmlBytes(), StandardCharsets.UTF_8);

        assertThat(html).contains("第 1 页");
        assertThat(html).contains("Hello PPT");
    }

    /**
     * 验证 PDF 直接返回原文件。
     *
     * @throws Exception 测试异常
     */
    @Test
    void pdfShouldReturnBinaryContent() throws Exception {
        Path path = tempDir.resolve("manual.pdf");
        Files.write(path, "%PDF-1.4".getBytes(StandardCharsets.UTF_8));
        DocumentPreviewService service = newService();

        PreviewContent content = service.preview(record("manual.pdf", "pdf", Files.size(path)), path);

        assertThat(content.isHtml()).isFalse();
        assertThat(content.getMediaType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(content.getFilePath()).isEqualTo(path);
    }

    /**
     * 验证 Office 文件超过大小限制时返回提示页。
     *
     * @throws Exception 测试异常
     */
    @Test
    void oversizedOfficeShouldReturnNotice() throws Exception {
        Path path = tempDir.resolve("big.docx");
        try (XWPFDocument document = new XWPFDocument();
             OutputStream outputStream = Files.newOutputStream(path)) {
            document.createParagraph().createRun().setText("too large");
            document.write(outputStream);
        }
        PreviewProperties properties = new PreviewProperties();
        properties.setOfficeMaxBytes(4);
        DocumentPreviewService service = new DocumentPreviewService(
                properties, new OfficePreviewRenderer(properties));

        PreviewContent content = service.preview(record("big.docx", "docx", Files.size(path)), path);
        String html = new String(content.getHtmlBytes(), StandardCharsets.UTF_8);

        assertThat(html).contains("文件过大");
    }

    /**
     * 验证不支持的类型返回 415。
     */
    @Test
    void unsupportedExtensionShouldReject() {
        DocumentPreviewService service = newService();

        assertThatThrownBy(() -> service.preview(record("archive.zip", "zip", 10L), tempDir.resolve("missing.zip")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE));
    }

    /**
     * 创建预览服务。
     *
     * @return 预览服务
     */
    private DocumentPreviewService newService() {
        PreviewProperties properties = new PreviewProperties();
        return new DocumentPreviewService(properties, new OfficePreviewRenderer(properties));
    }

    /**
     * 创建测试文件记录。
     *
     * @param name 原始文件名
     * @param extension 扩展名
     * @param size 文件大小
     * @return 文件记录
     */
    private SharedFileRecord record(String name, String extension, long size) {
        SharedFileRecord record = new SharedFileRecord();
        record.setId(1L);
        record.setOriginalName(name);
        record.setStorageName("storage-" + extension);
        record.setExtension(extension);
        record.setContentType("application/octet-stream");
        record.setSizeBytes(size);
        record.setCategory("documents");
        return record;
    }
}