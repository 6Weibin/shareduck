# 核心流程图

## 应用启动流程

```mermaid
sequenceDiagram
  participant Browser as Browser
  participant HTML as index.html
  participant Main as main.tsx
  participant App as App.tsx

  Browser->>HTML: 加载页面
  HTML->>Main: 执行 /src/main.tsx
  Main->>App: createRoot(...).render(<App />)
  App->>App: 初始化 mock 文件、用户和状态
  App->>Browser: 根据窗口宽度渲染桌面端或移动端
```

## 搜索与分类流程

```mermaid
flowchart TD
  A["用户输入搜索词或点击分类"] --> B["更新 search/category state"]
  B --> C["重新渲染 App"]
  C --> D["遍历 files"]
  D --> E{"分类匹配?"}
  E -- 否 --> X["排除"]
  E -- 是 --> F{"文件名或上传者包含搜索词?"}
  F -- 否 --> X
  F -- 是 --> G["进入 filtered"]
  G --> H["渲染文件网格/列表"]
```

## 上传流程

```mermaid
flowchart TD
  A["用户选择或拖拽本地文件"] --> B{"FileList 是否为空?"}
  B -- 是 --> C["结束"]
  B -- 否 --> D["生成 UploadTask"]
  D --> E["追加到 uploadTasks"]
  E --> F["启动 setInterval 模拟进度"]
  F --> G{"progress >= 100?"}
  G -- 否 --> H["更新任务 progress"]
  H --> F
  G -- 是 --> I["任务状态改为 done"]
  I --> J["guessCategory 推断文件类型"]
  J --> K["新 SharedFile 插入 files 顶部"]
  K --> L["2.5 秒后移除 uploadTask"]
```

## 桌面端批量下载流程

```mermaid
flowchart TD
  A["拖拽文件卡片"] --> B["DesktopFileCard.onDragStart"]
  B --> C["draggedFileRef = 当前文件"]
  C --> D["显示 FloatingBatchZone"]
  D --> E["拖入批量下载区并 drop"]
  E --> F{"队列中是否已有该 id?"}
  F -- 是 --> G["不重复加入"]
  F -- 否 --> H["追加到 batchFiles"]
  H --> I["显示文件数量和总大小"]
  I --> J["点击全部下载"]
  J --> K["alert 文件清单"]
  K --> L["清空 batchFiles"]
```

## 移动端批量下载流程

```mermaid
flowchart TD
  A["点击文件行加号"] --> B{"文件是否已选中?"}
  B -- 是 --> C["从 batchFiles 移除"]
  B -- 否 --> D["追加到 batchFiles"]
  C --> E{"batchFiles 是否为空?"}
  D --> E
  E -- 是 --> F["隐藏 MobileBatchBar"]
  E -- 否 --> G["显示 MobileBatchBar"]
  G --> H["点击批量下载"]
  H --> I["alert 文件清单"]
  I --> J["清空 batchFiles"]
```

## 预览流程

```mermaid
flowchart TD
  A["点击图片/视频缩略图"] --> B{"type 是 images/videos 且有 previewUrl?"}
  B -- 否 --> C["不打开预览"]
  B -- 是 --> D["setPreviewFile(file)"]
  D --> E["渲染 PreviewModal"]
  E --> F{"文件类型"}
  F -- images --> G["img object-contain 展示"]
  F -- videos --> H["video controls autoplay 展示"]
  G --> I["Esc/遮罩/关闭按钮关闭"]
  H --> I
  I --> J["setPreviewFile(null)"]
```

## 桌面布局结构

```mermaid
flowchart LR
  A["App Desktop"] --> B["主内容卡片"]
  A --> C["右侧面板"]
  B --> B1["顶部品牌与在线人数"]
  B --> B2["搜索和分类"]
  B --> B3["文件网格"]
  B --> B4["底部统计"]
  B --> B5["批量下载悬浮区"]
  C --> C1["展开：在线用户 + 上传区"]
  C --> C2["折叠：头像栏 + 上传按钮"]
```

## 移动布局结构

```mermaid
flowchart TD
  A["App Mobile"] --> B["顶部品牌/在线用户按钮"]
  B --> C["搜索和分类"]
  C --> D["文件列表"]
  D --> E["批量下载底部条"]
  D --> F["上传浮动按钮"]
  B --> G["在线用户底部弹层"]
  D --> H["预览弹窗"]
```
