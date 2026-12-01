# 基于 IP 的无登录用户识别编码任务

## 任务清单

- [x] T1：后端引入 H2/JDBC 与用户表
  - 目标：新增 H2 文件库、用户表初始化和配置项。
  - 涉及文件：`FileShareServer/pom.xml`、`FileShareServer/src/main/resources/application.yml`、`FileShareServer/src/main/resources/schema.sql`、`FileShareServer/src/main/java/com/fileshare/server/user/*`
  - 预期结果：服务启动自动创建 `fs_user`，数据库文件路径可配置。

- [x] T2：实现后端用户接口
  - 目标：实现 IP 识别、用户获取/创建、心跳、在线列表和备注修改。
  - 涉及文件：`ClientIpResolver`、`UserRepository`、`UserService`、`UserController`、`UserResponse`、`UpdateRemarkRequest`
  - 预期结果：四个 `/api/users/**` 接口符合 spec。

- [x] T3：补充后端测试
  - 目标：覆盖 IP 解析、用户创建、心跳、在线过滤、备注修改和超长备注校验。
  - 涉及文件：`FileShareServer/src/test/java/com/fileshare/server/user/*`
  - 预期结果：`mvn test` 通过。

- [x] T4：前端接入用户接口与心跳
  - 目标：用后端用户接口替换 `MOCK_USERS` 在线用户数据源。
  - 涉及文件：`FileSharePortal/src/app/App.tsx`
  - 预期结果：页面初始化获取当前用户和在线用户，每 30 秒发送心跳并刷新在线列表。

- [x] T5：前端实现当前用户备注编辑
  - 目标：只允许当前用户编辑自己的备注名，保存后刷新用户列表。
  - 涉及文件：`FileSharePortal/src/app/App.tsx`
  - 预期结果：当前用户项可编辑，非当前用户不可编辑，超长或接口失败时有提示。

- [x] T6：一体化构建与运行验收
  - 目标：验证后端测试、前端构建、单 jar 运行和用户接口。
  - 涉及命令：`mvn test`、`npm run build`、`mvn package -Pwith-frontend`
  - 预期结果：单 jar 启动后前端页面、用户接口、心跳和备注修改可用。
