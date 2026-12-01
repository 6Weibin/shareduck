package com.fileshare.server.file;

import java.util.ArrayList;
import java.util.List;

/**
 * 批量下载请求体。
 *
 * @author by AI.Coding
 */
public class BatchDownloadRequest {

    private List<Long> fileIds = new ArrayList<Long>();

    /**
     * 返回文件 ID 列表。
     *
     * @return 文件 ID 列表
     */
    public List<Long> getFileIds() {
        return fileIds;
    }

    /**
     * 设置文件 ID 列表。
     *
     * @param fileIds 文件 ID 列表
     */
    public void setFileIds(List<Long> fileIds) {
        this.fileIds = fileIds;
    }
}
