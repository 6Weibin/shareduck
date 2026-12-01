package com.fileshare.server.private_share;

/**
 * 点对点共享已读响应。
 *
 * @author by AI.Coding
 */
public class PrivateShareReadResponse {

    private Long peerUserId;
    private Long unreadCount;

    /**
     * 创建已读响应。
     *
     * @param peerUserId 对方用户 ID
     * @param unreadCount 未读数量
     * @return 已读响应
     */
    public static PrivateShareReadResponse of(Long peerUserId, long unreadCount) {
        PrivateShareReadResponse response = new PrivateShareReadResponse();
        response.setPeerUserId(peerUserId);
        response.setUnreadCount(unreadCount);
        return response;
    }

    /**
     * 返回对方用户 ID。
     *
     * @return 对方用户 ID
     */
    public Long getPeerUserId() {
        return peerUserId;
    }

    /**
     * 设置对方用户 ID。
     *
     * @param peerUserId 对方用户 ID
     */
    public void setPeerUserId(Long peerUserId) {
        this.peerUserId = peerUserId;
    }

    /**
     * 返回未读数量。
     *
     * @return 未读数量
     */
    public Long getUnreadCount() {
        return unreadCount;
    }

    /**
     * 设置未读数量。
     *
     * @param unreadCount 未读数量
     */
    public void setUnreadCount(Long unreadCount) {
        this.unreadCount = unreadCount;
    }
}
