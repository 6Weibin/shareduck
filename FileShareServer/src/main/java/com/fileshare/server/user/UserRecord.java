package com.fileshare.server.user;

import java.time.LocalDateTime;

/**
 * IP 用户数据库记录。
 *
 * @author by AI.Coding
 */
public class UserRecord {

    private Long id;
    private String ipAddress;
    private String remarkName;
    private LocalDateTime firstSeenAt;
    private LocalDateTime lastSeenAt;
    private LocalDateTime lastHeartbeatAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * 返回用户 ID。
     *
     * @return 用户 ID
     */
    public Long getId() {
        return id;
    }

    /**
     * 设置用户 ID。
     *
     * @param id 用户 ID
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * 返回 IP 地址。
     *
     * @return IP 地址
     */
    public String getIpAddress() {
        return ipAddress;
    }

    /**
     * 设置 IP 地址。
     *
     * @param ipAddress IP 地址
     */
    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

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

    /**
     * 返回首次访问时间。
     *
     * @return 首次访问时间
     */
    public LocalDateTime getFirstSeenAt() {
        return firstSeenAt;
    }

    /**
     * 设置首次访问时间。
     *
     * @param firstSeenAt 首次访问时间
     */
    public void setFirstSeenAt(LocalDateTime firstSeenAt) {
        this.firstSeenAt = firstSeenAt;
    }

    /**
     * 返回最近访问时间。
     *
     * @return 最近访问时间
     */
    public LocalDateTime getLastSeenAt() {
        return lastSeenAt;
    }

    /**
     * 设置最近访问时间。
     *
     * @param lastSeenAt 最近访问时间
     */
    public void setLastSeenAt(LocalDateTime lastSeenAt) {
        this.lastSeenAt = lastSeenAt;
    }

    /**
     * 返回最近心跳时间。
     *
     * @return 最近心跳时间
     */
    public LocalDateTime getLastHeartbeatAt() {
        return lastHeartbeatAt;
    }

    /**
     * 设置最近心跳时间。
     *
     * @param lastHeartbeatAt 最近心跳时间
     */
    public void setLastHeartbeatAt(LocalDateTime lastHeartbeatAt) {
        this.lastHeartbeatAt = lastHeartbeatAt;
    }

    /**
     * 返回创建时间。
     *
     * @return 创建时间
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * 设置创建时间。
     *
     * @param createdAt 创建时间
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * 返回更新时间。
     *
     * @return 更新时间
     */
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /**
     * 设置更新时间。
     *
     * @param updatedAt 更新时间
     */
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
