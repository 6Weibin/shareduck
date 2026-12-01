package com.fileshare.server.file;

import java.nio.file.Path;

/**
 * 单文件下载准备结果。
 *
 * @author by AI.Coding
 */
public class DownloadFile {

    private final SharedFileRecord record;
    private final Path path;

    /**
     * 创建单文件下载准备结果。
     *
     * @param record 文件记录
     * @param path 文件实体路径
     */
    public DownloadFile(SharedFileRecord record, Path path) {
        this.record = record;
        this.path = path;
    }

    /**
     * 返回文件记录。
     *
     * @return 文件记录
     */
    public SharedFileRecord getRecord() {
        return record;
    }

    /**
     * 返回文件实体路径。
     *
     * @return 文件实体路径
     */
    public Path getPath() {
        return path;
    }
}
