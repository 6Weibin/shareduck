# 实现级业务逻辑

## 状态模型

`App` 维护以下状态：

| state | 类型 | 作用 |
| --- | --- | --- |
| `search` | `string` | 搜索关键字 |
| `category` | `Category` | 当前分类筛选 |
| `files` | `SharedFile[]` | 当前文件列表，初始值为 `MOCK_FILES` |
| `uploadTasks` | `UploadTask[]` | 当前上传任务 |
| `collapsed` | `boolean` | 桌面端右侧面板是否折叠 |
| `showUsers` | `boolean` | 移动端用户弹层是否展示 |
| `previewFile` | `SharedFile \| null` | 当前预览文件 |
| `isFileDragging` | `boolean` | 桌面端文件卡片是否正在拖拽 |
| `batchFiles` | `SharedFile[]` | 批量下载队列 |

引用对象：

| ref | 作用 |
| --- | --- |
| `draggedFileRef` | 保存当前桌面端拖拽的文件 |
| `collapsedInputRef` | 桌面折叠态上传 input |
| `mobileInputRef` | 移动端上传 input |

## 文件筛选逻辑

筛选在每次渲染中由 `files.filter` 计算：

1. 分类匹配：`category === "all"` 或文件 `type` 等于当前分类。
2. 搜索匹配：文件名或上传者包含搜索关键字，大小写不敏感。
3. 两者同时满足才进入 `filtered`。

计数 `counts` 只基于全量 `files`，不受搜索关键字影响。因此搜索后分类标签上的数字仍是总数，不是搜索结果内数量。

## 文件类型推断

`guessCategory(name)` 根据扩展名分类：

| 分类 | 扩展名 |
| --- | --- |
| 图片 | `png`、`jpg`、`jpeg`、`gif`、`webp`、`svg` |
| 文档 | `pdf`、`doc`、`docx`、`txt`、`md`、`xls`、`xlsx`、`ppt`、`pptx` |
| 视频 | `mp4`、`mov`、`avi`、`mkv`、`webm` |
| 压缩包 | `zip`、`tar`、`gz`、`rar`、`7z`、`bz2` |
| 其他 | 以上均不匹配 |

注意：`tar.gz` 只取最后一段扩展名 `gz`，仍可归入压缩包。

## 上传链路

入口：

- `RightPanelExpanded.handleFiles`
- `handleUploadFiles`
- 上传 input 的 `onChange`
- 拖拽上传区的 `onDrop`

流程：

1. 把 `FileList` 转为 `UploadTask[]`。
2. 每个任务生成随机 id，进度为 0，状态为 `uploading`。
3. `handleUpload` 将任务追加到 `uploadTasks`。
4. 每个任务启动一个 `setInterval`，每 140ms 随机增加 8 到 28 左右进度。
5. 进度小于 100 时更新任务进度。
6. 进度达到 100 时清除 interval，更新任务为 `done`。
7. 根据文件名推断分类，取类型颜色。
8. 新建 `SharedFile` 插入 `files` 顶部。
9. 2.5 秒后从 `uploadTasks` 移除完成任务。

分支与限制：

- 空文件列表直接返回。
- 上传没有失败分支。
- 没有取消上传。
- 没有真实网络请求。
- 没有保存真实 `File` 对象或 blob URL。
- 新上传图片/视频没有 `previewUrl`，因此不会进入预览缩略图逻辑。

## 下载链路

单文件下载：

- 桌面端卡片 hover 下载按钮：`alert("下载：文件名")`
- 移动端下载按钮：`alert("下载：文件名")`
- 预览弹窗下载按钮：`alert("下载：文件名")`

批量下载：

1. 用户把文件加入 `batchFiles`。
2. 点击“全部下载”或“批量下载”。
3. 弹出包含文件数量和文件名的 `alert`。
4. 清空 `batchFiles`。

限制：

- 没有真实下载 URL。
- 没有压缩打包。
- 没有并发下载。
- 没有更新 `downloads` 计数。

## 预览链路

触发条件：

- 文件类型为 `images` 或 `videos`。
- 文件存在 `previewUrl`。

桌面端：

- 可预览文件显示缩略图区域。
- 点击缩略图设置 `previewFile`。

移动端：

- 可预览文件的图标/缩略图区域可点击。
- 点击设置 `previewFile`。

弹窗行为：

- `PreviewModal` 根据类型渲染 `img` 或 `video`。
- Escape 关闭。
- 点击遮罩关闭。
- 点击内容区域阻止冒泡。

## 批量队列逻辑

桌面端拖拽：

1. `DesktopFileCard` 设置 `draggable`。
2. `onDragStart` 把文件 id 写入 `dataTransfer`，并把完整文件对象保存到 `draggedFileRef`。
3. `FloatingBatchZone` 监听 `dragenter`、`dragover`、`dragleave`、`drop`。
4. `drop` 时从 `draggedFileRef.current` 取文件并加入队列。
5. 加入时会按 id 去重。

移动端选择：

1. `MobileFileRow` 的加号按钮调用 `toggleBatch`。
2. 如果文件已在队列中则移除，否则追加。
3. 队列非空时显示 `MobileBatchBar`。

## 响应式逻辑

`useIsMobile` 判断 `window.innerWidth < 768`。

- 移动端直接返回移动布局。
- 非移动端返回桌面布局。
- resize 事件会实时更新布局分支。

注意：

- 响应式判断写在 JS 中，不完全依赖 CSS media query。
- SSR 场景下初始值对 `window` 做了保护，但该工程本身是纯客户端 Vite 应用。

## 异常与边界处理

已处理：

- 空文件选择直接返回。
- 搜索无结果展示空态。
- 预览弹窗支持 Esc/遮罩关闭。
- 拖拽计数器避免 `dragleave` 在子元素间闪烁。
- 批量加入按 id 去重。

未处理：

- 上传失败、网络错误、文件过大、类型禁用。
- 图片加载失败、视频加载失败。
- 外部字体加载失败。
- `setInterval` 在组件卸载时的统一清理。
- alert 阻塞式交互的产品化替代。
