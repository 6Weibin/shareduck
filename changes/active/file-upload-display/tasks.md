# 文件上传、展示与下载编码任务

## 任务清单

- [x] T1：后端新增文件配置、文件表和模型
  - 目标：新增 `fileshare.file.*` 配置、`fs_file` 表、文件记录和响应模型。
  - 涉及文件：`application.yml`、`schema.sql`、`FileProperties`、`SharedFileRecord`、`SharedFileResponse`
  - 预期结果：服务启动自动创建文件表，配置可控制存储目录、大小和扩展名。

- [x] T2：后端实现上传和本地存储
  - 目标：实现 multipart 上传、扩展名校验、大小校验、上传者识别、UUID 存储和元数据写入。
  - 涉及文件：`FileController`、`FileService`、`FileRepository`、`FileStorageService`、`UserRepository`
  - 预期结果：`POST /api/files` 可上传真实文件并返回文件对象。

- [x] T3：后端实现列表、单文件下载和批量 zip 下载
  - 目标：实现 `GET /api/files`、`GET /api/files/{fileId}/download`、`POST /api/files/batch-download`。
  - 涉及文件：`FileController`、`FileService`、`FileRepository`、`FileStorageService`、`BatchDownloadRequest`
  - 预期结果：文件列表可查询，单文件和批量 zip 下载可用，下载次数正确更新。

- [x] T4：后端测试
  - 目标：覆盖上传、限制、同名、列表、单文件下载、批量 zip 下载和失败路径。
  - 涉及文件：`FileShareServer/src/test/java/com/fileshare/server/file/*`
  - 预期结果：`mvn test` 覆盖核心文件行为并通过。

- [x] T5：前端接入文件列表
  - 目标：删除文件展示对 `MOCK_FILES` 的依赖，改为从 `/api/files` 加载。
  - 涉及文件：`FileSharePortal/src/app/App.tsx`
  - 预期结果：文件展示区、搜索、分类统计均基于后端文件列表。

- [x] T6：前端接入真实上传
  - 目标：点击选择和拖拽上传走 `/api/files`，使用真实上传进度，上传成功后刷新列表。
  - 涉及文件：`FileSharePortal/src/app/App.tsx`
  - 预期结果：上传失败显示错误，上传成功所有用户可见。

- [x] T7：前端接入单文件下载和批量 zip 下载
  - 目标：单文件下载使用 `downloadUrl`，批量下载调用 `/api/files/batch-download` 并保存 zip。
  - 涉及文件：`FileSharePortal/src/app/App.tsx`
  - 预期结果：下载按钮和批量下载均使用真实后端接口。

- [x] T8：一体化构建与运行验收
  - 目标：验证前端构建、后端测试、单 jar 打包和运行链路。
  - 涉及命令：`npm run build`、`mvn test`、`mvn package -Pwith-frontend`
  - 预期结果：单 jar 启动后上传、展示、单文件下载、批量 zip 下载均可用。
