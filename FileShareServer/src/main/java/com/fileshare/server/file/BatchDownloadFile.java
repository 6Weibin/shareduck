package com.fileshare.server.file;

import java.nio.file.Path;

/**
 * 批量下载中的单个文件条目。
 *
 * @author by AI.Coding
 */
class BatchDownloadFile {

    private final SharedFileRecord record;
    private final Path path;
    private final String entryName;

    /**
     * 创建批量下载文件条目。
     *
     * @param record 文件记录
     * @param path 文件实体路径
     * @param entryName zip 内条目名
     */
    BatchDownloadFile(SharedFileRecord record, Path path, String entryName) {
        this.record = record;
        this.path = path;
        this.entryName = entryName;
    }

    /**
     * 返回文件记录。
     *
     * @return 文件记录
     */
    SharedFileRecord getRecord() {
        return record;
    }

    /**
     * 返回文件实体路径。
     *
     * @return 文件实体路径
     */
    Path getPath() {
        return path;
    }

    /**
     * 返回 zip 内条目名。
     *
     * @return zip 内条目名
     */
    String getEntryName() {
        return entryName;
    }
}
