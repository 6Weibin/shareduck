# 文件上传、展示与下载技术设计

## 背景与现状

当前系统已具备 Spring Boot 2.7.18、Java 8、H2 文件数据库、Spring JDBC、前后端一体化打包，以及基于 IP 的无登录用户识别。后端现有用户模块位于 `com.fileshare.server.user`，可复用 `ClientIpResolver`、`UserRepository` 和 `UserRecord` 完成上传者识别。

前端 `FileSharePortal/src/app/App.tsx` 仍使用 `MOCK_FILES` 作为文件展示数据源，上传逻辑是本地模拟进度，下载按钮只弹出提示。文件模块需要补齐真实后端能力，并替换前端 mock 文件源。

## 设计目标

- 上传文件实体到后端本地目录，并将元数据持久化到 H2。
- 文件列表从后端读取，按上传时间倒序展示。
- 单文件下载返回真实文件内容并更新下载次数。
- 批量下载由后端生成 zip，zip 内包含所有选中文件。
- 上传文件大小和扩展名通过配置控制。
- 同名文件内部重命名，展示和下载仍使用原始文件名。
- 继续支持单 jar 一体化部署。

## 非目标

- 不实现登录、权限、审核、删除、断点续传、文件夹、多版本。
- 不引入远程对象存储、远程数据库、JPA 或额外 zip 依赖。
- 不限制总存储容量。

## 技术方案

### 1. 模块划分

新增后端包：

```text
com.fileshare.server.file
├── FileController
├── FileService
├── FileRepository
├── FileStorageService
├── FileProperties
├── SharedFileRecord
├── SharedFileResponse
└── BatchDownloadRequest
```

职责：

| 类 | 职责 |
| --- | --- |
| `FileController` | 暴露上传、列表、单文件下载、批量 zip 下载接口 |
| `FileService` | 编排用户识别、校验、存储、元数据、下载次数 |
| `FileRepository` | 使用 `JdbcTemplate` 访问 `fs_file` |
| `FileStorageService` | 创建存储目录、生成唯一存储名、保存和读取文件实体 |
| `FileProperties` | 绑定 `fileshare.file.*` 配置 |
| `SharedFileRecord` | 文件数据库记录 |
| `SharedFileResponse` | 前端文件响应对象 |
| `BatchDownloadRequest` | 批量下载请求体 |

复用现有用户模块：

- `ClientIpResolver`：解析请求 IP。
- `UserRepository`：按 IP 获取或创建上传者。
- `UserRecord`：计算上传者展示名。

设计决定：文件模块直接复用用户仓库和 IP 解析器，而不是通过 HTTP 调用用户接口。原因是同进程内调用数据层更简单，也避免上传接口依赖前端先调用用户接口。

### 2. 配置设计

`application.yml` 新增：

```yaml
spring:
  servlet:
    multipart:
      max-file-size: ${fileshare.file.max-size:100MB}
      max-request-size: ${fileshare.file.max-size:100MB}

fileshare:
  file:
    storage-dir: ./data/uploads
    max-size: 100MB
    allowed-extensions:
      - png
      - jpg
      - jpeg
      - gif
      - webp
      - svg
      - pdf
      - doc
      - docx
      - txt
      - md
      - xls
      - xlsx
      - ppt
      - pptx
      - mp4
      - mov
      - avi
      - mkv
      - webm
      - zip
      - tar
      - gz
      - rar
      - 7z
      - bz2
      - json
```

`FileProperties` 字段：

```java
private Path storageDir;
private DataSize maxSize;
private List<String> allowedExtensions;
```

设计决定：同时配置 Spring multipart 上限和业务上限。Spring 上限用于提前拦截过大请求，业务上限用于接口测试和统一错误语义。

### 3. 数据模型

新增表：`fs_file`

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| `id` | BIGINT | 主键自增 | 文件 ID |
| `original_name` | VARCHAR(255) | NOT NULL | 用户上传时的原始文件名 |
| `storage_name` | VARCHAR(255) | NOT NULL UNIQUE | 后端唯一存储文件名 |
| `extension` | VARCHAR(32) | NOT NULL | 小写扩展名 |
| `content_type` | VARCHAR(128) | NULL | 上传文件 MIME 类型 |
| `size_bytes` | BIGINT | NOT NULL | 文件大小 |
| `category` | VARCHAR(32) | NOT NULL | `images/documents/videos/archives/others` |
| `uploader_user_id` | BIGINT | NOT NULL | 上传者用户 ID |
| `uploader_ip_address` | VARCHAR(64) | NOT NULL | 上传者 IP 快照 |
| `download_count` | BIGINT | NOT NULL DEFAULT 0 | 下载次数 |
| `uploaded_at` | TIMESTAMP | NOT NULL | 上传时间 |
| `created_at` | TIMESTAMP | NOT NULL | 创建时间 |
| `updated_at` | TIMESTAMP | NOT NULL | 更新时间 |

索引：

- `idx_fs_file_uploaded_at`：按上传时间倒序查询。
- `idx_fs_file_uploader_user_id`：按上传者关联用户。

外键：

- `uploader_user_id` 引用 `fs_user(id)`。

设计决定：不保存绝对路径，只保存 `storage_name`。原因是 `storage-dir` 可配置，存绝对路径会降低部署迁移能力。

### 4. 文件存储

存储规则：

- 存储目录来自 `fileshare.file.storage-dir`。
- 服务启动或首次保存前自动创建目录。
- 存储文件名格式：`{uuid}.{extension}`。
- 原始文件名只用于展示、下载响应和 zip 条目名。
- 所有读取路径必须通过 `storageDir.resolve(storageName).normalize()` 生成，并校验仍位于 `storageDir` 下。

设计决定：使用 UUID 作为存储名。原因是同名文件可重复上传，UUID 能避免覆盖和并发冲突，且不暴露原始文件名中的特殊字符。

### 5. 分类规则

后端按小写扩展名分类：

| 分类 | 扩展名 |
| --- | --- |
| `images` | `png,jpg,jpeg,gif,webp,svg` |
| `documents` | `pdf,doc,docx,txt,md,xls,xlsx,ppt,pptx` |
| `videos` | `mp4,mov,avi,mkv,webm` |
| `archives` | `zip,tar,gz,rar,7z,bz2` |
| `others` | 其他允许扩展名 |

设计决定：分类逻辑放在后端，前端只消费后端 `type`。原因是文件元数据由后端持久化，列表、筛选、预览应该基于同一分类来源。

### 6. 后端接口

#### FileController

```java
@PostMapping("/api/files")
public SharedFileResponse upload(@RequestParam("file") MultipartFile file, HttpServletRequest request);

@GetMapping("/api/files")
public List<SharedFileResponse> listFiles();

@GetMapping("/api/files/{fileId}/download")
public ResponseEntity<Resource> download(@PathVariable Long fileId);

@PostMapping("/api/files/batch-download")
public ResponseEntity<StreamingResponseBody> batchDownload(@RequestBody BatchDownloadRequest request);
```

异常语义：

| 场景 | HTTP 状态 |
| --- | --- |
| 未选择文件 | 400 |
| 扩展名不允许 | 400 |
| 超过大小限制 | 413 |
| 文件 ID 不存在 | 404 |
| 文件实体丢失 | 404 |
| 存储目录不可写或读取失败 | 500 |

#### FileService

```java
public SharedFileResponse upload(MultipartFile file, HttpServletRequest request);

public List<SharedFileResponse> listFiles();

public DownloadFile prepareDownload(Long fileId);

public BatchDownloadPlan prepareBatchDownload(List<Long> fileIds);
```

`DownloadFile` 和 `BatchDownloadPlan` 可作为包内模型，用于承载响应头文件名、资源路径和元数据。

#### FileRepository

```java
public SharedFileRecord create(SharedFileRecord record);

public List<SharedFileRecord> findAllOrderByUploadedAtDesc();

public SharedFileRecord findById(Long id);

public List<SharedFileRecord> findByIds(List<Long> ids);

public void incrementDownloadCount(Long id);

public void incrementDownloadCounts(List<Long> ids);
```

列表查询需要关联 `fs_user` 计算上传者展示名；如果用户备注名已修改，文件列表展示最新备注名。

#### FileStorageService

```java
public StoredFile save(MultipartFile file, String extension);

public Path resolveReadablePath(String storageName);

public void assertStorageAvailable();
```

### 7. 批量 zip 下载

接口：`POST /api/files/batch-download`

请求：

```json
{
  "fileIds": [1, 2, 3]
}
```

响应：

- `Content-Type: application/zip`
- `Content-Disposition: attachment; filename="fileshare-{yyyyMMddHHmmss}.zip"`

处理流程：

1. 校验 `fileIds` 非空。
2. 查询所有文件元数据。
3. 确认返回数量与请求 ID 数量一致，缺失则 404。
4. 解析并校验所有实体文件可读。
5. 生成 zip 响应流。
6. zip 条目名使用原始文件名；重名时追加 ` (1)`、` (2)`。
7. 成功进入 zip 输出流程后批量增加下载次数。

设计决定：使用 `StreamingResponseBody` + JDK `ZipOutputStream`。原因是无需先将 zip 写入临时文件，内存占用低，也不引入额外依赖。所有元数据和实体可读性在写响应前完成校验，以满足“不生成部分 zip”的失败语义。

### 8. 前端接入

#### 类型调整

扩展 `SharedFile`：

```ts
interface SharedFile {
  id: string;
  name: string;
  size: number;
  type: Category;
  uploader: string;
  uploaderIpAddress?: string;
  uploadedAt: Date;
  downloads: number;
  accent: string;
  bg: string;
  downloadUrl: string;
  previewUrl?: string | null;
}
```

新增接口类型：

```ts
interface ApiSharedFile {
  id: number;
  name: string;
  size: number;
  type: Category;
  uploader: string;
  uploaderIpAddress: string;
  uploadedAt: string;
  downloads: number;
  downloadUrl: string;
  previewUrl: string | null;
}
```

#### API 函数

```ts
function fetchFiles(): Promise<ApiSharedFile[]>;

function uploadFile(file: File, onProgress: (progress: number) => void): Promise<ApiSharedFile>;

function downloadFile(file: SharedFile): void;

function downloadBatch(files: SharedFile[]): Promise<void>;
```

设计决定：上传使用 `XMLHttpRequest`。原因是当前浏览器 `fetch` 对上传进度支持不足，XHR 能保留真实上传进度 UI。

#### 页面行为

- `files` 初始值改为 `[]`，页面初始化调用 `fetchFiles`。
- `MOCK_FILES` 删除或仅保留测试/开发注释，不作为展示数据源。
- 上传任务由真实 XHR 进度驱动。
- 单文件下载通过创建临时 `<a>` 指向 `downloadUrl` 触发。
- 批量下载使用 `fetch` POST `fileIds`，接收 blob 后创建临时 `<a>` 下载 zip。
- 上传或下载失败通过现有轻提示方式展示错误。

### 9. 测试方案

后端测试：

- 上传成功：验证表记录、文件实体、响应字段。
- 上传大小超限：返回 413。
- 扩展名不允许：返回 400。
- 同名上传：两次成功，`storage_name` 不同，`original_name` 相同。
- 文件列表：按 `uploaded_at` 倒序返回，上传者显示名来自用户备注。
- 单文件下载：返回二进制内容，下载次数加 1。
- 单文件下载不存在：返回 404。
- 批量 zip 下载：zip 包含所有文件，下载次数加 1。
- 批量 zip 同名条目：zip 内条目名不重复。
- 批量 zip 包含不存在 ID：返回 404。

前端验证：

- `npm run build` 通过。
- 页面初始化后文件列表来自 `/api/files`。
- 点击和拖拽上传真实文件，成功后刷新列表。
- 单文件下载触发后端下载 URL。
- 批量下载请求 `/api/files/batch-download` 并下载 zip。

一体化验证：

- `mvn test`
- `mvn package -Pwith-frontend`
- 启动 jar 后验证 `/`、`/api/files`、上传、单文件下载、批量 zip 下载。

## 关键决策与理由

| 决策 | 理由 |
| --- | --- |
| 继续使用 Spring JDBC + H2 | 项目已有 JDBC/H2，文件元数据单表即可满足需求 |
| 文件实体存本地目录 | 符合单机开放式共享场景，部署成本最低 |
| 只存 `storage_name` 不存绝对路径 | 便于修改 `storage-dir` 和迁移部署目录 |
| UUID 内部重命名 | 支持同名重复上传，避免覆盖和并发冲突 |
| 批量 zip 使用 JDK `ZipOutputStream` | Java 8 标准库可满足需求，无需新依赖 |
| 上传用 XHR | 能提供真实上传进度，保留现有进度 UI |
| 文件列表展示最新用户备注 | 与在线用户备注“所有人看到修改后名称”的产品规则一致 |

## 风险与权衡

| 风险 | 影响 | 应对 |
| --- | --- | --- |
| 大批量 zip 下载耗时较长 | 请求占用服务线程和磁盘 IO | 使用流式输出，先不做异步任务 |
| 服务重启时本地文件仍在但数据库损坏 | 文件无法通过列表访问 | 当前采用数据库为准，后续可增加修复工具 |
| 元数据存在但文件实体丢失 | 下载失败 | 返回 404 或 500 并记录日志 |
| 浏览器批量下载 blob 占用内存 | 前端内存随 zip 大小增长 | 本轮保持简单实现，后续可改为表单直连下载 |
| 文件类型仅按扩展名校验 | 可能上传伪装内容 | 需求只要求类型限制配置，本轮不做内容嗅探 |

## 任务拆分

### T1：后端新增文件配置、文件表和模型

目标：新增 `fileshare.file.*` 配置、`fs_file` 表、文件记录和响应模型。

涉及文件：

- `FileShareServer/src/main/resources/application.yml`
- `FileShareServer/src/main/resources/schema.sql`
- `FileShareServer/src/main/java/com/fileshare/server/file/FileProperties.java`
- `FileShareServer/src/main/java/com/fileshare/server/file/SharedFileRecord.java`
- `FileShareServer/src/main/java/com/fileshare/server/file/SharedFileResponse.java`

预期结果：服务启动自动创建文件表，配置可控制存储目录、大小和扩展名。

### T2：后端实现上传和本地存储

目标：实现 multipart 上传、扩展名校验、大小校验、上传者识别、UUID 存储和元数据写入。

涉及文件：

- `FileController`
- `FileService`
- `FileRepository`
- `FileStorageService`
- `UserRepository`

预期结果：`POST /api/files` 可上传真实文件并返回文件对象。

### T3：后端实现列表、单文件下载和批量 zip 下载

目标：实现 `GET /api/files`、`GET /api/files/{fileId}/download`、`POST /api/files/batch-download`。

涉及文件：

- `FileController`
- `FileService`
- `FileRepository`
- `FileStorageService`
- `BatchDownloadRequest`

预期结果：文件列表可查询，单文件和批量 zip 下载可用，下载次数正确更新。

### T4：后端测试

目标：覆盖上传、限制、同名、列表、单文件下载、批量 zip 下载和失败路径。

涉及文件：

- `FileShareServer/src/test/java/com/fileshare/server/file/*`

预期结果：`mvn test` 覆盖核心文件行为并通过。

### T5：前端接入文件列表

目标：删除文件展示对 `MOCK_FILES` 的依赖，改为从 `/api/files` 加载。

涉及文件：

- `FileSharePortal/src/app/App.tsx`

预期结果：文件展示区、搜索、分类统计均基于后端文件列表。

### T6：前端接入真实上传

目标：点击选择和拖拽上传走 `/api/files`，使用真实上传进度，上传成功后刷新列表。

涉及文件：

- `FileSharePortal/src/app/App.tsx`

预期结果：上传失败显示错误，上传成功所有用户可见。

### T7：前端接入单文件下载和批量 zip 下载

目标：单文件下载使用 `downloadUrl`，批量下载调用 `/api/files/batch-download` 并保存 zip。

涉及文件：

- `FileSharePortal/src/app/App.tsx`

预期结果：下载按钮和批量下载均使用真实后端接口。

### T8：一体化构建与运行验收

目标：验证前端构建、后端测试、单 jar 打包和运行链路。

涉及命令：

- `npm run build`
- `mvn test`
- `mvn package -Pwith-frontend`

预期结果：单 jar 启动后上传、展示、单文件下载、批量 zip 下载均可用。

## 设计自检

- 所有 spec 功能需求都有对应技术方案。
- 所有关键技术决策均给出理由。
- 接口定义覆盖入参、出参和异常语义。
- 数据模型变更明确。
- 任务拆分覆盖全部设计内容。
- 未包含方法实现代码。
