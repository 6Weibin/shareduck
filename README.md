# ShareDuck · 内网文件共享系统

一套**免登录、基于访问 IP 识别身份**的开放式文件共享系统：同事在内网打开页面即可上传、预览、下载文件，也可以向在线用户点对点发送文件。前后端一体化打包为单个 Spring Boot jar，一个端口同时提供前端页面与后端 API。

- 后端：`FileShareServer`（Spring Boot 2.7 + H2）
- 前端：`FileSharePortal`（React + Vite + Tailwind CSS）
- 一体化构建：`mvn package -Pwith-frontend` 产出可直接部署的单 jar

---

## 一、功能特性

### 1. 公开共享（所有人可见）

- 拖拽或点击上传，支持多文件
- 分类筛选（全部 / 图片 / 文档 / 视频 / 压缩包 / 其他）+ 文件名与上传者搜索
- 桌面端「文件卡片」与移动端「文件列表」两套视图
- 拖拽文件到「搓堆区」收集，一键打包为 zip 批量下载
- 在线预览：图片、视频、PDF 原生查看；Markdown 渲染标题/列表/表格/代码；TXT 纯文本；Word/Excel/PPT 提取内容展示
- 上传者可删除自己上传的文件（他人文件不可删）

### 2. 聊天（点对点私享）

- 右侧在线用户面板，**双击用户**即打开聊天窗口（移动端单击打开）
- 通过 WebSocket 长连接实时收发文本与文件消息，发送方等待 `sent` 回执，接收方即时收到推送
- 支持纯文本消息：Enter 发送、Shift+Enter 换行，文本与文件消息在同一时间线展示
- 图片消息直接在气泡中显示缩略图，点击缩略图查看原图；文档消息可点击「预览」查看 Markdown/Word/Excel/PPT/PDF/TXT；发送方可撤回自己发出的文件
- 未读数角标（文件与文本合计）与「已读」回执；新消息通过浮层提示
- 断线自动重连，重连或打开会话时从数据库补拉历史消息
- 私享文件与文本消息使用独立保留期限（默认 15 天），到期自动清理

### 3. 用户与在线状态

- 无注册、无登录：客户端 IP 作为用户唯一标识，首次访问自动建档
- 支持为任意用户设置备注名（最长 30 字符），显示名优先取备注名
- 前端每 30 秒心跳一次，每 5 秒刷新文件与在线用户列表
- 后端按 `online-timeout-seconds`（默认 300 秒）判定在线 / 离线
- 用户列表自动移除离线超过 `offline-removal-days`（默认 5 天）的用户；同一 IP 再次访问会重新出现

### 4. 保留与自动清理

- 上传时即写入过期时间：公开文件默认 7200 分钟（5 天），指定共享文件默认 21600 分钟（15 天）
- 文本消息按同一指定共享保留期（默认 15 天）自动清理
- 后端每 60 秒扫描一次，单批次每类最多清理 100 条，实体文件与数据库记录一并删除
- 历史数据中过期时间为空的记录，按上传时间 + 对应保留期限兜底判断

### 5. 一体化部署

- 前端构建产物内嵌到 jar 的 `static` 目录，访问 `/` 即前端页面
- 前端路由刷新由 `SpaForwardFilter` 回退到 `index.html`；`/api/**`、`/actuator/**` 与带扩展名的静态资源不做回退
- 静态资源文件名带内容哈希，可安全启用长缓存

---

## 二、技术栈

| 层次 | 技术选型 |
|---|---|
| 前端框架 | React 18.3.1 + TypeScript |
| 前端构建 | Vite 6.3.5，`@vitejs/plugin-react` |
| 样式与组件 | Tailwind CSS 4.1.12、Radix UI（shadcn/ui 风格组件）、MUI 7.3.5、lucide-react |
| 前端交互 | react-router 7、react-dnd 16（拖拽）、motion（动画）、sonner（提示）、原生 WebSocket |
| 后端框架 | Spring Boot 2.7.18（Web / WebSocket / Validation / JDBC / Actuator），编译目标 Java 8 |
| 文档预览 | CommonMark 0.21（Markdown）、Apache POI 5.2（Word/Excel/PPT 内容提取）、浏览器原生 PDF 查看 |
| 数据库 | H2 文件库，`MODE=MySQL`，随应用启动执行 `schema.sql` |
| 构建工具 | Maven；一体化构建使用 `frontend-maven-plugin` 1.15.0（内置 Node v20.19.0） |
| 运行环境 | JDK 8 及以上（已在 JDK 17 验证） |

---

## 三、目录结构

```text
FileShare/
├── FileSharePortal/                # 前端工程
│   ├── src/app/App.tsx             # 主界面与业务逻辑（上传、预览、批量下载、私享会话等）
│   ├── src/app/components/         # UI 组件（shadcn/ui 风格）
│   ├── distil-doc/                 # 项目结构、业务流程、依赖与评估文档
│   ├── index.html
│   ├── vite.config.ts              # 别名 @ → src，figma 资源解析插件
│   ├── package.json
│   └── guidelines/                 # 设计规范
├── FileShareServer/                # 后端工程
│   ├── src/main/java/com/fileshare/server/
│   │   ├── file/                   # 公开文件：控制器、服务、仓储、存储、保留清理
│   │   ├── private_share/          # 指定共享：文件/文本消息控制器、服务、仓储
│   │   ├── chat/                   # WebSocket：握手识别、会话注册、实时推送
│   │   ├── user/                   # IP 用户：识别、心跳、在线列表、备注、离线移除
│   │   ├── web/SpaForwardFilter    # SPA 路由回退
│   │   └── HealthController        # 健康检查
│   ├── src/main/resources/
│   │   ├── application.yml         # 全部可调参数
│   │   └── schema.sql              # 四张表与索引
│   ├── src/test/java/              # 控制器、配置、清理、IP 解析等测试
│   └── pom.xml                     # 含 with-frontend 一体化构建 profile
├── changes/active/                 # 八个已交付变更的提案 / 设计 / 规格 / 任务
├── deploy/file-share-server/       # 单机部署脚本与说明
└── README.md
```

---

## 四、快速开始

### 环境要求

- JDK 8+（推荐 8 或 17）、Maven 3.6+
- 仅在**单独构建前端**时需要 Node.js 20（一体化构建由 Maven 插件自动下载 Node，无需本机安装）

### 方式一：一体化构建（推荐）

```bash
cd FileShareServer
mvn package -Pwith-frontend
java -jar target/file-share-server-0.0.1-SNAPSHOT.jar
```

打开 `http://127.0.0.1:8080/` 即为前端页面，接口同样在该端口。

`with-frontend` profile 会进入 `../FileSharePortal` 安装依赖并执行 `vite build`，然后把 `dist` 复制进 jar 的 `static/`。普通 `mvn package` 不构建前端，只产出后端 jar。

### 方式二：后端单独运行（开发后端时）

```bash
cd FileShareServer
mvn spring-boot:run
curl http://127.0.0.1:8080/api/health   # {"status":"UP"}
```

### 方式三：前端单独运行（开发前端时）

```bash
cd FileSharePortal
npm install
npm run dev            # Vite 默认 5173 端口
```

⚠️ 前端以相对路径调用 `/api/**`，且当前 `vite.config.ts` **未配置 dev 代理**。因此仅启动 Vite 时接口请求无法到达后端，需自行补充 `server.proxy`，或改用「一体化构建」在后端端口访问。

### 方式四：单机部署

发布包结构（与 `deploy/file-share-server/bin` 脚本约定一致）：

```text
file-share-server-deploy/
├── bin/{start.sh,stop.sh,status.sh}
├── config/application.yml     # 外置配置，优先级高于 jar 内配置
├── data/{fileshare.mv.db,uploads/}
├── logs/file-share-server.log
└── file-share-server.jar
```

```bash
cd file-share-server-deploy
bin/start.sh     # 以 --spring.config.additional-location=file:config/application.yml 启动
bin/status.sh
bin/stop.sh
```

升级建议：先 `bin/stop.sh`，备份 `data/` 后替换 jar 再启动。

---

## 五、配置说明

配置文件：`FileShareServer/src/main/resources/application.yml`（部署时被 `config/application.yml` 覆盖）。

| 配置项 | 默认值 | 说明 |
|---|---|---|
| `server.port` | `8080` | 服务端口，前后端共用 |
| `spring.servlet.multipart.max-file-size` | `${fileshare.file.max-size}` | 单请求文件上限 |
| `spring.datasource.url` | `jdbc:h2:file:./data/fileshare;MODE=MySQL;DATABASE_TO_UPPER=false` | H2 数据文件位置 |
| `fileshare.user.trust-proxy-headers` | `false` | 是否信任 `X-Forwarded-For` / `X-Real-IP` |
| `fileshare.user.online-timeout-seconds` | `300` | 心跳超时即判离线 |
| `fileshare.user.offline-removal-days` | `5` | 离线超过该天数的用户从用户列表移除 |
| `fileshare.file.storage-dir` | `./data/uploads` | 实体文件目录 |
| `fileshare.file.max-size` | `2GB` | 单文件大小上限 |
| `fileshare.file.public-retention-minutes` | `7200` | 公开文件保留分钟数（5 天） |
| `fileshare.file.private-retention-minutes` | `21600` | 指定共享文件与文本消息保留分钟数（15 天） |
| `fileshare.file.cleanup-interval-ms` | `60000` | 清理任务间隔 |
| `fileshare.file.cleanup-batch-size` | `100` | 单轮每类最大清理条数 |
| `fileshare.file.allowed-extensions` | 见下 | 上传白名单 |
| `fileshare.preview.office-max-bytes` | `20971520` | Office 文档在线预览大小上限（20 MB） |
| `fileshare.preview.office-max-rows` | `1000` | Word 段落 / Excel 行最大展示数量 |
| `fileshare.preview.office-max-columns` | `50` | Excel 最大展示列数 |
| `fileshare.preview.office-max-slides` | `100` | PPT 最大展示页数 |
| `fileshare.preview.text-max-bytes` | `5242880` | Markdown / TXT 预览大小上限（5 MB） |
| `management.endpoints.web.exposure.include` | `health,info` | 暴露的 Actuator 端点 |

**默认上传白名单**：`png`、`jpg`、`jpeg`、`gif`、`webp`、`svg`、`pdf`、`doc`、`docx`、`txt`、`md`、`xls`、`xlsx`、`ppt`、`pptx`、`mp4`、`mov`、`avi`、`mkv`、`webm`、`zip`、`tar`、`gz`、`rar`、`7z`、`bz2`、`json`

> 部署在 Nginx 等七层反向代理之后时，需将 `trust-proxy-headers` 置为 `true`，否则所有用户会被识别为代理 IP，导致身份、在线状态与私享全部错乱。

---

## 六、上传与文件处理规则

| 规则 | 行为 |
|---|---|
| 扩展名缺失 | 返回 400 `File extension is required` |
| 白名单内扩展名 | 按原扩展名保存与展示 |
| 白名单外扩展名 | **允许传输**，但展示名追加 `.fsbk`（如 `tool.exe` → `tool.exe.fsbk`），存储扩展名为 `fsbk`，分类为「其他」 |
| 文件大小 | 超过 `fileshare.file.max-size` 返回 413 `File is too large` |
| 文件名安全 | `StringUtils.cleanPath` 清洗，含 `..` 直接拒绝 |
| 文件分类 | 按扩展名映射：图片 / 文档 / 视频 / 压缩包 / 其他 |
| 在线预览 | 仅「图片」「视频」返回 `previewUrl`（等于下载地址） |
| 下载计数 | 单个下载与批量下载成功后递增 |
| 删除权限 | 仅上传者本人可删；删除时先删实体文件，再清理私享关系与文件记录 |

分类映射明细：

| 分类 | 扩展名 |
|---|---|
| images | png、jpg、jpeg、gif、webp、svg |
| documents | pdf、doc、docx、txt、md、xls、xlsx、ppt、pptx |
| videos | mp4、mov、avi、mkv、webm |
| archives | zip、tar、gz、rar、7z、bz2 |
| others | 其余（含 `fsbk`） |

---

## 七、API 一览

所有业务接口以 `/api` 为前缀，身份由请求来源 IP 决定，无需令牌。

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/health` | 健康检查 |
| GET | `/api/users/current` | 当前请求 IP 对应的用户（不存在则创建） |
| POST | `/api/users/current/heartbeat` | 刷新心跳时间 |
| GET | `/api/users/online` | 用户列表（含在线状态） |
| PUT | `/api/users/current/remark` | 修改当前用户备注名，body `{"remarkName": "..."}` |
| POST | `/api/files` | 上传公开文件，`multipart/form-data`，字段名 `file` |
| GET | `/api/files` | 公开文件列表（按上传时间倒序） |
| GET | `/api/files/{fileId}/download` | 下载公开文件 |
| GET | `/api/files/{fileId}/preview` | 公开文件在线预览（不增加下载次数） |
| POST | `/api/files/batch-download` | 批量下载为 zip，body `{"fileIds": [1,2]}` |
| DELETE | `/api/files/{fileId}` | 删除本人上传的公开文件，成功返回 204 |
| GET | `/api/private-shares/conversations` | 私享会话列表（含最近文件/文本、未读数量） |
| GET | `/api/private-shares/conversations/{peerUserId}/messages` | 与某人的完整消息时间线（文件+文本，按时间正序） |
| POST | `/api/private-shares/conversations/{peerUserId}/messages` | 向某人发送文本消息，body `{"content": "..."}` |
| GET | `/api/private-shares/conversations/{peerUserId}/files` | 与某人之间的私享文件消息（按时间正序） |
| POST | `/api/private-shares/conversations/{peerUserId}/files` | 向某人发送文件，`multipart/form-data` |
| GET | `/api/private-shares/files/{shareId}/download` | 下载私享文件（仅收发双方） |
| GET | `/api/private-shares/files/{shareId}/preview` | 会话内文件在线预览（图片/视频/PDF/文档），不增加下载次数 |
| POST | `/api/private-shares/conversations/{peerUserId}/read` | 标记该会话已读（文件+文本），返回剩余未读数 |
| WS | `/ws/private-chat` | 实时聊天通道：上行 `send` / `read` / `ping`；下行 `connected` / `message` / `sent` / `read` / `error` / `pong` |
| GET | `/actuator/health`、`/actuator/info` | Actuator 端点 |

错误响应统一为 Spring 默认结构，例如：

```json
{"timestamp":"2026-12-01T08:24:44.971+00:00","status":405,"error":"Method Not Allowed","path":"/api/files/count"}
```

---

## 八、数据模型

| 表 | 作用 | 关键字段与索引 |
|---|---|---|
| `fs_user` | IP 用户 | `ip_address` 唯一；`remark_name`；首次/最近访问、最后心跳时间 |
| `fs_file` | 文件元数据 | `storage_name` 唯一；`original_name`、`extension`、`category`、`size_bytes`、`uploader_user_id`、`download_count`、`uploaded_at`、`expires_at`；按上传时间、上传者、过期时间建索引 |
| `fs_private_share` | 指定共享关系 | `file_id` 唯一；发送方、接收方、`receiver_read_at`、`shared_at`；按收发对与时间、接收方已读、文件 ID 建索引 |
| `fs_private_message` | 指定共享文本消息 | 发送方、接收方、`content`、`receiver_read_at`、`sent_at`；按收发对与时间、接收方已读、发送时间建索引 |

表结构由 `src/main/resources/schema.sql` 在每次启动时以 `CREATE TABLE IF NOT EXISTS` / `ADD COLUMN IF NOT EXISTS` 幂等维护，可直接用于版本升级。

---

## 九、项目文档索引

| 位置 | 内容 |
|---|---|
| `changes/active/*/proposal.md` | 八个变更的背景与目标：上传展示、IP 身份、点对点共享、前后端一体化部署、保留清理、删除自有文件、私享文本消息、离线用户移除 |
| `changes/active/*/design.md` | 接口设计、数据模型与关键决策 |
| `changes/active/*/spec.md` | 验收场景（Given/When/Then） |
| `changes/active/*/tasks.md` | 任务拆解与完成状态 |
| `FileSharePortal/distil-doc/` | 前端结构图、模块地图、依赖清单、业务流程与评估 |
| `FileShareServer/README.md` | 后端工程说明与一体化构建细节 |
| `deploy/file-share-server/README.md` | 部署包目录、脚本与常用配置 |

---

## 十、已知限制

1. **无认证授权**：身份完全由 IP 决定，同一出口 IP 的多个用户共用一份身份，且客户端可通过代理伪造来源 IP，仅适用于可信内网。
2. **聊天会话注册表为单实例内存**：在线 WebSocket 连接按用户保存在本机内存，多实例部署需要引入 Redis Pub/Sub 等跨节点广播。
3. **单实例架构**：H2 文件库与本地磁盘存储，不支持多实例共享数据或水平扩展；如需集群需替换为独立数据库与对象存储。
4. **列表无分页**：`GET /api/files` 每次返回全量数据，文件量增长后需要补充分页。
5. **批量下载为请求内流式打包**：文件集合很大时请求耗时较长，且无明显进度反馈。
6. **白名单外文件统一加 `.fsbk`**：下载后需手动去掉后缀才能按原格式打开，这是避免以可执行扩展名直接分发的折中策略。
7. **反向代理需显式开启** `trust-proxy-headers`，并转发 `/ws` 的 WebSocket Upgrade 请求（Nginx 需配置 `proxy_set_header Upgrade $http_upgrade; proxy_set_header Connection "upgrade";`），否则身份识别或实时聊天失效。
8. **Office 预览为内容提取**：Word/Excel/PPT 展示文本、表格与幻灯片文字，不还原原始排版、图片和图表；`.doc`/`.ppt` 老格式仅提取文本。Markdown 原始 HTML 会被丢弃以保证安全。

---

## 十一、致谢

前端基于 [shadcn/ui](https://ui.shadcn.com/)（MIT）组件与 [Unsplash](https://unsplash.com) 图片资源构建，详见 `FileSharePortal/ATTRIBUTIONS.md`。本仓库为内部项目，未附带开源许可证文件，使用与分发范围请遵循团队约定。
