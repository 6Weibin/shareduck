> 来源：用户需求
> 生成时间：2026-12-01（2026-12-02 按 WebSocket 架构修订）
> 阶段：proposal

# 指定共享实时消息（WebSocket）提案

## Why

指定共享需要具备真正的 IM 能力。轮询方案只是“用数据库读写模拟收发”，消息延迟与请求放大都不符合 IM 系统的预期。目标改为：**WebSocket 长连接负责实时收发与已读回执，数据库只负责历史消息持久化与离线补拉**。

## What（范围）

### 做什么

- 页面加载后建立到 `/ws/private-chat` 的 WebSocket 长连接，按客户端 IP 绑定用户身份。
- 文本消息通过长连接发送：服务端先落库作为历史，再实时推送 `message` 事件给收发双方，并向发送方返回 `sent` 回执。
- 文件仍走 HTTP 上传（大文件不适合走 WS），上传完成后服务端通过 WebSocket 把文件消息实时推送给接收方。
- 打开会话/断线重连时通过 REST 拉取历史消息，补齐数据库中的记录。
- 已读通过长连接上报，服务端更新两张表的 `receiver_read_at`，并向对方推送 `read` 回执。
- 长连接不可用时自动回退 HTTP 发送，保证消息不丢。
- 断线自动重连（1s 起指数退避，上限 5s），25 秒应用层 ping 保活。

### 不做什么

- 不做多实例跨节点广播（当前单实例部署，会话注册表在本地内存）。
- 不做消息撤回、搜索、表情、图片剪贴板消息、群聊。
- 不改变公开文件共享与用户在线判定逻辑。

## 初步技术方向

Spring WebSocket（`spring-boot-starter-websocket`）+ `TextWebSocketHandler`；握手阶段复用 `ClientIpResolver`/`UserService` 完成 IP 用户识别；`ConcurrentHashMap` 保存 `userId -> sessions`；消息持久化复用 `fs_private_message`；历史拉取继续使用 `GET /conversations/{peerId}/messages`。

## 成功标准

- 双方在线时消息实时到达，无需等待轮询周期。
- 消息先落库再推送，重启或离线后可通过历史接口补回。
- 未读角标、已读回执、多标签页同步正常。
- 断线后自动重连并补齐断线期间历史。
