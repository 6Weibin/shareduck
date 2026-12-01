# 现状评估与后续建议

## 工程现状

当前 `FileSharePortal` 更像高保真前端原型，而不是生产工程：

- 视觉和交互完成度较高。
- 单文件集中实现，便于原型演示。
- mock 数据覆盖图片、文档、视频、压缩包、其他类型。
- 桌面和移动布局均有独立体验。
- 真实业务基础设施缺失：API、鉴权、上传、下载、持久化、错误处理、测试。

## 技术优点

- Vite + React 工程启动成本低。
- `SharedFile`、`OnlineUser`、`UploadTask` 类型清晰。
- 主要功能链路在一个文件内，原型阅读成本低。
- 批量下载在桌面端和移动端采用不同交互，符合设备差异。
- 预览弹窗、拖拽区、上传进度等交互细节完整。

## 技术问题

### 业务与 UI 过度集中

`App.tsx` 同时承担：

- 数据模型
- mock 数据
- 工具函数
- 状态管理
- 所有组件定义
- 全部页面布局
- 上传/下载/预览/批量逻辑

后续接入真实服务端时，建议拆分。

### 缺少 API 层

当前没有：

- `api/files.ts`
- `api/users.ts`
- HTTP client
- 错误码处理
- 接口类型契约

这会导致后续对接服务端时改动集中冲击 `App.tsx`。

### 上传下载均为模拟

上传使用 `setInterval` 随机推进进度，下载使用 `alert`。它们不能代表真实网络行为。

真实文件共享系统至少需要：

- 上传接口
- 上传进度来自 XHR/fetch stream 或 SDK
- 上传取消
- 文件 URL 或对象存储 key
- 下载鉴权
- 批量打包下载或多文件下载策略

### 新上传文件不可预览

完成上传后插入的新文件没有 `previewUrl`。即使文件类型是图片/视频，也不会显示缩略图或支持预览。

原型内可用 `URL.createObjectURL(file)` 改善；生产内应使用服务端返回的可访问预览 URL。

### 依赖偏重

`package.json` 包含大量 UI 和功能依赖，但当前主页面主要只依赖 React、Tailwind 和 lucide-react。

### 测试缺失

仓库未发现真实测试文件。建议至少补：

- `guessCategory` 单元测试
- 筛选逻辑测试
- 上传任务状态流转测试
- 批量选择去重测试
- 关键渲染与交互测试

## 建议重构方向

### 第一阶段：结构拆分

建议拆为：

```text
src/
├── app/
│   └── App.tsx
├── features/
│   └── file-share/
│       ├── components/
│       ├── hooks/
│       ├── model.ts
│       ├── mock.ts
│       ├── utils.ts
│       └── api.ts
└── styles/
```

可优先拆：

- `model.ts`：`Category`、`SharedFile`、`OnlineUser`、`UploadTask`
- `mock.ts`：`MOCK_FILES`、`MOCK_USERS`
- `utils.ts`：`formatBytes`、`formatRel`、`guessCategory`
- `hooks/useIsMobile.ts`
- `components/PreviewModal.tsx`
- `components/DesktopFileCard.tsx`
- `components/MobileFileRow.tsx`
- `components/BatchZone.tsx`
- `components/RightPanel.tsx`

### 第二阶段：接入服务端

建议抽象接口：

| 能力 | 建议接口 |
| --- | --- |
| 查询文件 | `GET /files?category=&keyword=` |
| 上传文件 | `POST /files` |
| 查询上传任务/进度 | 视后端能力选择轮询、SSE 或 WebSocket |
| 下载文件 | `GET /files/{id}/download` |
| 批量下载 | `POST /files/batch-download` |
| 查询在线用户 | `GET /users/online` 或 WebSocket |

### 第三阶段：产品化补齐

建议补齐：

- 文件删除、重命名、复制链接。
- 下载次数真实统计。
- 图片/视频预览失败状态。
- 文档预览策略。
- 上传失败、重试、取消。
- 文件大小限制和类型限制。
- 空间容量与上传者权限。
- 用户登录或匿名用户标识。
- toast 替代 alert。
- 可访问性：按钮 aria-label、键盘焦点、弹窗焦点管理。

## 后续开发优先级

1. 拆分 `App.tsx`，建立模型、工具、组件和 API 边界。
2. 与 `FileShareServer` 对齐接口契约。
3. 用真实 API 替换 mock 文件列表和上传下载。
4. 将上传进度、失败、取消、重试做成真实状态机。
5. 将 alert 替换为 toast 或下载行为。
6. 增加关键逻辑测试。

## 一句话结论

`FileSharePortal` 当前是一个完成度较高的文件共享前端交互原型，适合演示产品方向和主要用户体验；要进入真实业务使用，需要优先补 API 层、真实上传下载、服务端数据同步、错误处理和测试。
