> 来源：proposal.md
> 生成时间：2026-12-01
> 阶段：spec

# 离线用户自动移除规格

## Why

用户列表需要按活跃时间自动收敛，避免长期未访问的 IP 用户持续堆积。

## What

| 功能 | 验收标准 | 优先级 |
| --- | --- | --- |
| 自动移除 | 最近活跃时间早于“当前时间 - 5 天”的用户不出现在用户列表 | P0 |
| 阈值内保留 | 离线但未超过 5 天的用户仍以 `offline` 状态展示 | P0 |
| 当前用户保留 | 当前请求 IP 对应用户即使超过阈值也返回，`current=true` | P0 |
| 自动恢复 | 被移除的 IP 再次访问后刷新 `last_seen_at`，重新出现在列表 | P1 |
| 可配置 | 阈值由 `fileshare.user.offline-removal-days` 控制，默认 5 | P1 |

**不做的事：** 物理删除用户记录、级联删除文件/私享会话、管理后台、黑名单。

## How

### 1. 正常流程

1. 前端每 5 秒请求 `/api/users/online`。
2. 后端解析当前 IP，计算 `activeSince = now - offlineRemovalDays`。
3. 查询 `last_seen_at >= activeSince` 或 `ip_address = 当前 IP` 的用户。
4. 按最近活跃时间倒序返回，并计算在线/离线状态。
5. 用户再次访问任一接口时 `last_seen_at` 被刷新，列表自动恢复显示。

### 2. 功能场景

#### 场景：超过 5 天未活跃

- **Given** 用户 A 的 `last_seen_at` 为 5 天前
- **When** 其他用户查询用户列表
- **Then** 列表不包含用户 A

#### 场景：离线但未超过阈值

- **Given** 用户 B 的 `last_seen_at` 为 4 天前
- **When** 查询用户列表
- **Then** 用户 B 存在，`status=offline`

#### 场景：当前用户长期未活跃

- **Given** 当前请求 IP 的记录最后活跃于 6 天前
- **When** 该 IP 直接查询用户列表
- **Then** 当前用户仍返回，`current=true`

#### 场景：再次访问后恢复

- **Given** 用户 A 已被列表过滤
- **When** 用户 A 重新打开页面（触发 `/api/users/current` 或心跳）
- **Then** `last_seen_at` 刷新，用户 A 重新出现在列表

### 3. 数据与边界

- “最近活跃时间”取 `fs_user.last_seen_at`，由 `getOrCreateCurrentUserRecord`、心跳、备注更新等路径持续刷新。
- 仅影响列表查询，不删除数据库记录；文件与私享会话按各自保留期独立清理。
- 阈值配置为 0 或负数时等价于只返回当前用户（按原配置语义执行，不做特殊兜底）。

## Verify

- `mvn test` 中用户列表用例：5 天以上隐藏、4 天内保留、当前用户始终可见、原有 6 分钟离线仍展示。

## Impact

- 用户列表查询增加一个时间条件与 `last_seen_at` 索引。
- 前端无需改动，5 秒轮询自动生效。
