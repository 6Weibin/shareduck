# 外部依赖说明

## 运行时关键依赖

| 依赖 | 用途 | 当前使用情况 |
| --- | --- | --- |
| `react` / `react-dom` | React 渲染和状态管理 | 实际使用 |
| `lucide-react` | 图标库 | 实际大量使用 |
| `tailwindcss` / `@tailwindcss/vite` | Tailwind CSS 4 集成 | 实际使用 |
| `@vitejs/plugin-react` | Vite React 插件 | 实际使用 |
| `@radix-ui/*` | headless UI primitives | 组件库文件中使用，主页面基本未直接使用 |
| `class-variance-authority`、`clsx`、`tailwind-merge` | shadcn 风格 class 组合 | UI 组件库中使用 |
| `sonner`、`recharts`、`react-hook-form` 等 | 通用 UI/表单/图表能力 | 当前主业务页面未用到 |
| `@mui/material`、`@mui/icons-material` | MUI 组件与图标 | 当前主业务页面未用到 |

## 构建配置依赖关系

`vite.config.ts` 启用了：

- `react()`：支持 React JSX/TSX。
- `tailwindcss()`：支持 Tailwind CSS 4。
- 自定义 `figmaAssetResolver()`：把 `figma:asset/<filename>` 解析到 `src/assets/<filename>`。当前仓库未发现实际 `src/assets` 文件和主页面引用。
- `@` alias：指向 `src`。
- `assetsInclude`：允许 `.svg`、`.csv` 作为静态资源导入。

## 风险与清理空间

当前依赖明显大于实际使用范围，符合 Figma Make/shadcn 模板工程特征。若要进入生产化，可考虑：

- 清理未使用的 MUI、图表、表单、轮播、日期等依赖。
- 将 `App.tsx` 中硬编码样式逐步迁移到设计 token 或组件系统。
- 如果主页面改用 `src/app/components/ui/*`，再保留对应 Radix 组件；否则可精简。
