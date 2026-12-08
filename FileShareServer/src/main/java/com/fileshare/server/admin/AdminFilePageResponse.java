package com.fileshare.server.admin;

import java.util.List;

/**
 * 管理端文件分页响应。
 *
 * @author by AI.Coding
 */
public class AdminFilePageResponse {

    private List<AdminFileResponse> items;
    private long total;
    private int page;
    private int size;

    public AdminFilePageResponse() {
    }

    public AdminFilePageResponse(List<AdminFileResponse> items, long total, int page, int size) {
        this.items = items;
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public List<AdminFileResponse> getItems() {
        return items;
    }

    public void setItems(List<AdminFileResponse> items) {
        this.items = items;
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        this.size = size;
    }
}
