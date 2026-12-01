# FileShareServer

文件共享系统后端服务，基于 Spring Boot 2.7.x 初始化，编译目标为 JDK 1.8。

## 技术栈

- Java 8
- Spring Boot 2.7.18
- Maven
- Spring Web
- Spring Validation
- Spring Boot Actuator

## 本地运行

```bash
mvn spring-boot:run
```

默认端口：`8080`

健康检查：

```bash
curl http://127.0.0.1:8080/api/health
```

预期响应：

```json
{"status":"UP"}
```

## 构建测试

```bash
mvn test
mvn package
```

## 前后端一体化构建

后端支持把 `../FileSharePortal` 的前端构建产物打包进 Spring Boot jar。执行：

```bash
mvn package -Pwith-frontend
```

该命令会进入前端工程执行依赖安装和构建，然后把 `FileSharePortal/dist` 复制到后端 jar 的 `static` 资源目录中。

构建完成后启动：

```bash
java -jar target/file-share-server-0.0.1-SNAPSHOT.jar
```

访问入口：

```bash
curl http://127.0.0.1:8080/
curl http://127.0.0.1:8080/api/health
```

说明：

- 前端页面和后端 API 共用后端服务端口。
- 后端 API 继续使用 `/api/**` 路径。
- 前端路由刷新会回退到 `index.html`。
- 普通 `mvn package` 不会构建前端，适合只验证后端代码。

## 版本选择说明

本工程要求兼容 JDK 1.8，因此使用 Spring Boot 2.7.x。Spring Boot 3.x 起要求 Java 17，不适合作为 JDK 1.8 工程基线。
