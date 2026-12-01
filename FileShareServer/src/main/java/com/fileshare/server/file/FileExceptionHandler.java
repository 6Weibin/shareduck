package com.fileshare.server.file;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * 文件接口异常处理器。
 *
 * @author by AI.Coding
 */
@ControllerAdvice
public class FileExceptionHandler {

    /**
     * 将 multipart 大小超限转换为 413。
     *
     * @param ex 上传大小超限异常
     */
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    @org.springframework.web.bind.annotation.ExceptionHandler(MaxUploadSizeExceededException.class)
    public void handleMaxUploadSizeExceeded(MaxUploadSizeExceededException ex) {
        // Spring 在进入控制器前抛出的上传大小异常统一按需求返回 413。
    }
}
