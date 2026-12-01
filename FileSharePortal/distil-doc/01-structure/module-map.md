# 模块结构与职责

## 目录结构

```text
FileSharePortal/
├── index.html
├── package.json
├── vite.config.ts
├── src/
│   ├── main.tsx
│   ├── app/
│   │   ├── App.tsx
│   │   └── components/
│   │       ├── figma/
│   │       └── ui/
│   └── styles/
│       ├── index.css
│       ├── fonts.css
│       ├── tailwind.css
│       └── theme.css
└── distil-doc/
```

## 核心模块职责

| 模块 | 职责 | 当前状态 |
| --- | --- | --- |
| `src/main.tsx` | React 应用挂载入口 | 极简入口 |
| `src/app/App.tsx` | 文件共享门户完整页面、状态和交互 | 核心业务全部集中于此 |
| `src/styles/index.css` | 聚合字体、Tailwind 和主题 CSS | 全局样式入口 |
| `src/styles/theme.css` | CSS 变量、Tailwind token、基础元素样式 | 已定义亮色和暗色 token，但页面主要使用硬编码颜色 |
| `src/styles/fonts.css` | Google Fonts 引入 | 依赖外部字体资源 |
| `src/app/components/ui/*` | shadcn/Radix 风格基础组件 | 当前主页面未使用 |
| `vite.config.ts` | Vite 配置、Tailwind/React 插件、Figma asset resolver、`@` alias | 原型工程配置 |

## App 内部组件拆分

`App.tsx` 内部定义了多个局部组件：

| 组件/函数 | 类型 | 职责 |
| --- | --- | --- |
| `formatBytes` | helper | 将字节数格式化为 B/KB/MB/GB |
| `formatRel` | helper | 将日期格式化为“秒前/分钟前/小时前/天前” |
| `guessCategory` | helper | 根据文件扩展名判断分类 |
| `useIsMobile` | hook | 根据 `window.innerWidth < 768` 判断移动端 |
| `FileIcon` | display | 按文件类型渲染图标容器 |
| `PreviewModal` | modal | 图片/视频预览与关闭、下载提示 |
| `DesktopFileCard` | desktop | 桌面端文件卡片、缩略图、拖拽、下载按钮 |
| `MobileFileRow` | mobile | 移动端文件行、批量选择、下载按钮 |
| `FloatingBatchZone` | desktop | 桌面端拖拽式批量下载区 |
| `MobileBatchBar` | mobile | 移动端底部批量下载操作条 |
| `MobileUsersSheet` | mobile | 移动端在线用户底部弹层 |
| `RightPanelExpanded` | desktop | 桌面端右侧在线用户和上传面板 |
| `RightPanelCollapsed` | desktop | 桌面端折叠用户栏和上传按钮 |
| `App` | root | 应用状态、过滤逻辑、上传模拟、响应式分支 |

## 模块关系图

```mermaid
flowchart LR
  subgraph Build["构建层"]
    Vite["vite.config.ts"]
    Pkg["package.json"]
  end

  subgraph Entry["入口层"]
    HTML["index.html"]
    Main["src/main.tsx"]
  end

  subgraph AppLayer["应用层"]
    App["App.tsx"]
    Mock["MOCK_FILES / MOCK_USERS"]
    Helpers["formatBytes / formatRel / guessCategory"]
    State["React state"]
  end

  subgraph UI["界面组件"]
    Desktop["DesktopFileCard / RightPanel / FloatingBatchZone"]
    Mobile["MobileFileRow / MobileBatchBar / MobileUsersSheet"]
    Preview["PreviewModal"]
  end

  subgraph Styles["样式层"]
    CSS["styles/*.css"]
    Tailwind["Tailwind utilities"]
  end

  HTML --> Main --> App
  Vite --> Main
  Pkg --> Vite
  App --> Mock
  App --> Helpers
  App --> State
  App --> Desktop
  App --> Mobile
  App --> Preview
  App --> CSS
  CSS --> Tailwind
```
