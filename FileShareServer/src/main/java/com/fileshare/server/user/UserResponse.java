package com.fileshare.server.user;

import java.time.LocalDateTime;

/**
 * 前端用户响应对象。
 *
 * @author by AI.Coding
 */
public class UserResponse {

    private Long id;
    private String ipAddress;
    private String remarkName;
    private String displayName;
    private boolean current;
    private LocalDateTime firstSeenAt;
    private LocalDateTime lastSeenAt;
    private LocalDateTime lastHeartbeatAt;
    private String status;

    /**
     * 根据数据库记录创建前端响应。
     *
     * @param record 用户记录
     * @param current 是否当前用户
     * @param status 在线状态
     * @return 用户响应对象
     */
    public static UserResponse from(UserRecord record, boolean current, String status) {
        UserResponse response = new UserResponse();
        response.setId(record.getId());
        response.setIpAddress(record.getIpAddress());
        response.setRemarkName(record.getRemarkName());
        response.setDisplayName(resolveDisplayName(record));
        response.setCurrent(current);
        response.setFirstSeenAt(record.getFirstSeenAt());
        response.setLastSeenAt(record.getLastSeenAt());
        response.setLastHeartbeatAt(record.getLastHeartbeatAt());
        response.setStatus(status);
        return response;
    }

    /**
     * 解析用户展示名。
     *
     * @param record 用户记录
     * @return 展示名
     */
    private static String resolveDisplayName(UserRecord record) {
        // 备注名优先；未设置备注名时使用 IP，满足无登录场景下的默认识别需求。
        return record.getRemarkName() == null || record.getRemarkName().trim().length() == 0
                ? record.getIpAddress()
                : record.getRemarkName();
    }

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
     * 返回展示名。
     *
     * @return 展示名
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * 设置展示名。
     *
     * @param displayName 展示名
     */
    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    /**
     * 返回是否当前用户。
     *
     * @return true 表示当前用户
     */
    public boolean isCurrent() {
        return current;
    }

    /**
     * 设置是否当前用户。
     *
     * @param current 是否当前用户
     */
    public void setCurrent(boolean current) {
        this.current = current;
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
     * 返回在线状态。
     *
     * @return 在线状态
     */
    public String getStatus() {
        return status;
    }

    /**
     * 设置在线状态。
     *
     * @param status 在线状态
     */
    public void setStatus(String status) {
        this.status = status;
    }
}
