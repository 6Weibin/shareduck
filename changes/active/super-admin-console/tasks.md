# 超级管理员控制台 · Tasks

## 认证

- [x] `fs_admin_credential` / `fs_admin_session` 表
- [x] bcrypt 初始化（env / 随机密码）
- [x] 登录、登出、会话校验、修改密码
- [x] token 只存 SHA-256；2h 空闲 / 12h 绝对
- [x] 5 次失败 / 10 分钟窗口 / 15 分钟锁定
- [x] `AdminAuthFilter` 统一鉴权 + no-store

## 设置

- [x] `fs_app_setting` + `RuntimeSettings`
- [x] 白名单 CRUD / 恢复默认 / 运行时生效
- [x] 不活跃天数运行时生效
- [x] 白名单外上传 415（公开、私享、管理员）

## 黑名单

- [x] `fs_blacklist` + 增删查
- [x] `IpBlacklistFilter` 拦截普通接口与 WS 握手
- [x] 拉黑关闭已有 WebSocket（1008）并标记离线
- [x] 前端全屏访问受限页

## 全量文件

- [x] 管理端分页列表（关键词/分类/范围/排序）
- [x] 管理员预览/下载（含私享）
- [x] 单个/批量删除
- [x] 管理员上传（`__admin__` 系统用户）

## 用户与监控

- [x] 管理端用户列表（在线/文件数/黑名单标记）
- [x] `/api/admin/monitor`（OSHI + 文件统计 + 部署配置 + 进程）
- [x] 运行状态窗口三页签 + 5 秒刷新
- [x] 控制中心管理快捷入口

## 测试

- [x] `AdminControllerTests` 7 个场景
- [x] 现有文件/私享测试改为 415
- [x] `UserControllerTests` 改为 15 天默认
- [x] `mvn test` 76 个测试全部通过
