# 桌面工作台产品化 · Tasks

## Phase 1 桌面壳 + 文件主链路

- [x] 旧 `App.tsx` 迁入 `mobile/MobileApp.tsx`，新增断点壳 `App.tsx`
- [x] 抽取 `lib/types.ts`、`lib/format.ts`、`lib/api.ts`
- [x] 设计稿 CSS 迁入 `desktop/desktop.css` 并收敛到 `.sd-desktop`
- [x] `useWindowManager` + `WindowFrame`（拖动/最小化/最大化/层级/无闪烁）
- [x] CommandBar、Dock、ControlCenter、Notifications、About
- [x] Finder：网格/列表、分类、搜索、上传 Sheet、真实进度、预览、下载、删除、批量下载
- [x] QuickLook 真实预览
- [x] 构建通过，浏览器验证

## Phase 2 用户 + 私享消息

- [x] `ChatSocket`（重连、ping、sent ack、1008 黑名单停止）
- [x] 会话列表、搜索、在线用户、开始新会话
- [x] 文本/文件/图片消息、上传进度、下载/预览/删除
- [x] 未读/已读、Dock 角标、通知横幅、自动滚动
- [x] 当前用户备注编辑
- [x] 双 IP 客户端实时收发验证

## Phase 3 管理员

- [x] 桌面身份菜单管理员登录 + sessionStorage token 恢复
- [x] Finder 管理员视图（公开+私享、锁标识、任意删除、管理员上传）
- [x] 管理工作台：文件策略、用户与访问、管理员安全
- [x] 白名单保存/恢复默认即时生效
- [x] 用户列表、拉黑/移出、黑名单校验
- [x] 全屏访问受限页 + WebSocket 1008 阻断

## Phase 4 运行状态

- [x] 概览：CPU/内存/磁盘/网络 + 30 点曲线
- [x] 存储：总量、公私分布、分类、到期统计
- [x] 服务：系统信息、部署配置、进程 Top 8
- [x] 5 秒刷新、1 秒服务端缓存、不落库

## Phase 5 收尾

- [x] 深浅色持久化
- [x] 移动端回归
- [x] 一体化打包
- [x] 黑白名单/会话过期/401 处理
- [ ] README 与变更文档（本次）
