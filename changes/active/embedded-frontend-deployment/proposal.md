# 前后端一体化部署提案

## 为什么做

当前 `FileSharePortal` 和 `FileShareServer` 需要分别部署运行，增加部署复杂度和跨域联调成本。希望后续构建后只发布一个 Spring Boot 后端包，启动后即可访问前端页面和后端 API。

## 做什么

- 在后端构建流程中触发或接收前端构建产物。
- 将 `FileSharePortal/dist` 打包进 `FileShareServer` 的 Spring Boot jar 静态资源目录。
- 后端启动后通过同一端口访问前端页面，例如 `/`。
- 后端 API 保持 `/api/**` 路径，前端改为同源相对路径访问。
- 支持 SPA 刷新 fallback 到 `index.html`。

## 不做什么

- 不再要求前端独立部署到 Nginx 或单独服务。
- 不在后端源码中提交前端 `dist` 生成物。
- 不改变当前 JDK 1.8 和 Spring Boot 2.7.x 基线。

## 待确认

推荐构建命令为 `mvn package -Pwith-frontend`：由 Maven 调用前端 `npm install && npm run build`，再把产物复制进后端 jar。
