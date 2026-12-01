package com.fileshare.server;

import java.util.Collections;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 文件共享服务基础健康检查接口。
 *
 * @author by AI.Coding
 */
@RestController
public class HealthController {

    /**
     * 返回应用级健康状态，供前端联调和部署探活使用。
     *
     * @return 健康状态响应
     */
    @GetMapping("/api/health")
    public Map<String, String> health() {
        // 初始化阶段仅返回稳定状态，后续可扩展数据库、存储和文件目录检查。
        return Collections.singletonMap("status", "UP");
    }
}
