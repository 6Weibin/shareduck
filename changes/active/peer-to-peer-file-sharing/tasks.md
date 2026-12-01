# 点对点文件共享编码任务

## 任务清单

- [x] T1：后端新增私有共享表、模型和用户按 ID 查询
  - 目标：新增 `fs_private_share` 表、DTO/Record、`UserRepository.findById`。
  - 涉及文件：`schema.sql`、`private_share/*`、`UserRepository`
  - 预期结果：服务启动自动创建私有共享表，后端可按用户 ID 查询对方用户。

- [x] T2：后端区分公共文件和私有文件
  - 目标：公共列表、公共下载和公共批量下载排除私有共享文件；抽出私有上传可复用文件创建入口。
  - 涉及文件：`FileService`、`FileRepository`
  - 预期结果：私有文件不会从公共接口泄露。

- [x] T3：后端实现私有共享接口
  - 目标：实现会话摘要、会话消息、指定上传、私有下载、已读清零接口。
  - 涉及文件：`PrivateShareController`、`PrivateShareService`、`PrivateShareRepository`
  - 预期结果：点对点文件只对发送方和接收方可见。

- [x] T4：后端测试
  - 目标：覆盖发送/接收、第三方隔离、公共列表隔离、无权限下载、未读清零和失败路径。
  - 涉及文件：`FileShareServer/src/test/java/com/fileshare/server/private_share/*`
  - 预期结果：`mvn test` 通过并覆盖核心行为。

- [x] T5：前端接入用户菜单和会话摘要
  - 目标：在线用户项支持“指定共享”菜单，显示未读角标和 Toast 提醒。
  - 涉及文件：`FileSharePortal/src/app/App.tsx`
  - 预期结果：收到新私有文件时页面内提醒并显示角标。

- [x] T6：前端实现聊天式共享窗口
  - 目标：桌面右下角聊天窗、移动端全屏聊天窗，展示双方文件消息。
  - 涉及文件：`FileSharePortal/src/app/App.tsx`
  - 预期结果：消息按聊天方式展示，打开会话后清零未读。

- [x] T7：前端实现指定上传和私有下载
  - 目标：会话内上传文件给指定用户，支持进度、失败提示、下载和预览。
  - 涉及文件：`FileSharePortal/src/app/App.tsx`
  - 预期结果：指定上传不进入公共文件列表。

- [x] T8：构建、测试和一体化运行验收
  - 目标：验证前端构建、后端测试、单 jar 打包和运行链路。
  - 涉及命令：`npm run build`、`mvn test`、`mvn package -Pwith-frontend`
  - 预期结果：单 jar 可访问，点对点共享核心链路可用。
