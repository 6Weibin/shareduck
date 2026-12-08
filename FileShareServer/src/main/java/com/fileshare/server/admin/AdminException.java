package com.fileshare.server.admin;

import org.springframework.http.HttpStatus;

/**
 * 管理端业务异常，携带稳定错误码供前端区分处理。
 *
 * @author by AI.Coding
 */
public class AdminException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    /**
     * 创建管理端异常。
     *
     * @param status HTTP 状态
     * @param code 稳定错误码
     * @param message 错误说明
     */
    public AdminException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }
}
