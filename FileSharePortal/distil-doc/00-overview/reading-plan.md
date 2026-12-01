# 阅读计划与覆盖率

## 阅读策略

本次先通过 `repo-mapper.py` 全量扫描得到项目骨架，再人工阅读关键入口和业务实现文件。

优先级：

1. 入口与构建：`index.html`、`src/main.tsx`、`vite.config.ts`、`package.json`
2. 业务实现：`src/app/App.tsx`
3. 样式系统：`src/styles/index.css`、`tailwind.css`、`theme.css`、`fonts.css`
4. 辅助组件：`src/app/components/ui/*`、`src/app/components/figma/*`

## 已读文件

- `README.md`
- `package.json`
- `index.html`
- `vite.config.ts`
- `src/main.tsx`
- `src/app/App.tsx`
- `src/styles/index.css`
- `src/styles/tailwind.css`
- `src/styles/theme.css`
- `src/styles/fonts.css`
- `distil-doc/skeleton.md`

## 覆盖率判断

- 工程结构覆盖率：高。已扫描全部文件。
- 主业务逻辑覆盖率：高。所有业务逻辑集中在 `src/app/App.tsx`，已完整分段阅读。
- UI 基础组件覆盖率：中。已识别其为模板化组件库，未逐个深读每个 Radix wrapper，因为主页面未引用它们。
- 后端联动覆盖率：低。当前前端未接入 API，本文只能确认“没有联动代码”，无法从前端推导服务端真实协议。

## 置信度说明

- “当前无真实后端接口调用”：高置信度，基于全量文件列表和主实现阅读。
- “项目来自 Figma Make 原型”：高置信度，基于 `README.md`、`vite.config.ts` 注释与组件目录命名。
- “产品目标是无登录文件共享”：中高置信度，基于页面文案“无需登录，即可分享”和现有交互推断。
- “未来需要对接 FileShareServer”：中置信度，基于同级目录存在 `FileShareServer`，但本次用户要求只读 `FileSharePortal` 前端工程，本文未分析服务端。
