package com.fileshare.server.preview;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.usermodel.Range;
import org.apache.poi.sl.usermodel.Shape;
import org.apache.poi.sl.usermodel.Slide;
import org.apache.poi.sl.usermodel.SlideShow;
import org.apache.poi.sl.usermodel.SlideShowFactory;
import org.apache.poi.sl.usermodel.TextShape;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/**
 * Office 文档内容预览渲染器，基于 Apache POI 提取文本、表格与幻灯片内容。
 *
 * <p>预览以内容可读为目标，不还原原始排版；复杂版式、图片和图表会退化或忽略。</p>
 *
 * @author by AI.Coding
 */
@Component
public class OfficePreviewRenderer {

    private static final int MAX_SHEETS = 20;

    private final PreviewProperties previewProperties;

    /**
     * 创建 Office 预览渲染器。
     *
     * @param previewProperties 预览配置
     */
    public OfficePreviewRenderer(PreviewProperties previewProperties) {
        this.previewProperties = previewProperties;
    }

    /**
     * 按扩展名渲染 Office 文档内容为 HTML 片段。
     *
     * @param path 实体文件路径
     * @param extension 文件扩展名
     * @return HTML 片段
     * @throws IOException 读取或解析异常
     */
    public String render(Path path, String extension) throws IOException {
        String normalized = extension == null ? "" : extension.toLowerCase(Locale.ROOT);
        if ("docx".equals(normalized)) {
            return renderDocx(path);
        }
        if ("doc".equals(normalized)) {
            return renderDoc(path);
        }
        if ("xls".equals(normalized) || "xlsx".equals(normalized)) {
            return renderWorkbook(path);
        }
        if ("ppt".equals(normalized) || "pptx".equals(normalized)) {
            return renderSlides(path);
        }
        throw new IllegalArgumentException("Unsupported office extension: " + extension);
    }

    /**
     * 渲染 .docx 文档。
     *
     * @param path 文件路径
     * @return HTML 片段
     * @throws IOException 读取异常
     */
    private String renderDocx(Path path) throws IOException {
        StringBuilder html = new StringBuilder();
        try (InputStream inputStream = Files.newInputStream(path);
             XWPFDocument document = new XWPFDocument(inputStream)) {
            for (IBodyElement element : document.getBodyElements()) {
                if (element instanceof XWPFParagraph) {
                    html.append(renderParagraph((XWPFParagraph) element));
                } else if (element instanceof XWPFTable) {
                    html.append(renderTable((XWPFTable) element));
                }
            }
        }
        return html.toString();
    }

    /**
     * 渲染 Word 段落，识别常见标题样式。
     *
     * @param paragraph 段落
     * @return HTML 片段
     */
    private String renderParagraph(XWPFParagraph paragraph) {
        String text = paragraph.getText();
        if (text == null || text.trim().isEmpty()) {
            return "<p>&nbsp;</p>";
        }
        String escaped = escape(text).replace("\n", "<br/>");
        int headingLevel = resolveHeadingLevel(paragraph.getStyle());
        if (headingLevel > 0) {
            return "<h" + headingLevel + ">" + escaped + "</h" + headingLevel + ">";
        }
        return "<p>" + escaped + "</p>";
    }

    /**
     * 解析标题级别。
     *
     * @param style 段落样式
     * @return 1~3 表示标题级别，0 表示正文
     */
    private int resolveHeadingLevel(String style) {
        if (style == null) {
            return 0;
        }
        String normalized = style.toLowerCase(Locale.ROOT);
        if (normalized.contains("heading") || normalized.contains("标题")) {
            for (int level = 1; level <= 3; level++) {
                if (normalized.contains(String.valueOf(level))) {
                    return level;
                }
            }
        }
        if (normalized.matches("[1-3]")) {
            return Integer.parseInt(normalized);
        }
        return 0;
    }

    /**
     * 渲染 Word 表格。
     *
     * @param table 表格
     * @return HTML 片段
     */
    private String renderTable(XWPFTable table) {
        StringBuilder html = new StringBuilder("<table>");
        for (XWPFTableRow row : table.getRows()) {
            html.append("<tr>");
            for (XWPFTableCell cell : row.getTableCells()) {
                html.append("<td>").append(escape(cell.getText()).replace("\n", "<br/>")).append("</td>");
            }
            html.append("</tr>");
        }
        return html.append("</table>").toString();
    }

    /**
     * 渲染 .doc 文档。
     *
     * @param path 文件路径
     * @return HTML 片段
     * @throws IOException 读取异常
     */
    private String renderDoc(Path path) throws IOException {
        StringBuilder html = new StringBuilder();
        try (InputStream inputStream = Files.newInputStream(path);
             HWPFDocument document = new HWPFDocument(inputStream)) {
            Range range = document.getRange();
            int paragraphCount = Math.min(range.numParagraphs(), previewProperties.getOfficeMaxRows());
            for (int index = 0; index < paragraphCount; index++) {
                String text = range.getParagraph(index).text()
                        .replace("\r", "")
                        .replace("\u0007", "")
                        .replace("\u000c", "");
                if (!text.trim().isEmpty()) {
                    html.append("<p>").append(escape(text)).append("</p>");
                }
            }
        }
        return html.toString();
    }

    /**
     * 渲染 Excel 工作簿，输出每张工作表的表格内容。
     *
     * @param path 文件路径
     * @return HTML 片段
     * @throws IOException 读取异常
     */
    private String renderWorkbook(Path path) throws IOException {
        StringBuilder html = new StringBuilder();
        try (InputStream inputStream = Files.newInputStream(path);
             Workbook workbook = WorkbookFactory.create(inputStream)) {
            DataFormatter formatter = new DataFormatter();
            int sheetCount = Math.min(workbook.getNumberOfSheets(), MAX_SHEETS);
            for (int sheetIndex = 0; sheetIndex < sheetCount; sheetIndex++) {
                Sheet sheet = workbook.getSheetAt(sheetIndex);
                html.append("<h3>").append(escape(sheet.getSheetName())).append("</h3>");
                html.append("<div class=\"sheet\"><table>");
                int firstRow = Math.max(sheet.getFirstRowNum(), 0);
                int lastRow = Math.min(sheet.getLastRowNum(),
                        firstRow + previewProperties.getOfficeMaxRows() - 1);
                for (int rowIndex = firstRow; rowIndex <= lastRow; rowIndex++) {
                    Row row = sheet.getRow(rowIndex);
                    html.append("<tr>");
                    if (row != null) {
                        int lastCell = Math.min(row.getLastCellNum(), previewProperties.getOfficeMaxColumns());
                        for (int cellIndex = 0; cellIndex < lastCell; cellIndex++) {
                            Cell cell = row.getCell(cellIndex, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                            String value = cell == null ? "" : formatter.formatCellValue(cell);
                            html.append("<td>").append(escape(value)).append("</td>");
                        }
                    }
                    html.append("</tr>");
                }
                html.append("</table></div>");
                if (lastRow < sheet.getLastRowNum()) {
                    html.append("<p class=\"truncated\">表格内容过长，仅展示前 ")
                            .append(previewProperties.getOfficeMaxRows())
                            .append(" 行。</p>");
                }
            }
        }
        return html.toString();
    }

    /**
     * 渲染 PPT 文档，按页输出文本内容。
     *
     * @param path 文件路径
     * @return HTML 片段
     * @throws IOException 读取异常
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private String renderSlides(Path path) throws IOException {
        StringBuilder html = new StringBuilder();
        try (InputStream inputStream = Files.newInputStream(path);
             SlideShow slideShow = SlideShowFactory.create(inputStream)) {
            int slideIndex = 0;
            for (Object slideObject : slideShow.getSlides()) {
                if (slideIndex >= previewProperties.getOfficeMaxSlides()) {
                    html.append("<p class=\"truncated\">幻灯片过多，仅展示前 ")
                            .append(previewProperties.getOfficeMaxSlides())
                            .append(" 页。</p>");
                    break;
                }
                slideIndex++;
                Slide slide = (Slide) slideObject;
                html.append("<section class=\"slide\"><h3>第 ").append(slideIndex).append(" 页</h3>");
                for (Object shapeObject : slide.getShapes()) {
                    if (shapeObject instanceof TextShape) {
                        String text = ((TextShape) shapeObject).getText();
                        if (text != null && !text.trim().isEmpty()) {
                            html.append("<p>").append(escape(text).replace("\n", "<br/>")).append("</p>");
                        }
                    }
                }
                html.append("</section>");
            }
        }
        return html.toString();
    }

    /**
     * 转义 HTML 特殊字符。
     *
     * @param value 原始文本
     * @return 转义后的文本
     */
    private String escape(String value) {
        return HtmlUtils.htmlEscape(value == null ? "" : value);
    }
}