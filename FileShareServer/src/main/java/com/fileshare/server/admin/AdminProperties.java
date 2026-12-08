package com.fileshare.server.admin;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 超级管理员认证与安全配置。
 *
 * @author by AI.Coding
 */
@Component
@ConfigurationProperties(prefix = "fileshare.admin")
public class AdminProperties {

    /**
     * 首次初始化密码；数据库已有密码时不再使用。
     */
    private String initialPassword = "";

    /**
     * 管理会话空闲超时，单位分钟。
     */
    private long sessionIdleMinutes = 120L;

    /**
     * 管理会话绝对超时，单位小时。
     */
    private long sessionAbsoluteHours = 12L;

    /**
     * 触发锁定的失败次数。
     */
    private int lockoutThreshold = 5;

    /**
     * 失败次数统计窗口，单位分钟。
     */
    private int lockoutWindowMinutes = 10;

    /**
     * 锁定持续时间，单位分钟。
     */
    private int lockoutMinutes = 15;

    public String getInitialPassword() {
        return initialPassword;
    }

    public void setInitialPassword(String initialPassword) {
        this.initialPassword = initialPassword;
    }

    public long getSessionIdleMinutes() {
        return sessionIdleMinutes;
    }

    public void setSessionIdleMinutes(long sessionIdleMinutes) {
        this.sessionIdleMinutes = sessionIdleMinutes;
    }

    public long getSessionAbsoluteHours() {
        return sessionAbsoluteHours;
    }

    public void setSessionAbsoluteHours(long sessionAbsoluteHours) {
        this.sessionAbsoluteHours = sessionAbsoluteHours;
    }

    public int getLockoutThreshold() {
        return lockoutThreshold;
    }

    public void setLockoutThreshold(int lockoutThreshold) {
        this.lockoutThreshold = lockoutThreshold;
    }

    public int getLockoutWindowMinutes() {
        return lockoutWindowMinutes;
    }

    public void setLockoutWindowMinutes(int lockoutWindowMinutes) {
        this.lockoutWindowMinutes = lockoutWindowMinutes;
    }

    public int getLockoutMinutes() {
        return lockoutMinutes;
    }

    public void setLockoutMinutes(int lockoutMinutes) {
        this.lockoutMinutes = lockoutMinutes;
    }
}
