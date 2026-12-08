package com.fileshare.server.admin;

import java.time.LocalDateTime;

/**
 * 管理员登录响应。
 *
 * @author by AI.Coding
 */
public class AdminLoginResponse {

    private String token;
    private LocalDateTime expiresAt;
    private LocalDateTime idleExpiresAt;

    public AdminLoginResponse() {
    }

    public AdminLoginResponse(String token, LocalDateTime expiresAt, LocalDateTime idleExpiresAt) {
        this.token = token;
        this.expiresAt = expiresAt;
        this.idleExpiresAt = idleExpiresAt;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public LocalDateTime getIdleExpiresAt() {
        return idleExpiresAt;
    }

    public void setIdleExpiresAt(LocalDateTime idleExpiresAt) {
        this.idleExpiresAt = idleExpiresAt;
    }
}
