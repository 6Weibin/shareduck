> 来源: spec.md
> 生成时间: 2026-12-01
> 阶段: design

# 离线用户自动移除技术设计

## Why

### 背景与现状

- `fs_user` 唯一约束按 IP 建档，`listOnlineUsers` 返回全部用户，仅按心跳计算在线/离线。
- `fs_file.uploader_user_id`、`fs_private_share.sender/receiver_user_id` 均外键引用 `fs_user`，且无级联删除。
- 私享内容保留 15 天，若物理删除 5 天未活跃用户，会破坏对方仍在保留期内的会话数据。

### 设计目标

| 类型 | 内容 |
| --- | --- |
| ✅ 目标 | 列表按活跃时间收敛；当前用户始终可见；复访自动恢复；阈值可配置 |
| ❌ 非目标 | 物理删除用户、级联清理文件/会话、管理后台 |

## What

### 技术方案

#### 配置定义

| 配置项 | 默认值 | 说明 |
| --- | --- | --- |
| `fileshare.user.offline-removal-days` | `5` | 离线超过该天数从用户列表移除 |

#### 关键类与方法

| 类 | 变更 |
| --- | --- |
| `UserProperties` | 新增 `offlineRemovalDays` |
| `UserRepository` | `findAllUsers()` 改为 `findUsersSeenSince(threshold, currentIpAddress)` |
| `UserService.listOnlineUsers` | 计算 `now - offlineRemovalDays` 并调用新查询 |

查询 SQL：

```sql
SELECT * FROM fs_user
WHERE last_seen_at >= ? OR ip_address = ?
ORDER BY COALESCE(last_heartbeat_at, last_seen_at, created_at) DESC, id DESC
```

#### 为什么用 `last_seen_at`

`touchLastSeen`、`touchHeartbeat`、`updateRemark` 都会刷新 `last_seen_at`，任何业务访问都会更新，是“最后活动时间”的最准确口径；`last_heartbeat_at` 只反映页面心跳。

#### 为什么不做物理删除

1. 用户关联 `fs_file` 与 `fs_private_share`，直接 DELETE 会被外键拒绝。
2. 级联删除会误删对方仍在 15 天保留期内的私享文件/文本消息。
3. 查询过滤可让同一 IP 复访立即恢复，零数据丢失，改动面最小。

### 关键决策与理由

| 决策 | 可选方案 | 选择 | 理由 |
| --- | --- | --- | --- |
| 移除口径 | 列表过滤 / 软删除 / 级联删除 | 列表过滤 | 无表结构变更、无外键与误删风险 |
| 时间口径 | 心跳时间 / 最近访问时间 | `last_seen_at` | 所有业务访问都会刷新 |
| 当前用户 | 统一过滤 / 始终保留 | 始终保留 | 避免“自己看不到自己” |

### 变更文件清单

| 路径 | 操作 | 说明 |
| --- | --- | --- |
| `user/UserProperties.java` | 修改 | 新增阈值配置 |
| `user/UserRepository.java` | 修改 | 按活跃时间过滤查询 |
| `user/UserService.java` | 修改 | 计算阈值并调用 |
| `resources/application.yml` | 修改 | 默认 5 天 |
| `resources/schema.sql` | 修改 | `last_seen_at` 索引 |
| `UserControllerTests.java` | 修改 | 5 天过滤与当前用户保留用例 |
| `README.md` | 修改 | 功能与配置说明 |

## How

### 任务拆分

| 任务名称 | 详细描述 | 关联设计章节 | 计划工作量(人天) |
| --- | --- | --- | --- |
| 配置与查询 | 新增配置、索引与过滤查询 | 技术方案 | 0.3 |
| 服务接入 | 列表计算阈值 | 技术方案 | 0.2 |
| 测试 | 5 天/4 天/当前用户用例 | 测试 | 0.3 |
| 文档 | README 与 changes | 全部 | 0.2 |
| **合计** | | | **1.0** |

### 任务依赖

```text
UserProperties → UserRepository → UserService → 测试
README/changes 可并行
```

## Verify

```text
1. 5 天前活跃用户不出现在 /api/users/online
2. 4 天前活跃用户以 offline 状态出现
3. 当前请求 IP 即使 6 天未活跃也返回 current=true
4. 原有 6 分钟离线用户仍展示
5. mvn test 全绿
```

## Impact

- 用户列表返回条数随活跃用户规模收敛。
- 仅新增一个索引与查询条件，无数据迁移与回滚风险。
- 已知限制：被移除用户的历史记录仍保留在库中，仅供外键与历史会话使用。
