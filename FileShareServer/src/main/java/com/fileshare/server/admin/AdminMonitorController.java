package com.fileshare.server.admin;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端服务监控接口。
 *
 * @author by AI.Coding
 */
@RestController
@RequestMapping("/api/admin/monitor")
public class AdminMonitorController {

    private final AdminMonitorService monitorService;

    public AdminMonitorController(AdminMonitorService monitorService) {
        this.monitorService = monitorService;
    }

    @GetMapping
    public Map<String, Object> snapshot() {
        return monitorService.snapshot();
    }
}
