package com.fileshare.server.user;

/**
 * 修改当前用户备注名请求。
 *
 * @author by AI.Coding
 */
public class UpdateRemarkRequest {

    private String remarkName;

    /**
     * 返回备注名。
     *
     * @return 备注名
     */
    public String getRemarkName() {
        return remarkName;
    }

    /**
     * 设置备注名。
     *
     * @param remarkName 备注名
     */
    public void setRemarkName(String remarkName) {
        this.remarkName = remarkName;
    }
}
