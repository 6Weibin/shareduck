> 来源: spec.md
> 生成时间: 2026-05-23
> 阶段: design

# 文件保存期限与自动清理技术设计

## Why

### 背景与现状

当前后端是 Spring Boot 2.7 + Java 8，文件实体由 `FileStorageService` 保存到 `fileshare.file.storage-dir`，文件元数据写入 `fs_file`。公开共享文件通过 `FileController`、`FileService`、`FileRepository` 查询和下载；指定共享文件复用 `fs_file`，并通过 `fs_private_share` 记录点对点关系。

现有 `fs_file` 只有 `uploaded_at`、`created_at`、`updated_at`，没有显式过期时间；`FileStorageService` 只有保存和解析可读路径，没有删除能力；应用启动类未启用 Spring 定时任务。项目根目录不是 Git 仓库，`git log` 不可用。

### 设计目标 / 非目标

| 类型 | 说明 |
| --- | --- |
| 目标 | 公开共享文件默认 7200 分钟后自动清理实体文件和 `fs_file` 数据 |
| 目标 | 指定共享文件默认 21600 分钟后自动清理实体文件、`fs_private_share` 数据和 `fs_file` 数据 |
| 目标 | 保存期限通过配置文件分别调整，并校验必须大于 0 |
| 目标 | 历史文件在没有显式过期时间时按上传时间和当前配置参与清理 |
| 目标 | 实体文件缺失时仍清理数据库，实体文件删除失败时保留数据库供下轮重试 |
| 非目标 | 不做前端保存期限展示，不做单文件自定义期限，不做回收站、恢复、延期、审批和总容量限制 |

## What

### 技术方案

#### 架构决策

| 模块 | 职责 | 依赖 |
| --- | --- | --- |
| `FileProperties` | 增加公开/指定共享保存分钟数、清理间隔、单轮清理数量配置 | Spring Boot 配置绑定 |
| `FileShareServerApplication` | 启用 Spring 定时任务 | `@EnableScheduling` |
| `FileService` | 上传时按公开共享保存期限写入 `expires_at` | `FileProperties`、`FileRepository` |
| `PrivateShareService` | 指定共享上传后将文件过期时间改为指定共享保存期限 | `FileRepository` |
| `FileRepository` | 维护 `expires_at`，查询过期公开文件，删除文件元数据 | `JdbcTemplate` |
| `PrivateShareRepository` | 查询过期指定共享文件，删除指定共享关系 | `JdbcTemplate` |
| `FileStorageService` | 删除本地实体文件，实体缺失视为已删除 | `java.nio.file.Files` |
| `FileRetentionCleanupService` | 定时扫描过期文件，按文件类型清理实体和数据库 | 文件模块、指定共享模块 |

模块关系：

```text
Spring Scheduler
  └─ FileRetentionCleanupService
       ├─ FileRepository：查询/删除公开过期文件、删除 fs_file
       ├─ PrivateShareRepository：查询/删除指定共享关系
       └─ FileStorageService：删除实体文件

Upload Flow
  ├─ FileService.createFileRecord(..., expiresAt)
  └─ PrivateShareService.upload(...) -> FileRepository.updateExpiresAt(...)
```

#### 数据模型变更

| 操作 | 表/实体 | 字段/索引 | 类型 | 说明 |
| --- | --- | --- | --- | --- |
| 新增字段 | `fs_file` | `expires_at` | TIMESTAMP NULL | 新上传文件写入显式过期时间；历史文件允许 NULL |
| 新增索引 | `fs_file` | `idx_fs_file_expires_at` | INDEX | 支持定时任务按过期时间扫描 |

兼容策略：

- 新上传公开共享文件：`expires_at = uploaded_at + publicRetentionMinutes`。
- 新上传指定共享文件：先创建文件记录，再更新 `expires_at = uploaded_at + privateRetentionMinutes`。
- 历史文件：`expires_at IS NULL` 时，清理任务按 `uploaded_at + 当前配置保存分钟数` 判断。
- 查询接口不需要新增响应字段，本需求不要求前端展示过期时间。

#### 配置定义

| 配置项 | 默认值 | 类型 | 说明 |
| --- | --- | --- | --- |
| `fileshare.file.public-retention-minutes` | `7200` | int | 公开共享文件保存分钟数 |
| `fileshare.file.private-retention-minutes` | `21600` | int | 指定共享文件保存分钟数 |
| `fileshare.file.cleanup-interval-ms` | `60000` | long | 清理任务固定间隔，默认 1 分钟 |
| `fileshare.file.cleanup-batch-size` | `100` | int | 单轮每类文件最多清理数量 |

约束：

- `publicRetentionMinutes`、`privateRetentionMinutes`、`cleanupIntervalMs`、`cleanupBatchSize` 必须大于 0。
- 配置校验在应用启动时执行，非法配置导致服务启动失败。

#### 后端关键类与方法签名

| 类 | 方法签名 | 职责 |
| --- | --- | --- |
| `FileProperties` | `int getPublicRetentionMinutes()` / `setPublicRetentionMinutes(int)` | 公开共享保存分钟数 |
| `FileProperties` | `int getPrivateRetentionMinutes()` / `setPrivateRetentionMinutes(int)` | 指定共享保存分钟数 |
| `FileProperties` | `long getCleanupIntervalMs()` / `setCleanupIntervalMs(long)` | 清理任务间隔 |
| `FileProperties` | `int getCleanupBatchSize()` / `setCleanupBatchSize(int)` | 清理批量大小 |
| `SharedFileRecord` | `LocalDateTime getExpiresAt()` / `setExpiresAt(LocalDateTime)` | 文件显式过期时间 |
| `FileService` | `SharedFileRecord createFileRecord(MultipartFile file, UserRecord uploader, LocalDateTime expiresAt)` | 创建指定过期时间的文件记录 |
| `FileRepository` | `void updateExpiresAt(Long fileId, LocalDateTime expiresAt)` | 调整文件过期时间 |
| `FileRepository` | `List<SharedFileRecord> findExpiredPublicFiles(LocalDateTime now, LocalDateTime fallbackBefore, int limit)` | 查询过期公开文件 |
| `FileRepository` | `void deleteById(Long fileId)` | 删除文件元数据 |
| `PrivateShareRepository` | `List<PrivateShareFileRecord> findExpiredPrivateFiles(LocalDateTime now, LocalDateTime fallbackBefore, int limit)` | 查询过期指定共享文件 |
| `PrivateShareRepository` | `void deleteByFileId(Long fileId)` | 删除指定共享关系 |
| `FileStorageService` | `boolean deleteIfExists(String storageName)` | 删除实体文件，实体不存在返回 true |
| `FileRetentionCleanupService` | `void cleanupExpiredFiles()` | 定时清理入口 |
| `FileRetentionCleanupService` | `int cleanupExpiredPublicFiles(LocalDateTime now)` | 清理公开共享过期文件 |
| `FileRetentionCleanupService` | `int cleanupExpiredPrivateFiles(LocalDateTime now)` | 清理指定共享过期文件 |

#### 清理流程

公开共享清理：

```text
1. now = LocalDateTime.now()
2. fallbackBefore = now - publicRetentionMinutes
3. 查询 fs_file 中满足：
   - 不存在 fs_private_share 关系
   - expires_at <= now，或 expires_at IS NULL 且 uploaded_at <= fallbackBefore
4. 对每个文件先删除实体文件
5. 实体文件删除成功或已不存在时，删除 fs_file
6. 实体文件删除失败时，不删除 fs_file，记录错误并等待下轮重试
```

指定共享清理：

```text
1. now = LocalDateTime.now()
2. fallbackBefore = now - privateRetentionMinutes
3. 查询 fs_private_share JOIN fs_file 中满足：
   - expires_at <= now，或 expires_at IS NULL 且 uploaded_at <= fallbackBefore
4. 对每个文件先删除实体文件
5. 实体文件删除成功或已不存在时，先删除 fs_private_share，再删除 fs_file
6. 实体文件删除失败时，不删除数据库数据，记录错误并等待下轮重试
```

#### 查询与下载保护

| 接口/流程 | 设计 |
| --- | --- |
| 公共文件列表 | 清理成功后数据已删除，现有公共查询自然不返回 |
| 公共下载 | 清理成功后 `findPublicById` 返回空，继续返回 404 |
| 公共批量下载 | 清理成功后 `findPublicByIds` 数量不足，继续返回 404 |
| 指定共享会话摘要 | 清理成功后 `fs_private_share` 数据已删除，自然不返回 |
| 指定共享会话文件 | 清理成功后 `fs_private_share` 数据已删除，自然不返回 |
| 指定共享下载 | 清理成功后 `findAccessibleShare` 返回空，继续返回 404 |

不在每个查询中增加过期条件，理由是 spec 允许“到期后在下一次自动清理任务执行时删除”，且统一清理可减少查询 SQL 复杂度。

### 关键决策与理由

| 决策 | 可选方案 | 选择 | 理由 |
| --- | --- | --- | --- |
| 过期时间存储位置 | A: 只按 `uploaded_at + 配置` 动态计算 / B: `fs_file` 增加 `expires_at` | B | 新上传文件过期时间固定，不受后续配置变化影响；历史文件仍可动态兼容 |
| 指定共享过期时间写入方式 | A: `FileService` 感知私有共享 / B: 私有上传后更新 `expires_at` | B | 保持 `FileService` 仍以公共上传默认值为主，私有业务由 `PrivateShareService` 调整 |
| 清理服务位置 | A: 放入 `FileService` / B: 新增 `FileRetentionCleanupService` | B | 清理是后台任务，和上传/下载职责不同，独立服务更清晰 |
| 删除顺序 | A: 先删数据库再删实体 / B: 先删实体再删数据库 | B | 避免数据库已删但实体文件残留失去追踪；实体删除失败时可重试 |
| 查询是否过滤已过期未清理文件 | A: 所有查询加过期过滤 / B: 依赖清理删除后不可见 | B | spec 不要求到期瞬间不可见；少改 SQL，降低公共/私有查询复杂度 |
| 调度方案 | A: 引入外部任务框架 / B: Spring `@Scheduled` | B | 当前需求轻量，Spring Boot 内置调度足够，无需新依赖 |

### 风险与权衡

| 风险 | 概率 | 影响 | 缓解措施 |
| --- | --- | --- | --- |
| 实体文件删除成功但数据库删除失败 | 低 | 列表短期可能出现不可下载记录 | 下轮清理将实体缺失视为已删除并继续清理数据库 |
| 大量过期文件单轮清理时间长 | 中 | 影响服务启动后运行性能 | 使用 `cleanup-batch-size` 控制单轮处理数量 |
| 配置变更影响历史文件判断 | 中 | 历史文件过期边界随当前配置变化 | spec 已明确历史文件按当前配置判断 |
| H2 文件库写入并发有限 | 低 | 清理与上传同时写入时可能互相等待 | 单轮批量限制，单文件短事务，失败下轮重试 |

**发布策略**：

- 发布方式：随后端 jar 一次性发布。
- 数据迁移：`schema.sql` 增加 `ALTER TABLE ... ADD COLUMN IF NOT EXISTS expires_at` 和索引；不强制回填历史数据。
- 回滚条件：服务启动失败、上传失败、公共列表或指定共享列表异常、清理误删未过期文件。

### 变更文件清单

| 文件路径 | 操作 | 变更说明 |
| --- | --- | --- |
| `FileShareServer/src/main/resources/schema.sql` | 修改 | `fs_file` 增加 `expires_at` 字段和索引 |
| `FileShareServer/src/main/resources/application.yml` | 修改 | 增加保存期限和清理任务配置 |
| `FileShareServer/src/main/java/com/fileshare/server/FileShareServerApplication.java` | 修改 | 启用定时任务 |
| `FileShareServer/src/main/java/com/fileshare/server/file/FileProperties.java` | 修改 | 增加保存期限、清理间隔、批量大小配置和校验 |
| `FileShareServer/src/main/java/com/fileshare/server/file/SharedFileRecord.java` | 修改 | 增加 `expiresAt` 字段 |
| `FileShareServer/src/main/java/com/fileshare/server/file/FileService.java` | 修改 | 上传时写入公开共享默认过期时间，提供指定过期时间入口 |
| `FileShareServer/src/main/java/com/fileshare/server/file/FileRepository.java` | 修改 | 写入/读取 `expires_at`，查询和删除过期公开文件 |
| `FileShareServer/src/main/java/com/fileshare/server/file/FileStorageService.java` | 修改 | 增加实体文件删除能力 |
| `FileShareServer/src/main/java/com/fileshare/server/private_share/PrivateShareService.java` | 修改 | 指定共享上传后调整为私有保存期限 |
| `FileShareServer/src/main/java/com/fileshare/server/private_share/PrivateShareRepository.java` | 修改 | 查询/删除过期指定共享关系 |
| `FileShareServer/src/main/java/com/fileshare/server/file/FileRetentionCleanupService.java` | 新增 | 定时清理公开和指定共享过期文件 |
| `FileShareServer/src/test/java/com/fileshare/server/file/*` | 修改/新增 | 覆盖公开文件过期和清理 |
| `FileShareServer/src/test/java/com/fileshare/server/private_share/*` | 修改/新增 | 覆盖指定共享过期和清理 |

## How

### 任务拆分

| 任务名称 | 详细描述 | 关联设计章节 | 计划工作量(人天) |
| --- | --- | --- | ---: |
| 【数据模型】扩展文件过期时间 | 修改 `schema.sql`、`SharedFileRecord`、`FileRepository`，支持 `expires_at` 读写和历史 NULL 兼容 | 数据模型变更 | 0.5 |
| 【配置】增加保存期限配置 | 修改 `FileProperties` 和 `application.yml`，增加公开/指定保存分钟数、清理间隔、批量大小，并完成启动校验 | 配置定义 | 0.5 |
| 【上传链路】写入过期时间 | 公开上传写入 7200 分钟默认过期时间，指定共享上传写入 21600 分钟默认过期时间；配置变更对新文件生效 | 后端关键类与方法签名 | 0.75 |
| 【存储能力】支持实体删除 | 在 `FileStorageService` 增加 `deleteIfExists`，保证路径安全校验、实体缺失视为成功、删除失败向上抛出 | 清理流程 | 0.5 |
| 【清理服务】实现定时清理 | 新增 `FileRetentionCleanupService`，启用 `@Scheduled`，按公开/指定两类扫描和清理，单文件失败不影响其他文件 | 清理流程 / 风险与权衡 | 1.25 |
| 【仓库清理】补齐过期查询和删除 | `FileRepository` 查询/删除过期公开文件；`PrivateShareRepository` 查询/删除过期指定共享关系 | 后端关键类与方法签名 | 0.75 |
| 【测试】覆盖保存期限和清理行为 | 覆盖默认期限、配置期限、公开清理、指定清理、历史文件、实体缺失、实体删除失败、单文件失败不阻断 | 风险与权衡 / Verify | 1 |
| 【联调验收】构建与运行验证 | 执行 `mvn test`、`npm run build`、`mvn package -Pwith-frontend`，启动单 jar 验证健康接口和基础访问 | 发布策略 | 0.5 |
| **合计** |  |  | **5.75** |

### 任务依赖

```text
- 【数据模型】
- 【配置】
- 【上传链路】 ← depends: 【数据模型】, 【配置】
- 【存储能力】
- 【仓库清理】 ← depends: 【数据模型】
- 【清理服务】 ← depends: 【配置】, 【存储能力】, 【仓库清理】
- 【测试】 ← depends: 【上传链路】, 【清理服务】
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
- [x] 已按最佳实践文档约束检查 Risks/Rollout
```

## Impact

- 后端文件模块：新增过期时间、实体删除能力和清理服务。
- 后端指定共享模块：新增过期指定共享查询与关系删除，上传链路调整私有文件过期时间。
- 数据库：`fs_file` 增加 `expires_at`，历史数据允许 NULL。
- 前端：无功能改动。
- 部署：需要确保服务进程具备删除 `fileshare.file.storage-dir` 下文件的权限。
