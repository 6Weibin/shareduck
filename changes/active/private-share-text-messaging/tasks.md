# 指定共享实时消息编码任务

## 任务清单

- [x] T1：数据模型与历史消息
  - 目标：`fs_private_message` 表、索引与文本消息数据访问层。
  - 涉及文件：`schema.sql`、`PrivateTextMessageRecord.java`、`SendPrivateMessageRequest.java`、`PrivateMessageRepository.java`。
  - 预期结果：文本消息可持久化、查询、未读统计与过期清理。

- [x] T2：WebSocket 基础设施
  - 目标：注册 `/ws/private-chat`，握手按 IP 识别用户，维护 `userId -> sessions` 注册表。
  - 涉及文件：`PrivateChatWebSocketConfig.java`、`PrivateChatHandshakeInterceptor.java`、`PrivateChatSessionRegistry.java`、`pom.xml`。
  - 预期结果：浏览器可建立长连接，同一用户多标签页可同时在线。

- [x] T3：实时协议与推送
  - 目标：实现 `send/read/ping` 上行与 `connected/message/sent/read/error/pong` 下行；先落库后推送。
  - 涉及文件：`PrivateChatWebSocketHandler.java`、`PrivateChatNotifier.java`。
  - 预期结果：双方在线时消息实时到达，发送方拿到 `sent` 回执，已读状态同步。

- [x] T4：服务与控制器重构
  - 目标：持久化方法与推送解耦；HTTP 发送/上传同样触发 WS 推送。
  - 涉及文件：`PrivateShareService.java`、`PrivateShareController.java`。
  - 预期结果：WS、HTTP 两条发送路径行为一致，文件上传实时通知接收方。

- [x] T5：SPA 过滤器与测试
  - 目标：`/ws/**` 不被前端路由回退接管；覆盖 WS 推送、落库、已读、握手、文件推送。
  - 涉及文件：`SpaForwardFilter.java`、`SpaForwardFilterTests.java`、`PrivateChatWebSocketTests.java`。
  - 预期结果：`mvn test` 全绿。

- [x] T6：前端长连接
  - 目标：建立 WS、指数退避重连、ping 保活、发送回执、已读回执、多标签页去重、HTTP 回退。
  - 涉及文件：`FileSharePortal/src/app/App.tsx`、`vite.config.ts`。
  - 预期结果：`npm run build` 通过，聊天消息不再依赖轮询。

- [x] T7：文档与部署验证
  - 目标：README、部署说明、变更设计更新为 WS 架构；一体化构建启动验证握手。
  - 涉及文件：`README.md`、`deploy/file-share-server/README.md`、`changes/active/private-share-text-messaging/*`。
  - 预期结果：文档与实际架构一致，`/ws/private-chat` 返回 101。
