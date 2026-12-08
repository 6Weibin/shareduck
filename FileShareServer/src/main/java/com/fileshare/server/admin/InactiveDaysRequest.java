package com.fileshare.server.admin;

/**
 * 保存不活跃用户天数请求。
 *
 * @author by AI.Coding
 */
public class InactiveDaysRequest {

    private Integer days;

    public Integer getDays() {
        return days;
    }

    public void setDays(Integer days) {
        this.days = days;
    }
}
