> 来源: spec.md
> 生成时间: 2026-12-01（2026-12-02 按 WebSocket 架构修订）
> 阶段: design

# 指定共享实时消息技术设计

## Why

### 背景与现状

- 首版 IM 用“写库 + 5 秒轮询读库”实现，消息延迟与请求放大不符合 IM 系统预期。
- 指定共享已有文本/文件消息表与会话摘要，但缺少长连接与服务端推送能力。
- Spring Boot 2.7 可直接引入 `spring-boot-starter-websocket`；项目无登录体系，身份仍按客户端 IP。

### 设计目标

| 类型 | 内容 |
| --- | --- |
| ✅ 目标 | WebSocket 实时收发；数据库仅存历史与已读状态；断线重连补历史；多标签页同步；HTTP 回退 |
| ❌ 非目标 | 多实例广播、消息撤回/搜索、群聊、离线推送（APNs/FCM） |

## What

### 技术方案

#### 架构决策

| 模块 | 职责 | 关键点 |
| --- | --- | --- |
| `PrivateChatWebSocketConfig` | 注册 `/ws/private-chat` | `@EnableWebSocket`，同源/局域网 Origin 放行 |
| `PrivateChatHandshakeInterceptor` | 握手识别身份 | 复用 `ClientIpResolver` + `UserService.getOrCreateCurrentUserRecord`，用户放入会话属性 |
| `PrivateChatSessionRegistry` | `userId -> sessions` 注册表 | `ConcurrentHashMap`；`ConcurrentWebSocketSessionDecorator` 串行写；多标签页支持 |
| `PrivateChatWebSocketHandler` | 处理 `send/read/ping` | 先落库后推送；`sent` 回执带回 `clientMessageId` |
| `PrivateChatNotifier` | 消息事件推送 | 文本/文件消息按收发双方分别构建 `mine` 视图 |
| `PrivateShareService` | 历史持久化与查询 | `sendTextRecord/uploadRecord/markRead` 与 HTTP 共用 |

#### 数据模型

复用 `fs_private_message`（首版已建），不新增表：

| 表 | 用途 |
| --- | --- |
| `fs_private_message` | 文本消息历史与已读状态 |
| `fs_private_share` | 文件消息历史与已读状态 |
| `fs_user` | 握手时按 IP 建档 |

数据库不参与实时投递，只在发送时写入历史、打开会话/重连时读取历史、已读时更新状态。

#### WebSocket 协议

上行：

| type | 字段 |
| --- | --- |
| `send` | `peerUserId`, `content`, `clientMessageId?` |
| `read` | `peerUserId` |
| `ping` | 无 |

下行：

| type | 字段 |
| --- | --- |
| `connected` | `userId`, `serverTime` |
| `message` | `message`（`kind=text/file`，按接收者视角计算 `mine`） |
| `sent` | `clientMessageId?`, `message`（发送者视角） |
| `read` | `readerUserId`, `peerUserId`, `unreadCount` |
| `error` | `clientMessageId?`, `error` |
| `pong` | 无 |

#### 发送流程

```text
浏览器 --send--> Handler
                  ├─ 校验内容 / peer
                  ├─ INSERT fs_private_message（历史）
                  ├─ Notifier -> 接收方所有连接：message（mine=false）
                  ├─ Notifier -> 发送方其他连接：message（mine=true，排除发起会话）
                  └─ 发起会话：sent（clientMessageId + message）
```

#### 已读流程

```text
打开会话/收到消息 --read--> Handler
                            ├─ UPDATE 两张表 receiver_read_at
                            ├─ 当前会话：read 回执
                            ├─ 同用户其他标签页：read（unreadCount=0）
                            └─ 对方连接：read 回执（标记其发出消息已读）
```

#### 文件消息

文件仍走 `POST /conversations/{peerId}/files`（大文件与进度复用 XHR），上传成功后在 Controller 调用 `PrivateChatNotifier.notifyFile`，接收方通过 WS 实时收到；历史仍从 `/messages` 读取。

#### 断线与回退

- 前端连接断开后 1s 起指数退避重连，上限 5s；25s 发送应用层 `ping`。
- 重连成功后重新拉取当前会话历史并刷新会话摘要。
- 发送时若长连接未就绪或超时（10s），自动回退 HTTP `POST /messages`；服务端同样落库并推送，保证不丢消息。
- 历史加载与实时推送可能并发：前端按消息 `key` 合并去重，避免历史覆盖刚收到的实时消息。

### 关键决策与理由

| 决策 | 可选方案 | 选择 | 理由 |
| --- | --- | --- | --- |
| 实时通道 | 轮询 / SSE / WebSocket | WebSocket | 双向、可上行发送与已读，符合 IM 预期 |
| 身份识别 | 握手 Header / IP | IP（与 HTTP 一致） | 项目无登录，保持单一身份来源 |
| 会话存储 | 内存 / Redis | 内存 | 当前单实例部署；多实例再引入 Redis Pub/Sub |
| 文件传输 | WS 二进制 / HTTP | HTTP + WS 通知 | 2GB 文件与进度条不适合走 WS |
| 持久化时机 | 推送后落库 / 先落库后推送 | 先落库后推送 | 推送成功即代表历史可查，重连不丢 |
| 失败兜底 | 仅 WS / HTTP 回退 | HTTP 回退 | 长连接异常时仍能发消息 |

### 变更文件清单

| 路径 | 操作 | 说明 |
| --- | --- | --- |
| `FileShareServer/pom.xml` | 修改 | 增加 `spring-boot-starter-websocket` |
| `chat/PrivateChatWebSocketConfig.java` | 新增 | 端点注册 |
| `chat/PrivateChatHandshakeInterceptor.java` | 新增 | 握手 IP 身份 |
| `chat/PrivateChatSessionRegistry.java` | 新增 | 会话注册与并发安全发送 |
| `chat/PrivateChatWebSocketHandler.java` | 新增 | send/read/ping 协议处理 |
| `chat/PrivateChatNotifier.java` | 新增 | 文本/文件实时推送 |
| `private_share/PrivateShareService.java` | 修改 | 持久化方法拆出，HTTP/WS 共用 |
| `private_share/PrivateShareController.java` | 修改 | 上传/回退发送后触发 WS 推送 |
| `web/SpaForwardFilter.java` | 修改 | `/ws/**` 不做 SPA 回退 |
| `FileSharePortal/src/app/App.tsx` | 修改 | WS 生命周期、重连、收发、已读、回退 |
| `FileSharePortal/vite.config.ts` | 修改 | 开发代理 `/api` 与 `/ws` |
| `README.md`、部署说明、changes | 修改 | 架构与运维说明 |

## How

### 任务拆分

| 任务名称 | 详细描述 | 关联设计章节 | 计划工作量(人天) |
| --- | --- | --- | --- |
| WebSocket 基础设施 | 依赖、配置、握手、注册表 | 架构决策 | 0.8 |
| 协议与推送 | send/read/ping、Notifier | 协议/发送/已读 | 1.0 |
| 服务与控制器重构 | 持久化与推送解耦、文件实时通知 | 文件消息 | 0.5 |
| 前端长连接 | 连接、重连、回执、去重、回退 | 断线与回退 | 1.0 |
| 测试 | WS 推送、落库、已读、握手、过滤器 | 全部 | 0.5 |
| 文档与构建验证 | README、部署说明、changes、一体化启动 | 全部 | 0.4 |
| **合计** | | | **4.2** |

### 任务依赖

```text
pom/配置 → 握手/注册表 → Handler/Notifier → 服务与控制器 → 测试
前端 WS 客户端依赖协议 → 构建 → 一体化启动验证
```

## Verify

```text
1. mvn test 全绿（含 WS 推送/已读/握手/文件推送）
2. npm run build 通过
3. /ws/private-chat 握手返回 101
4. 双端在线消息实时到达、已读回执正常
5. 断开一端后消息仍落库，重连补历史
```

## Impact

- 新增 WebSocket 依赖与 5 个 chat 包类。
- 前端消息接收从轮询切换为推送；轮询仅保留用户列表/文件列表/会话摘要。
- 单实例内存会话表；多实例部署需引入跨节点广播。
