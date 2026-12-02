> 来源：proposal.md
> 生成时间：2026-12-01（2026-12-02 按 WebSocket 架构修订）
> 阶段：spec

# 指定共享实时消息规格

## Why

指定共享会话需要具备网页 IM 的实时性：消息通过 WebSocket 推送，数据库只保存历史与已读状态。

## What

| 功能 | 验收标准 | 优先级 |
| --- | --- | --- |
| 长连接建立 | 页面加载后连接 `/ws/private-chat`，握手按 IP 绑定用户；收到 `connected` 事件 | P0 |
| 实时发送 | 输入文本并发送后，服务端先落库，再向接收方推送 `message`、向发送方返回 `sent` 回执 | P0 |
| 实时接收 | 接收方无需轮询即可在会话窗口看到新消息；未打开会话时更新未读角标与浮层提醒 | P0 |
| 文件实时通知 | 文件通过 HTTP 上传成功后，接收方通过 WebSocket 收到文件消息推送 | P0 |
| 历史同步 | 打开会话、重连成功后通过 REST 拉取历史消息（文件+文本） | P0 |
| 已读回执 | 打开会话或收到消息时通过 WS 上报已读；数据库置读并向对方推送 `read` | P0 |
| 断线重连 | 连接断开后 1s 起退避重连，最长 5s；重连后补齐当前会话历史 | P0 |
| 发送回退 | 长连接不可用时自动改用 HTTP 发送，消息仍落库并推送给在线接收方 | P1 |
| 多标签页同步 | 同一用户多个连接均能收到新消息与已读回执 | P1 |
| 内容校验 | 空白/超长/发给自己/对方不存在时返回 `error` 事件或 HTTP 400/404 | P0 |

**不做的事：** 多实例广播、消息撤回、搜索、表情、图片消息、群聊。

## How

### 1. 正常流程

1. 页面加载，浏览器建立 `ws(s)://host/ws/private-chat`，握手阶段按 IP 获取/创建用户。
2. 服务端注册会话并推送 `connected`。
3. 用户打开与 A 的会话，前端通过 REST 拉取历史消息并上报已读。
4. 用户输入文本发送：前端发送 `{"type":"send","peerUserId":A,"content":"...","clientMessageId":"..."}`。
5. 服务端校验后写入 `fs_private_message`，向 A 的所有连接推送 `message`，向发送会话返回 `sent`。
6. A 端收到 `message`；若会话已打开则追加气泡并上报 `read`；否则刷新会话摘要、显示未读与提醒。
7. 已读事件写入 `receiver_read_at`，向对方推送 `read` 回执。
8. 连接断开后前端退避重连；重连成功重新拉取当前会话历史。

### 2. WebSocket 协议

上行：

| type | 字段 | 说明 |
| --- | --- | --- |
| `send` | `peerUserId`, `content`, `clientMessageId?` | 发送文本，先落库再推送 |
| `read` | `peerUserId` | 标记与该用户的接收消息已读 |
| `ping` | 无 | 应用层保活 |

下行：

| type | 字段 | 说明 |
| --- | --- | --- |
| `connected` | `userId`, `serverTime` | 连接成功 |
| `message` | `message`（含 `kind/mine/...`） | 新消息推送（文本或文件） |
| `sent` | `clientMessageId?`, `message` | 发送成功回执 |
| `read` | `readerUserId`, `peerUserId`, `unreadCount` | 已读回执 |
| `error` | `clientMessageId?`, `error` | 业务或协议错误 |
| `pong` | 无 | 保活响应 |

### 3. 功能场景

#### 场景：双方在线实时发送

- **Given** 发送方与接收方都已建立 WebSocket
- **When** 发送方发送“你好”
- **Then** `fs_private_message` 新增一条记录
- **And** 接收方立即收到 `message`，发送方收到 `sent`
- **And** 接收方会话打开时回 `read`，发送方收到已读回执

#### 场景：接收方离线

- **Given** 接收方未建立连接
- **When** 发送方发送消息
- **Then** 消息写入数据库，WS 推送无接收者时静默跳过
- **And** 接收方下次打开页面/会话时通过历史接口补回

#### 场景：长连接断开

- **Given** 页面 WebSocket 异常关闭
- **When** 用户继续发送消息
- **Then** 前端自动重连（1s/2s/4s/5s 退避）
- **And** 重连前发送走 HTTP 回退，消息不丢
- **And** 重连后补齐当前会话历史

#### 场景：文件消息

- **Given** 发送方在会话中上传文件
- **When** HTTP 上传成功
- **Then** 接收方通过 WebSocket 收到 `kind=file` 的 `message`
- **And** 历史接口可按时间线查到该文件

### 4. 边界与约束

| 约束 | 说明 |
| --- | --- |
| 身份 | 握手请求的客户端 IP，规则与 HTTP 接口一致 |
| 消息内容 | trim 后 1~2000 字符 |
| 消息大小 | WebSocket 文本帧上限 64KB |
| 并发写 | 同一连接使用 `ConcurrentWebSocketSessionDecorator` 串行发送 |
| 部署 | 会话注册表在单实例内存；多实例需 Redis Pub/Sub |
| 保留期 | 历史消息跟随私享保留期（默认 15 天）清理 |

## Verify

- `cd FileShareServer && mvn test`：WS 推送、落库、已读、握手身份、文件推送、SPA 过滤器用例通过。
- `cd FileSharePortal && npm run build`：前端构建通过。
- 启动后验证 `/ws/private-chat` 返回 101 Switching Protocols。

## Impact

- 新增 `spring-boot-starter-websocket` 依赖与 `chat` 包（握手、注册表、处理器、推送器、配置）。
- 前端新增长连接生命周期、重连、发送回执与已读回执处理。
- REST `/messages` 保留为历史同步与回退发送；消息轮询移除。
