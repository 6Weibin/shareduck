> 来源: spec.md
> 生成时间: 2026-05-22
> 阶段: design

# 点对点文件共享技术设计

## Why

### 背景与现状

当前后端是 Spring Boot 2.7 + Java 8，使用 H2 文件数据库和 Spring JDBC。用户身份由 `user` 模块按请求 IP 识别，在线状态由心跳维护。文件实体由 `FileStorageService` 保存到本地目录，文件元数据写入 `fs_file`，公共文件接口由 `FileController`、`FileService`、`FileRepository` 提供。

前端是 React 单页应用，主要逻辑集中在 `FileSharePortal/src/app/App.tsx`。公共文件列表、在线用户列表已接入后端接口，并以 5 秒轮询刷新。在线用户项当前支持当前用户备注编辑，尚无非当前用户菜单、私有会话和未读提醒。

### 设计目标 / 非目标

| 类型 | 说明 |
| --- | --- |
| ✅ 目标 | 新增两人点对点指定共享能力，文件只对发送方和接收方可见 |
| ✅ 目标 | 复用现有 IP 用户、上传限制、文件分类、本地存储和下载计数能力 |
| ✅ 目标 | 新增会话摘要、会话消息、指定上传、私有下载和已读接口 |
| ✅ 目标 | 前端实现在线用户菜单、右下角聊天窗、移动端全屏聊天窗、Toast 提醒和未读角标 |
| ❌ 非目标 | 不引入登录、好友、群组、审批、WebSocket、声音提醒、浏览器通知、删除、撤回、断点续传 |

## What

### 技术方案

#### 架构决策

| 模块 | 职责 | 依赖 |
| --- | --- | --- |
| `private_share` 后端包 | 点对点共享会话、消息、上传、下载、已读业务 | `file`、`user`、`JdbcTemplate` |
| `file` 后端包 | 继续负责实体文件存储、上传校验、文件元数据、公共下载 | `user` |
| `user` 后端包 | 继续负责 IP 用户识别、在线列表、备注 | 无新增依赖 |
| `App.tsx` 前端业务层 | 新增私有共享 API 调用、会话状态、未读状态、Toast 状态 | `/api/private-shares/**` |
| 前端用户列表组件 | 用户菜单和未读角标展示 | `OnlineUser`、会话摘要 |
| 前端聊天窗组件 | 私有会话消息流、指定上传、下载、已读清零 | 私有共享 API |

模块关系：

```text
React App
  ├─ 公共文件列表 -> /api/files
  ├─ 在线用户列表 -> /api/users/online
  └─ 点对点共享 -> /api/private-shares
        ├─ 会话摘要
        ├─ 会话文件消息
        ├─ 指定上传
        ├─ 私有下载
        └─ 已读清零

PrivateShareService
  ├─ UserService / UserRepository：识别当前用户、校验对方用户
  ├─ FileStorageService：保存和读取实体文件
  ├─ FileRepository：创建文件元数据、下载计数
  └─ PrivateShareRepository：维护发送方、接收方、已读状态
```

#### 数据模型变更

| 操作 | 表/实体 | 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 新增 | `fs_private_share` | `id` | BIGINT | PK | 指定共享记录 ID |
| 新增 | `fs_private_share` | `file_id` | BIGINT | NOT NULL, FK `fs_file(id)` | 指向复用的文件元数据 |
| 新增 | `fs_private_share` | `sender_user_id` | BIGINT | NOT NULL, FK `fs_user(id)` | 发送方用户 |
| 新增 | `fs_private_share` | `receiver_user_id` | BIGINT | NOT NULL, FK `fs_user(id)` | 接收方用户 |
| 新增 | `fs_private_share` | `receiver_read_at` | TIMESTAMP | NULL | 接收方查看时间，NULL 表示未读 |
| 新增 | `fs_private_share` | `shared_at` | TIMESTAMP | NOT NULL | 指定共享时间 |
| 新增 | `fs_private_share` | `created_at` | TIMESTAMP | NOT NULL | 创建时间 |
| 新增 | `fs_private_share` | `updated_at` | TIMESTAMP | NOT NULL | 更新时间 |
| 新增索引 | `fs_private_share` | `sender_user_id, receiver_user_id, shared_at` | INDEX |  | 查询两人会话消息 |
| 新增索引 | `fs_private_share` | `receiver_user_id, receiver_read_at` | INDEX |  | 查询当前用户未读数量 |
| 新增索引 | `fs_private_share` | `file_id` | INDEX |  | 文件关联查询 |

实体关系：

- `fs_user` 1:N `fs_file`，沿用公共文件上传者关系。
- `fs_file` 1:1 `fs_private_share`，私有共享文件仍保存在 `fs_file`，通过 `fs_private_share` 决定可见范围。
- `fs_user(sender)` 1:N `fs_private_share`。
- `fs_user(receiver)` 1:N `fs_private_share`。

公共文件隔离策略：

- 公共文件 = `fs_file` 中不存在对应 `fs_private_share` 的记录。
- 修改公共列表、公共单文件下载、公共批量下载查询，只允许访问公共文件。
- 私有下载只能通过 `/api/private-shares/files/{shareId}/download`，并按当前 IP 用户校验发送方或接收方。

#### 接口定义

| 接口 | 方法 | 路径/签名 | 入参 | 出参 | 说明 |
| --- | --- | --- | --- | --- | --- |
| 会话摘要 | GET | `/api/private-shares/conversations` | `HttpServletRequest` | `List<PrivateShareConversationResponse>` | 查询当前用户相关会话、最近文件和未读数 |
| 会话消息 | GET | `/api/private-shares/conversations/{peerUserId}/files` | `peerUserId: Long`, `HttpServletRequest` | `List<PrivateShareFileResponse>` | 查询当前用户和对方之间的文件消息 |
| 指定上传 | POST | `/api/private-shares/conversations/{peerUserId}/files` | `peerUserId: Long`, `file: MultipartFile`, `HttpServletRequest` | `PrivateShareFileResponse` | 上传并共享给指定用户 |
| 私有下载 | GET | `/api/private-shares/files/{shareId}/download` | `shareId: Long`, `HttpServletRequest` | `ResponseEntity<Resource>` | 仅发送方和接收方可下载 |
| 标记已读 | POST | `/api/private-shares/conversations/{peerUserId}/read` | `peerUserId: Long`, `HttpServletRequest` | `PrivateShareReadResponse` | 标记对方发送给当前用户的未读文件 |

后端新增关键类与 public 方法签名：

| 类 | 方法签名 | 职责 |
| --- | --- | --- |
| `PrivateShareController` | `List<PrivateShareConversationResponse> listConversations(HttpServletRequest request)` | 会话摘要接口 |
| `PrivateShareController` | `List<PrivateShareFileResponse> listConversationFiles(Long peerUserId, HttpServletRequest request)` | 会话消息接口 |
| `PrivateShareController` | `PrivateShareFileResponse upload(Long peerUserId, MultipartFile file, HttpServletRequest request)` | 指定上传接口 |
| `PrivateShareController` | `ResponseEntity<Resource> download(Long shareId, HttpServletRequest request)` | 私有下载接口 |
| `PrivateShareController` | `PrivateShareReadResponse markRead(Long peerUserId, HttpServletRequest request)` | 已读接口 |
| `PrivateShareService` | `List<PrivateShareConversationResponse> listConversations(HttpServletRequest request)` | 查询会话摘要 |
| `PrivateShareService` | `List<PrivateShareFileResponse> listConversationFiles(Long peerUserId, HttpServletRequest request)` | 查询会话文件 |
| `PrivateShareService` | `PrivateShareFileResponse upload(Long peerUserId, MultipartFile file, HttpServletRequest request)` | 保存文件和共享关系 |
| `PrivateShareService` | `DownloadFile prepareDownload(Long shareId, HttpServletRequest request)` | 私有下载校验和准备 |
| `PrivateShareService` | `PrivateShareReadResponse markRead(Long peerUserId, HttpServletRequest request)` | 标记已读 |
| `PrivateShareRepository` | `PrivateShareRecord create(PrivateShareRecord record)` | 创建共享记录 |
| `PrivateShareRepository` | `List<PrivateShareFileRecord> findConversationFiles(Long currentUserId, Long peerUserId)` | 查询会话消息 |
| `PrivateShareRepository` | `List<PrivateShareConversationRecord> findConversations(Long currentUserId)` | 查询会话摘要 |
| `PrivateShareRepository` | `PrivateShareFileRecord findAccessibleShare(Long shareId, Long currentUserId)` | 查询当前用户可访问的共享记录 |
| `PrivateShareRepository` | `int markRead(Long currentUserId, Long peerUserId, LocalDateTime readAt)` | 标记接收文件已读 |
| `PrivateShareRepository` | `boolean existsByFileId(Long fileId)` | 判断文件是否私有共享 |
| `FileService` | `SharedFileRecord createFileRecord(MultipartFile file, UserRecord uploader)` | 复用公共上传校验和文件元数据创建 |
| `FileService` | `DownloadFile preparePublicDownload(Long fileId)` | 仅准备公共文件下载 |
| `FileRepository` | `List<SharedFileRecord> findPublicFilesOrderByUploadedAtDesc()` | 查询公共文件 |
| `FileRepository` | `SharedFileRecord findPublicById(Long fileId)` | 查询公共文件详情 |
| `UserRepository` | `UserRecord findById(Long id)` | 按用户 ID 查询对方用户 |

前端新增关键类型与函数签名：

| 类型/函数 | 签名 | 职责 |
| --- | --- | --- |
| `PrivateConversation` | `interface PrivateConversation` | 会话摘要状态 |
| `PrivateShareMessage` | `interface PrivateShareMessage` | 文件消息状态 |
| `fetchPrivateConversations` | `(): Promise<ApiPrivateConversation[]>` | 拉取会话摘要 |
| `fetchPrivateShareMessages` | `(peerUserId: string): Promise<ApiPrivateShareMessage[]>` | 拉取指定会话消息 |
| `uploadPrivateShareFile` | `(peerUserId: string, file: File, onProgress: (progress: number) => void): Promise<ApiPrivateShareMessage>` | 会话内上传 |
| `markPrivateConversationRead` | `(peerUserId: string): Promise<ApiPrivateReadResult>` | 标记已读 |
| `PrivateShareWindow` | `function PrivateShareWindow(props: PrivateShareWindowProps)` | 聊天式窗口 |
| `PrivateShareToast` | `function PrivateShareToast(props: PrivateShareToastProps)` | 页面内提醒 |

#### 错误处理策略

| 错误类型 | 处理方式 | HTTP状态码/异常类 |
| --- | --- | --- |
| 对方用户不存在 | 后端抛出业务异常，前端提示用户不可用 | `ResponseStatusException(HttpStatus.NOT_FOUND)` |
| 对方是当前用户 | 后端拒绝，前端不进入上传 | `ResponseStatusException(HttpStatus.BAD_REQUEST)` |
| 文件缺失 | 复用公共上传校验 | `400` |
| 文件超过大小限制 | 复用公共上传校验 | `413` |
| 文件类型不允许 | 复用公共上传校验 | `400` |
| 当前用户无权访问私有共享 | 返回 404，不暴露记录存在性 | `ResponseStatusException(HttpStatus.NOT_FOUND)` |
| 私有文件实体丢失 | 复用存储层可读性校验 | `404` 或 `500` |
| 会话接口失败 | 前端保留公共列表可用，显示轻量错误 | 前端状态错误 |
| 已读接口失败 | 前端保留角标，下次打开会话重试 | 前端状态错误 |

### 关键决策与理由

| 决策 | 可选方案 | 选择 | 理由 |
| --- | --- | --- | --- |
| 私有共享文件是否复用 `fs_file` | A: 新建完整私有文件表 / B: 复用 `fs_file` 并用关系表隔离 | B | 复用已有上传限制、存储、分类、下载计数，减少重复逻辑 |
| 公共文件隔离方式 | A: `fs_file` 加 `visibility` 字段 / B: 公共查询排除 `fs_private_share` 关联文件 | B | 对已有公共数据零迁移；私有关系独立，降低改动范围 |
| 私有共享已读模型 | A: 每条共享记录一个 `receiver_read_at` / B: 会话级 lastReadAt | A | 未读口径是文件级，记录级字段更直观，清零逻辑简单 |
| 无权限下载状态码 | A: 403 / B: 404 | B | 避免第三方通过状态码判断私有共享记录是否存在 |
| 前端刷新方式 | A: WebSocket / B: 复用轮询 | B | spec 明确不使用实时长连接，现有列表已用 5 秒轮询 |
| 桌面窗口形态 | A: 独立页面 / B: 右下角浮层聊天窗 | B | 符合聊天式提醒体验，不阻塞公共文件列表 |
| 后端模块划分 | A: 私有逻辑塞进 `file` 包 / B: 新增 `private_share` 包 | B | 点对点会话和已读属于独立业务边界，便于测试和维护 |

### 风险与权衡

| 风险 | 概率 | 影响 | 缓解措施 |
| --- | --- | --- | --- |
| 公共下载接口误下载私有文件 | 中 | 高 | 公共查询统一改为 `findPublicById` / `findPublicFilesOrderByUploadedAtDesc`，测试覆盖第三方不可见 |
| 轮询带来请求增多 | 中 | 中 | 复用 5 秒节奏，请求进行中跳过本轮，页面卸载时清理定时器 |
| H2 文件库并发能力有限 | 低 | 中 | 当前产品是局域网轻量共享，写入集中在上传和已读；保持短事务和索引 |
| 私有文件和公共文件共用下载次数 | 低 | 低 | 继续用 `fs_file.download_count`，列表展示口径一致 |

**发布策略**：

- **发布方式**：一次性发布，随单 jar 打包上线。
- **回滚条件**：新接口无法启动、公共文件列表异常、公共下载无法下载。
- **数据迁移**：通过 `schema.sql` 增加 `CREATE TABLE IF NOT EXISTS fs_private_share` 和索引，不改写已有数据。

### 变更文件清单

| 文件路径 | 操作 | 变更说明 |
| --- | --- | --- |
| `FileShareServer/src/main/resources/schema.sql` | 修改 | 新增 `fs_private_share` 表和索引 |
| `FileShareServer/src/main/java/com/fileshare/server/file/FileService.java` | 修改 | 拆出可复用文件元数据创建方法，公共下载只允许公共文件 |
| `FileShareServer/src/main/java/com/fileshare/server/file/FileRepository.java` | 修改 | 新增公共文件查询和按 ID 查询公共文件 |
| `FileShareServer/src/main/java/com/fileshare/server/user/UserRepository.java` | 修改 | 新增按用户 ID 查询 |
| `FileShareServer/src/main/java/com/fileshare/server/private_share/*` | 新增 | 点对点共享 Controller、Service、Repository、DTO、Record |
| `FileShareServer/src/test/java/com/fileshare/server/private_share/*` | 新增 | 点对点共享接口测试 |
| `FileSharePortal/src/app/App.tsx` | 修改 | 新增私有共享 API、状态、用户菜单、聊天窗、未读提醒 |

## How

### 任务拆分

| 任务名称 | 详细描述 | 关联设计章节 | 计划工作量(人天) |
| --- | --- | --- | ---: |
| 【私有共享模型】(后端) 新增数据表和 DTO | 1. 新增 `fs_private_share` 表和索引<br>2. 新增 `PrivateShareRecord`、`PrivateShareFileRecord`、`PrivateShareConversationRecord`<br>3. 新增响应 DTO<br>4. 新增 `UserRepository.findById` | 数据模型变更 | 0.75 |
| 【文件边界】(后端) 区分公共文件和私有文件 | 1. 新增公共文件查询方法<br>2. 公共列表排除私有共享文件<br>3. 公共单文件下载和批量下载拒绝私有文件<br>4. 拆出私有上传可复用的文件记录创建入口 | 数据模型变更 / 接口定义 | 1 |
| 【私有共享接口】(后端) 实现会话、上传、下载、已读 | 1. 新增 `PrivateShareController`<br>2. 新增 `PrivateShareService`<br>3. 新增 `PrivateShareRepository`<br>4. 完成权限校验、无权限 404、未读统计和已读清零 | 架构决策 / 接口定义 / 错误处理策略 | 1.5 |
| 【私有共享测试】(后端) 覆盖接口和隔离行为 | 1. 覆盖发送和接收会话<br>2. 覆盖公共列表不显示私有文件<br>3. 覆盖第三方不可见和无权限下载 404<br>4. 覆盖已读清零、上传限制、自发给自己、用户不存在 | 错误处理策略 / 风险与权衡 | 1 |
| 【用户菜单】(前端) 在线用户项接入指定共享入口 | 1. 扩展在线用户状态携带未读数量<br>2. 点击非当前用户显示菜单<br>3. 菜单点击打开指定共享窗口<br>4. 当前用户备注编辑行为保持不变 | 接口定义 / 变更文件清单 | 0.75 |
| 【会话窗口】(前端) 实现聊天式窗口和消息轮询 | 1. 新增右下角聊天窗和移动端全屏窗<br>2. 加载并轮询会话消息<br>3. 左右区分我发送和对方发送<br>4. 支持下载、预览、失败重试和关闭 | 接口定义 / 关键决策与理由 | 1.25 |
| 【指定上传】(前端) 会话内上传文件给指定用户 | 1. 使用 XHR 上传展示进度<br>2. 上传成功刷新当前会话<br>3. 上传失败在窗口内展示错误<br>4. 不将成功文件追加到公共文件列表 | 接口定义 / 错误处理策略 | 0.75 |
| 【未读提醒】(前端) 实现摘要轮询、Toast 和角标 | 1. 轮询会话摘要<br>2. 用户列表和收起态头像显示角标<br>3. 新未读到达时展示页面内 Toast<br>4. 打开会话后调用已读接口并清零 | 接口定义 / 风险与权衡 | 1 |
| 【联调验收】全栈联调与一体化打包验证 | 1. `npm run build`<br>2. `mvn test`<br>3. `mvn package -Pwith-frontend`<br>4. 单 jar 验证两用户互发、第三方隔离、公共列表隔离、未读清零 | 发布策略 / Verify | 0.75 |
| **合计** |  |  | **8** |

### 任务依赖

```text
- 【私有共享模型】
- 【文件边界】 ← depends: 【私有共享模型】
- 【私有共享接口】 ← depends: 【文件边界】
- 【私有共享测试】 ← depends: 【私有共享接口】
- 【用户菜单】 ← depends: 【私有共享接口】
- 【会话窗口】 ← depends: 【用户菜单】
- 【指定上传】 ← depends: 【会话窗口】
- 【未读提醒】 ← depends: 【用户菜单】, 【会话窗口】
- 【联调验收】 ← depends: 全部任务
```

## Verify

```text
设计自检：
- [x] 所有 spec 功能需求都有对应的技术方案
- [x] 所有技术决策都有理由
- [x] 接口定义完整（入参、出参、异常）
- [x] 数据模型变更明确（新增/修改/删除）
- [x] 任务拆分覆盖全部设计内容
- [x] 任务总量与需求规模匹配
- [x] 无实现代码（只有签名和结构）
- [x] 已按 .best-practices/ 约束检查 Risks/Rollout
```

## Impact

- `FileShareServer` 文件模块：需要新增公共文件查询边界，避免私有文件从公共接口泄露。
- `FileShareServer` 用户模块：新增按用户 ID 查询，继续复用 IP 用户身份。
- `FileShareServer` 新增私有共享模块：新增点对点会话、消息、上传、下载和已读能力。
- `FileSharePortal` 在线用户区域：增加用户菜单和未读角标。
- `FileSharePortal` 文件交互区域：新增聊天式指定共享窗口，不改变公共文件列表主流程。
- 数据库变更：是，新增 `fs_private_share` 表和索引。
- 外部依赖变更：否，继续使用 Spring JDBC、H2 和现有 React 依赖。
