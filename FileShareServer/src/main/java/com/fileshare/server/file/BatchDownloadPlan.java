package com.fileshare.server.file;

import java.util.List;

/**
 * 批量 zip 下载准备结果。
 *
 * @author by AI.Coding
 */
class BatchDownloadPlan {

    private final String fileName;
    private final List<BatchDownloadFile> files;

    /**
     * 创建批量下载计划。
     *
     * @param fileName zip 文件名
     * @param files 待打包文件列表
     */
    BatchDownloadPlan(String fileName, List<BatchDownloadFile> files) {
        this.fileName = fileName;
        this.files = files;
    }

    /**
     * 返回 zip 文件名。
     *
     * @return zip 文件名
     */
    String getFileName() {
        return fileName;
    }

    /**
     * 返回待打包文件列表。
     *
     * @return 待打包文件列表
     */
    List<BatchDownloadFile> getFiles() {
        return files;
    }
}
