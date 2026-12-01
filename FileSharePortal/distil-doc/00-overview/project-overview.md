# 项目总览

## 项目定位

`FileSharePortal` 是“文件共享系统”的前端门户工程。它面向轻量文件共享场景，目标体验是：用户无需登录即可查看共享文件、按类型筛选、搜索文件或上传者、上传本地文件、预览图片/视频，并把多个文件加入批量下载队列。

从代码确认，当前项目是一个前端原型/静态交互实现，而不是完整可上线的文件共享前端。它没有调用 `FileShareServer`，也没有封装 API 层。

## 技术栈

- 构建工具：Vite 6
- 前端框架：React 18
- 语言：TypeScript
- 样式：Tailwind CSS 4 + CSS 变量主题
- 图标：lucide-react
- UI 组件依赖：Radix UI、shadcn 风格组件、MUI 等
- 交互能力：HTML5 Drag and Drop、文件选择 input、响应式布局、图片/video 原生预览

## 入口方式

```mermaid
flowchart TD
  A["index.html"] --> B["src/main.tsx"]
  B --> C["src/app/App.tsx"]
  C --> D["桌面端布局"]
  C --> E["移动端布局"]
```

入口文件：

- `index.html`：提供 `#root` 容器，标题为“文件共享系统”。
- `src/main.tsx`：创建 React root，渲染 `App`。
- `src/app/App.tsx`：承载全部业务模型、mock 数据、交互状态、页面组件和主渲染逻辑。

## 当前功能边界

已实现：

- 文件卡片/列表展示
- 文件类型分类：全部、图片、文档、视频、压缩包、其他
- 按文件名或上传者搜索
- 文件数量和总容量统计
- 图片和视频预览弹窗
- 单文件下载提示
- 批量下载队列
- 桌面端拖拽文件到批量下载区
- 移动端添加/取消批量选择
- 模拟上传进度
- 上传完成后把文件插入列表顶部
- 在线用户列表、活跃/空闲状态展示
- 桌面端右侧用户/上传面板可折叠
- 移动端用户底部弹层

未实现：

- 登录、鉴权、权限控制
- 真实文件上传到服务器
- 真实下载或批量打包下载
- 文件删除、重命名、分享链接、权限范围、过期时间
- 服务端文件列表查询
- 在线用户实时同步
- 错误处理、重试、断点续传、上传取消
- 国际化、可访问性系统性处理
- 自动化测试

## 代码组织

工程主体很小，业务代码集中度高：

- `src/app/App.tsx`：核心业务与 UI 实现。
- `src/main.tsx`：React 挂载入口。
- `src/styles/*`：全局样式、Tailwind 导入、主题变量、字体。
- `src/app/components/ui/*`：shadcn/Radix 风格基础 UI 组件库，当前主页面未实际复用这些组件。
- `src/app/components/figma/ImageWithFallback.tsx`：Figma 导出辅助组件，当前未被主页面引用。
- `vite.config.ts`：Vite、React、Tailwind 插件和 `@` alias 配置。

## 当前分析模式

本次采用 `deep` 模式，但由于项目业务代码集中在单个 App 文件，深挖对象主要是 `App.tsx` 内部的状态模型、组件拆分、事件处理和核心用户链路。
