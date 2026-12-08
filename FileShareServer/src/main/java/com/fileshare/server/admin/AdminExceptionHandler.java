package com.fileshare.server.admin;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 管理端统一错误响应。
 *
 * @author by AI.Coding
 */
@RestControllerAdvice(basePackages = "com.fileshare.server.admin")
public class AdminExceptionHandler {

    /**
     * 将管理端业务异常转换为稳定 JSON 错误响应。
     *
     * @param exception 管理端异常
     * @return 错误响应
     */
    @ExceptionHandler(AdminException.class)
    public ResponseEntity<Map<String, Object>> handleAdminException(AdminException exception) {
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("code", exception.getCode());
        body.put("message", exception.getMessage());
        return ResponseEntity.status(exception.getStatus())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(body);
    }
}
