package com.fileshare.server;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 文件共享服务应用启动测试。
 *
 * @author by AI.Coding
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:application-tests;MODE=MySQL;DATABASE_TO_UPPER=false;DB_CLOSE_DELAY=-1"
})
class FileShareServerApplicationTests {

    /**
     * 验证 Spring 应用上下文可以正常加载。
     */
    @Test
    void contextLoads() {
        // 空测试体用于触发 Spring Boot 上下文加载，加载失败时测试会失败。
    }
}
