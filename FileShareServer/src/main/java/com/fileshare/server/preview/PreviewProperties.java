package com.fileshare.server.preview;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 文档在线预览配置。
 *
 * @author by AI.Coding
 */
@Component
@ConfigurationProperties(prefix = "fileshare.preview")
public class PreviewProperties {

    /**
     * Office 文档参与在线预览的最大字节数。
     */
    private long officeMaxBytes = 20L * 1024 * 1024;

    /**
     * Office 表格与段落的最大展示行数。
     */
    private int officeMaxRows = 1000;

    /**
     * Office 表格的最大展示列数。
     */
    private int officeMaxColumns = 50;

    /**
     * PPT 的最大展示页数。
     */
    private int officeMaxSlides = 100;

    /**
     * 文本类文档参与预览的最大字节数。
     */
    private long textMaxBytes = 5L * 1024 * 1024;

    /**
     * 返回 Office 文件大小上限。
     *
     * @return 字节数
     */
    public long getOfficeMaxBytes() {
        return officeMaxBytes;
    }

    /**
     * 设置 Office 文件大小上限。
     *
     * @param officeMaxBytes 字节数
     */
    public void setOfficeMaxBytes(long officeMaxBytes) {
        this.officeMaxBytes = officeMaxBytes;
    }

    /**
     * 返回 Office 表格与段落最大展示行数。
     *
     * @return 行数
     */
    public int getOfficeMaxRows() {
        return officeMaxRows;
    }

    /**
     * 设置 Office 表格与段落最大展示行数。
     *
     * @param officeMaxRows 行数
     */
    public void setOfficeMaxRows(int officeMaxRows) {
        this.officeMaxRows = officeMaxRows;
    }

    /**
     * 返回 Office 表格最大展示列数。
     *
     * @return 列数
     */
    public int getOfficeMaxColumns() {
        return officeMaxColumns;
    }

    /**
     * 设置 Office 表格最大展示列数。
     *
     * @param officeMaxColumns 列数
     */
    public void setOfficeMaxColumns(int officeMaxColumns) {
        this.officeMaxColumns = officeMaxColumns;
    }

    /**
     * 返回 PPT 最大展示页数。
     *
     * @return 页数
     */
    public int getOfficeMaxSlides() {
        return officeMaxSlides;
    }

    /**
     * 设置 PPT 最大展示页数。
     *
     * @param officeMaxSlides 页数
     */
    public void setOfficeMaxSlides(int officeMaxSlides) {
        this.officeMaxSlides = officeMaxSlides;
    }

    /**
     * 返回文本类文档参与预览的最大字节数。
     *
     * @return 字节数
     */
    public long getTextMaxBytes() {
        return textMaxBytes;
    }

    /**
     * 设置文本类文档参与预览的最大字节数。
     *
     * @param textMaxBytes 字节数
     */
    public void setTextMaxBytes(long textMaxBytes) {
        this.textMaxBytes = textMaxBytes;
    }
}