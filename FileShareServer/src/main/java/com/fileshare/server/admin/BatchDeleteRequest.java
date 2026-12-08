package com.fileshare.server.admin;

import java.util.List;

/**
 * 批量删除文件请求。
 *
 * @author by AI.Coding
 */
public class BatchDeleteRequest {

    private List<Long> ids;

    public List<Long> getIds() {
        return ids;
    }

    public void setIds(List<Long> ids) {
        this.ids = ids;
    }
}
