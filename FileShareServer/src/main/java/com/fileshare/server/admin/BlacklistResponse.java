package com.fileshare.server.admin;

import java.time.LocalDateTime;

/**
 * 黑名单响应。
 *
 * @author by AI.Coding
 */
public class BlacklistResponse {

    private Long id;
    private String ipAddress;
    private String reason;
    private LocalDateTime createdAt;

    public static BlacklistResponse from(BlacklistRecord record) {
        BlacklistResponse response = new BlacklistResponse();
        response.setId(record.getId());
        response.setIpAddress(record.getIpAddress());
        response.setReason(record.getReason());
        response.setCreatedAt(record.getCreatedAt());
        return response;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
