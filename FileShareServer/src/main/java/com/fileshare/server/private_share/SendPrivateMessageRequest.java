package com.fileshare.server.private_share;

/**
 * 发送点对点文本消息请求。
 *
 * @author by AI.Coding
 */
public class SendPrivateMessageRequest {

    private String content;

    /**
     * 返回消息正文。
     *
     * @return 消息正文
     */
    public String getContent() {
        return content;
    }

    /**
     * 设置消息正文。
     *
     * @param content 消息正文
     */
    public void setContent(String content) {
        this.content = content;
    }
}
