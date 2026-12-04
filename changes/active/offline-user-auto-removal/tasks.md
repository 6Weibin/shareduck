# 离线用户自动移除编码任务

## 任务清单

- [x] T1：用户列表活跃时间过滤
  - 目标：按 `last_seen_at` 阈值过滤用户，当前请求 IP 始终保留。
  - 涉及文件：`UserRepository.java`、`UserService.java`、`UserProperties.java`、`application.yml`、`schema.sql`。
  - 预期结果：离线超过 5 天的用户不出现在 `/api/users/online`，24 小时/4 天内用户仍展示。

- [x] T2：配置项与索引
  - 目标：新增 `offline-removal-days` 配置与 `last_seen_at` 索引。
  - 涉及文件：`UserProperties.java`、`application.yml`、`schema.sql`。
  - 预期结果：默认 5 天，可通过配置覆盖。

- [x] T3：后端测试
  - 目标：覆盖 5 天过滤、4 天保留、当前用户始终可见。
  - 涉及文件：`UserControllerTests.java`。
  - 预期结果：`mvn test` 全绿。

- [x] T4：文档更新
  - 目标：更新 README 与变更文档。
  - 涉及文件：`README.md`、`changes/active/offline-user-auto-removal/*`。
  - 预期结果：功能特性、配置说明与实际一致。
