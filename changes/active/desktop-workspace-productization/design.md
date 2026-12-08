# 桌面工作台产品化 · Design

## 目录结构

```text
src/app/
├── App.tsx                 # 断点壳：<768 移动端，否则桌面端；监听黑名单事件
├── AccessBlocked.tsx       # 全屏访问受限页
├── lib/
│   ├── types.ts            # API/UI 类型
│   ├── format.ts           # 格式化、分类、转换、常量
│   ├── api.ts              # 普通用户 API + 黑名单事件
│   ├── chatSocket.ts       # WebSocket 重连/ping/sent ack
│   └── adminApi.ts         # 管理 API + token/sessionStorage + 媒体 Blob
├── desktop/
│   ├── DesktopApp.tsx      # 数据编排、角色、主题、通知、窗口与 Dock
│   ├── useWindowManager.ts # 窗口状态 reducer
│   ├── WindowFrame.tsx     # 窗口容器 + 无闪烁拖动
│   ├── CommandBar.tsx / Dock.tsx / ControlCenter.tsx / Notifications.tsx
│   ├── Finder.tsx          # 文件网格/列表/上传/批量/右键菜单
│   ├── Messages.tsx        # 会话、在线用户、WebSocket 消息
│   ├── QuickLook.tsx       # 真实预览（管理端媒体走 Blob）
│   ├── ActivityWindow.tsx  # 运行状态三页签
│   ├── SettingsWindow.tsx  # 文件策略/用户与访问/管理员安全
│   ├── AdminLoginOverlay.tsx
│   └── desktop.css         # 由设计稿迁入并收敛到 .sd-desktop
└── mobile/MobileApp.tsx    # 保留的原移动端实现
```

## 关键决策

### ADR-1 移动端原样保留

- 背景：旧 `App.tsx` 2733 行，移动端功能完整；整体重写风险高。
- 决策：把旧实现迁入 `mobile/MobileApp.tsx`，桌面端新建组件；API/类型/格式化抽到 `lib` 共享。
- 影响：移动端零视觉回归；桌面与移动各有一套状态编排，后续可再合并。

### ADR-2 CSS 作用域

- 设计稿 CSS 含 `html/body/button/input` 全局规则与 `body.dark`。
- 决策：全部收敛到 `.sd-desktop`；token 从 `:root` 移到 `.sd-desktop`，`body.dark` → `.sd-desktop.dark`。
- 影响：Tailwind/移动端样式不被污染；桌面组件统一使用设计 token。

### ADR-3 窗口拖动

- 旧实现每帧写 `left/top`，并在拖动结束时移除 `.dragging` 导致 `windowIn` 入场动画重播。
- 决策：拖动使用 `transform: translate3d` + rAF；拖动开始时内联 `animation:none` 并保持到窗口关闭；关闭时清空内联动画。
- 影响：位移合成层更平滑；松手不闪烁；重新打开仍有入场动画。

### ADR-4 管理端媒体

- 管理接口需要 `X-Admin-Token`，`<img>/<iframe>` 无法带自定义 Header。
- 决策：管理端图片/视频/PDF/文档预览与下载走 `fetch` + Blob/ObjectURL；Finder 管理视图不直接使用 `<img src>` 缩略图。
- 影响：不把 token 暴露在 URL；预览与下载仍受服务端鉴权。

## 数据流

- `useDesktopData`：公开文件、用户、当前用户、心跳、上传任务、5 秒轮询。
- `Messages`：会话摘要 5 秒轮询 + WebSocket 实时事件；发送失败回退 HTTP。
- `DesktopApp`：管理员 token 恢复、管理员文件、管理员上传/删除、角色门控。
- `App`：监听 `fileshare:blocked`，渲染全屏受限页。

## 样式与交互

- 设计 token：`--window` / `--content` / `--sidebar` 等透明层 + 46px backdrop blur。
- 窗口控件：自定义胶囊 `× / − / ⤢`，非 macOS 红黄绿圆点。
- Dock 运行指示为图标上方短条；点击打开/恢复窗口。
- 管理端设置与运行状态复用设计稿的 `.settings-*` / `.am-*` 类。
