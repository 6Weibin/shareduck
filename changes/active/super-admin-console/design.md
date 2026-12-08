# 超级管理员控制台 · Design

## 后端模块

```text
com.fileshare.server.admin/
├── AdminAuthService / Controller / Filter
├── AdminCredentialRepository / AdminSessionRepository / Record
├── AdminSettingRepository
├── BlacklistService / Repository / Controller / IpBlacklistFilter
├── AdminSystemUserService
├── AdminUserService / Response / Controller
├── AdminFileService / Controller / Response / PageResponse
└── AdminMonitorService / Controller
com.fileshare.server.config/RuntimeSettings
```

## 数据表

- `fs_app_setting(setting_key, setting_value, updated_at)`
- `fs_admin_credential(id=1, password_hash, updated_at)`
- `fs_admin_session(token_hash, created_at, last_access_at, expires_at)`
- `fs_blacklist(id, ip_address unique, reason, created_at, updated_at)`

## 认证流程

1. `AdminAuthFilter` 拦截 `/api/admin/**`，登录接口除外；校验 `X-Admin-Token`，刷新最近访问。
2. 无 token / 过期 / 空闲超时 → 401 `{code:"ADMIN_UNAUTHORIZED"}`，`Cache-Control: no-store`。
3. 会话只存 token 的 SHA-256；token 由 `SecureRandom` 32 字节 Base64URL 生成。
4. 登录失败按 IP 在内存计数：10 分钟窗口，5 次后锁定 15 分钟。

## 运行时设置

- `RuntimeSettings` 启动时从 `fs_app_setting` 读取，缺失回退 yml。
- 白名单和不活跃天数保存在内存 `volatile` 字段；保存时同时写库。
- `FileService` 注入 `RuntimeSettings`，上传前校验扩展名；移除 `.fsbk` 兜底。
- `UserService` 注入 `RuntimeSettings`，用户列表按运行时天数过滤。

## 黑名单

- `IpBlacklistFilter` 在普通接口与 WebSocket 握手上校验；`PrivateChatHandshakeInterceptor` 双重校验。
- 拉黑后 `PrivateChatSessionRegistry.closeUserSessions` 发送 1008 关闭连接；`UserRepository.markOffline` 清除心跳。
- `/api/admin/**` 不受黑名单影响。

## 管理员文件

- 列表 SQL 关联 `fs_user`（上传者）与 `fs_private_share` + `fs_user`（接收者）。
- scope 由 `ps.id` 是否为空判断。
- 管理员上传使用 `__admin__` 系统用户，普通用户列表按 IP 排除。
- 删除复用 `FileService.deleteFileAsAdmin`：先删实体文件，再删私享关系与元数据。
- 管理端媒体需要 Header，前端用 `fetchAdminBlob` + ObjectURL 预览/下载。

## 监控

- `AdminMonitorService` 使用 OSHI 采集；每 1 秒缓存快照。
- CPU 使用相邻 ticks 差；网络速率使用上次采样字节差；进程按累计 CPU 排序 Top 8。
- 文件统计直接 SQL 聚合；部署配置从 `Environment` / `FileProperties` / `RuntimeSettings` / `AdminProperties` 读取。
- 不落库；分组失败返回 `available:false`。

## 安全

- 密码 bcrypt；token 摘要存储；管理接口 no-store。
- 管理入口可见是本次产品决策；服务端 token 校验与锁定仍完整实现。
- 管理员可查看私享文件，README 与设置页明确告知。
- 锁定期与失败计数为单实例内存态；会话落库。
