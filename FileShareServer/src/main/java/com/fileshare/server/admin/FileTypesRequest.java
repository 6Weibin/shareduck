package com.fileshare.server.admin;

import java.util.List;

/**
 * 保存上传类型白名单请求。
 *
 * @author by AI.Coding
 */
public class FileTypesRequest {

    private List<String> extensions;

    public List<String> getExtensions() {
        return extensions;
    }

    public void setExtensions(List<String> extensions) {
        this.extensions = extensions;
    }
}
