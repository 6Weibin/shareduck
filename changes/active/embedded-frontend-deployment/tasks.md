# 前后端一体化部署编码任务

## 任务清单

- [x] T1：配置后端 Maven 一体化构建
  - 目标：在 `FileShareServer/pom.xml` 新增 `with-frontend` profile，使 `mvn package -Pwith-frontend` 能构建前端并复制 `dist` 到后端静态资源输出目录。
  - 涉及文件：`FileShareServer/pom.xml`
  - 预期结果：普通 `mvn package` 不执行 npm；`mvn package -Pwith-frontend` 执行前端构建；jar 包含 `BOOT-INF/classes/static/index.html` 和 assets。

- [x] T2：实现 SPA fallback 过滤器
  - 目标：新增 Servlet 过滤器，将非 API、非 Actuator、非静态资源路径 forward 到 `index.html`。
  - 涉及文件：`FileShareServer/src/main/java/com/fileshare/server/web/SpaForwardFilter.java`
  - 预期结果：`/files`、`/users/online` forward 到 `/index.html`；`/api/health` 和 `/actuator/**` 不受影响。

- [x] T3：补充自动化测试
  - 目标：补充 MockMvc 测试，覆盖健康检查、SPA fallback 和静态资源边界。
  - 涉及文件：`FileShareServer/src/test/java/com/fileshare/server/web/SpaForwardFilterTests.java`
  - 预期结果：`mvn test` 通过；测试能防止 fallback 误接管 API。

- [x] T4：更新部署说明并完成验收
  - 目标：更新 README，说明一体化构建、启动和验收命令，并执行构建验证。
  - 涉及文件：`FileShareServer/README.md`
  - 预期结果：README 包含 `mvn package -Pwith-frontend`；完成 `mvn package`、`mvn package -Pwith-frontend` 验证。
