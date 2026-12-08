package com.fileshare.server.admin;

/**
 * 添加黑名单请求。
 *
 * @author by AI.Coding
 */
public class BlacklistRequest {

    private String ipAddress;
    private String reason;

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
}
