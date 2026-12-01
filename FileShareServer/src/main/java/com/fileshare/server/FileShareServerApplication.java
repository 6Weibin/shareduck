package com.fileshare.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 文件共享服务启动类。
 *
 * @author by AI.Coding
 */
@SpringBootApplication
@EnableScheduling
public class FileShareServerApplication {

    /**
     * 应用主入口，负责启动 Spring Boot 内嵌 Web 容器。
     *
     * @param args 命令行启动参数
     */
    public static void main(String[] args) {
        // 通过 SpringApplication 统一加载自动配置、环境变量和 Web 容器。
        SpringApplication.run(FileShareServerApplication.class, args);
    }
}
