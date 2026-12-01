# Design: 手动删除自己上传的文件

> 来源: spec.md
> 生成时间: 2026-05-25
> 阶段: design

## Why

### 背景与现状

当前后端以 `FileController` 提供公开文件上传、列表、下载和批量下载，以 `PrivateShareController` 提供指定共享上传、会话列表、消息列表和下载。公开文件和指定共享文件最终都落到 `fs_file`，指定共享额外通过 `fs_private_share` 关联发送方和接收方。

现有过期清理已经具备实体文件删除、指定共享关系删除和文件元数据删除能力。前端公共文件模型包含 `uploaderIpAddress`，指定共享消息模型包含 `mine`，可用于判断当前页面是否展示删除入口。

### 设计目标 / 非目标

| 类型 | 说明 |
|------|------|
| 目标 | 提供单文件删除接口，公开文件和指定共享文件复用同一删除入口 |
| 目标 | 后端强制校验当前 IP 用户必须是文件上传者 |
| 目标 | 删除时同步移除磁盘实体、指定共享关系和文件元数据 |
| 目标 | 前端仅对自己上传或发送的文件展示删除按钮，并在删除后刷新数据 |
| 非目标 | 不做管理员删除、批量删除、回收站、恢复文件 |
| 非目标 | 不改变当前基于 IP 识别用户的产品模型 |

## What

### 技术方案

#### 架构决策

| 模块 | 职责 | 依赖 |
|------|------|------|
| `FileController` | 暴露统一文件删除 HTTP 接口 | `FileService` |
| `FileService` | 获取当前用户、校验上传者、执行删除编排 | `UserService`、`FileRepository`、`FileStorageService`、`PrivateShareRepository` |
| `FileRepository` | 按 ID 查询和删除 `fs_file` 元数据 | `JdbcTemplate` |
| `PrivateShareRepository` | 按文件 ID 删除 `fs_private_share` 关系 | `JdbcTemplate` |
| `FileSharePortal/App.tsx` | 展示删除入口、调用删除接口、刷新列表和会话 | 现有 API helper |

统一删除流程：

```text
前端点击删除
  -> DELETE /api/files/{fileId}
  -> FileService 获取当前 IP 用户
  -> FileRepository 查询 fs_file
  -> 校验 uploader_user_id
  -> FileStorageService 删除实体文件
  -> PrivateShareRepository 删除共享关系
  -> FileRepository 删除文件记录
  -> 前端刷新公共列表或指定共享会话
```

#### 数据模型变更

| 操作 | 表/实体 | 字段 | 类型 | 约束 | 说明 |
|------|---------|------|------|------|------|
| 无 | `fs_file` | 无 | 无 | 无 | 已有 `uploader_user_id` 支持权限判断 |
| 无 | `fs_private_share` | 无 | 无 | 无 | 已有 `file_id` 支持按文件删除共享关系 |

实体关系保持不变：`fs_file` 与 `fs_private_share` 通过 `fs_private_share.file_id` 关联；公开文件是不在 `fs_private_share` 中出现的 `fs_file` 记录。

#### 接口定义

| 接口 | 方法 | 路径/签名 | 入参 | 出参 | 说明 |
|------|------|----------|------|------|------|
| 删除文件 | DELETE | `/api/files/{fileId}` | `fileId: Long`，`HttpServletRequest` | `204 No Content` | 删除当前用户上传的公开或指定共享文件 |
| 控制器方法 | Java | `ResponseEntity<Void> delete(@PathVariable Long fileId, HttpServletRequest request)` | 文件 ID、HTTP 请求 | 空响应 | 只做请求转发和状态返回 |
| 业务方法 | Java | `void deleteOwnedFile(Long fileId, HttpServletRequest request)` | 文件 ID、HTTP 请求 | 无 | 查询当前用户并执行权限校验和删除编排 |
| 前端 API | TypeScript | `deleteFile(fileId: string): Promise<void>` | 文件 ID | 无 | 调用统一删除接口，失败时抛出错误 |

#### 错误处理策略

| 错误类型 | 处理方式 | HTTP状态码/异常类 |
|---------|---------|----------------|
| 文件不存在 | 返回文件不存在 | `404 NOT_FOUND` / `ResponseStatusException` |
| 当前用户不是上传者 | 返回禁止删除 | `403 FORBIDDEN` / `ResponseStatusException` |
| 磁盘实体文件已不存在 | 继续删除数据库记录 | `204 NO_CONTENT` |
| 磁盘实体文件删除 IO 异常 | 中断删除，保留数据库记录 | `500 INTERNAL_SERVER_ERROR` / 复用 `FileStorageService.deleteIfExists` |
| 前端删除请求失败 | 保留当前数据并展示错误提示 | 页面内提示或现有 `alert` |

### 关键决策与理由

| 决策 | 可选方案 | 选择 | 理由 |
|------|---------|------|------|
| 删除接口范围 | A: 公共和指定共享分别建接口 / B: 统一按 `fileId` 删除 | B | 两类文件都以 `fs_file.id` 为主键，统一接口减少重复权限逻辑 |
| 权限判断依据 | A: 前端隐藏按钮 / B: 后端按当前 IP 用户校验上传者 | B | 前端只能改善交互，安全边界必须在后端 |
| 删除顺序 | A: 先删数据库再删实体 / B: 先删实体再删数据库 | B | 满足实体删除失败时数据库保持不变的验收要求，并复用现有清理顺序 |
| 前端公共文件归属判断 | A: 后端新增 `mine` 字段 / B: 前端用 `currentUser.ipAddress` 与 `uploaderIpAddress` 比较 | B | 现有响应字段已足够，避免扩大接口变更 |
| 指定共享删除入口判断 | A: 再计算 senderUserId / B: 复用 `message.mine` | B | 现有 `mine` 已表示当前用户是否发送该消息 |

### 风险与权衡

| 风险 | 概率 | 影响 | 缓解措施 |
|------|------|------|---------|
| 文件实体删除成功后数据库删除失败 | 低 | 数据库残留但文件不可下载 | 保持删除逻辑简单；后续访问下载返回 404，自动清理可继续处理残留 |
| 同一出口 IP 下多设备共享删除权限 | 中 | 同 IP 设备互相视为同一用户 | 符合当前产品模型，在界面和需求文档中不改变该约束 |

### 变更文件清单

| 文件路径 | 操作 | 变更说明 |
|---------|------|---------|
| `FileShareServer/src/main/java/com/fileshare/server/file/FileController.java` | 修改 | 新增 `DELETE /api/files/{fileId}` |
| `FileShareServer/src/main/java/com/fileshare/server/file/FileService.java` | 修改 | 新增上传者校验和删除编排方法 |
| `FileShareServer/src/main/java/com/fileshare/server/file/FileRepository.java` | 复用/按需补充 | 复用 `findById`、`deleteById` |
| `FileShareServer/src/main/java/com/fileshare/server/private_share/PrivateShareRepository.java` | 复用 | 复用 `deleteByFileId` |
| `FileShareServer/src/test/java/com/fileshare/server/file/FileControllerTests.java` | 修改 | 增加公开文件删除、403、404、下载后 404 测试 |
| `FileShareServer/src/test/java/com/fileshare/server/private_share/PrivateShareControllerTests.java` | 修改 | 增加指定共享发送者删除和接收者禁止删除测试 |
| `FileSharePortal/src/app/App.tsx` | 修改 | 增加删除 API、删除按钮、确认和刷新逻辑 |

## How

### 任务拆分

| 任务名称 | 详细描述 | 关联设计章节 | 计划工作量(人天) |
|----------|---------|------------|--------------|
| 【删除接口】(后端) 实现统一删除接口 | 1. 在文件控制器新增 DELETE 接口<br>2. 在文件服务新增按当前用户删除文件能力<br>3. 校验 204、403、404、实体缺失继续删除<br>4. 保持公开和指定共享共用同一删除入口 | 接口定义、错误处理策略 | 1 |
| 【删除入口】(前端) 实现公共文件删除交互 | 1. 新增删除 API helper<br>2. 公共文件卡片和移动端行仅对本人上传文件显示删除按钮<br>3. 删除前确认，删除成功后刷新公共文件列表和批量选择状态<br>4. 删除失败展示错误提示 | 架构决策、接口定义 | 0.75 |
| 【私有删除】(前端) 实现指定共享删除交互 | 1. 指定共享消息仅 `mine=true` 时显示删除按钮<br>2. 删除时使用 `message.fileId` 调用统一接口<br>3. 删除成功后刷新当前会话和会话摘要<br>4. 删除失败展示会话内错误提示 | 架构决策、接口定义 | 0.75 |
| 【联调测试】联调 + 回归验证 | 1. 运行后端单测覆盖权限和数据删除<br>2. 构建前端验证类型和编译<br>3. 验证上传、下载、批量下载、过期清理不回归<br>4. 验证打包后统一服务可访问 | 错误处理策略、变更文件清单 | 0.5 |
| **合计** | | | **3** |

**任务排序原则**：先后端接口与测试，再前端公共删除，再前端指定共享删除，最后联调构建。

**任务依赖**：

```text
- 【删除接口】(后端) 实现统一删除接口
- 【删除入口】(前端) 实现公共文件删除交互 ← depends: 【删除接口】
- 【私有删除】(前端) 实现指定共享删除交互 ← depends: 【删除接口】
- 【联调测试】联调 + 回归验证 ← depends: 【删除入口】, 【私有删除】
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

- FileShareServer 文件模块：新增统一删除接口和权限校验。
- FileShareServer 指定共享模块：删除文件时同步清理共享关系，不新增指定共享删除接口。
- FileSharePortal 公共文件区域：新增本人文件删除按钮和删除后刷新。
- FileSharePortal 指定共享会话：新增本人消息删除按钮和删除后刷新。
- 数据库变更：否。
- 外部依赖变更：否。
