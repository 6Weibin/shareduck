package com.fileshare.server.user;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * IP 用户识别相关配置。
 *
 * @author by AI.Coding
 */
@Component
@ConfigurationProperties(prefix = "fileshare.user")
public class UserProperties {

    /**
     * 是否信任反向代理传入的 IP Header。
     */
    private boolean trustProxyHeaders = false;

    /**
     * 心跳超时时间，单位秒。
     */
    private long onlineTimeoutSeconds = 300L;

    /**
     * 用户离线多少天后从用户列表移除。
     */
    private long offlineRemovalDays = 5L;

    /**
     * 返回是否信任代理 Header。
     *
     * @return true 表示信任代理 Header
     */
    public boolean isTrustProxyHeaders() {
        return trustProxyHeaders;
    }

    /**
     * 设置是否信任代理 Header。
     *
     * @param trustProxyHeaders 是否信任代理 Header
     */
    public void setTrustProxyHeaders(boolean trustProxyHeaders) {
        this.trustProxyHeaders = trustProxyHeaders;
    }

    /**
     * 返回在线心跳超时时间。
     *
     * @return 超时时间，单位秒
     */
    public long getOnlineTimeoutSeconds() {
        return onlineTimeoutSeconds;
    }

    /**
     * 设置在线心跳超时时间。
     *
     * @param onlineTimeoutSeconds 超时时间，单位秒
     */
    public void setOnlineTimeoutSeconds(long onlineTimeoutSeconds) {
        this.onlineTimeoutSeconds = onlineTimeoutSeconds;
    }

    /**
     * 返回离线用户列表移除天数。
     *
     * @return 移除天数
     */
    public long getOfflineRemovalDays() {
        return offlineRemovalDays;
    }

    /**
     * 设置离线用户列表移除天数。
     *
     * @param offlineRemovalDays 移除天数
     */
    public void setOfflineRemovalDays(long offlineRemovalDays) {
        this.offlineRemovalDays = offlineRemovalDays;
    }
}
