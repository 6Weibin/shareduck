# 文件保存期限与自动清理编码任务

## 任务清单

- [x] T1：数据模型扩展文件过期时间
  - 目标：`fs_file`、`SharedFileRecord`、`FileRepository` 支持 `expires_at` 读写和历史 NULL 兼容。
  - 涉及文件：`schema.sql`、`SharedFileRecord`、`FileRepository`
  - 预期结果：新旧文件记录均可正常查询，过期时间可写入和读取。

- [x] T2：配置项扩展和校验
  - 目标：增加公开/指定保存分钟数、清理间隔、批量大小配置并校验大于 0。
  - 涉及文件：`application.yml`、`FileProperties`
  - 预期结果：默认值为公开 7200 分钟、指定 21600 分钟，非法配置启动失败。

- [x] T3：上传流程写入过期时间
  - 目标：公开上传按公开保存期限写入，指定共享上传后更新为指定保存期限。
  - 涉及文件：`FileService`、`PrivateShareService`、`FileRepository`
  - 预期结果：新上传文件带正确 `expires_at`。

- [x] T4：文件实体删除能力
  - 目标：存储服务支持删除实体文件，缺失视为成功，删除失败向上抛出。
  - 涉及文件：`FileStorageService`
  - 预期结果：清理服务可安全删除存储目录内文件。

- [x] T5：过期文件清理服务和仓库清理能力
  - 目标：实现公开/指定共享过期扫描、实体删除、关系删除、元数据删除和失败重试。
  - 涉及文件：`FileRetentionCleanupService`、`FileRepository`、`PrivateShareRepository`、启动类
  - 预期结果：到期文件被自动清理，单文件失败不影响其他文件。

- [x] T6：后端测试覆盖
  - 目标：覆盖默认期限、配置期限、公开清理、指定清理、历史文件、实体缺失、删除失败。
  - 涉及文件：`FileControllerTests`、`PrivateShareControllerTests`、新增清理服务测试
  - 预期结果：核心行为测试通过。

- [x] T7：构建、测试和一体化运行验收
  - 目标：完成后端测试、前端构建、单 jar 打包和基础运行验证。
  - 涉及命令：`mvn test`、`npm run build`、`mvn package -Pwith-frontend`
  - 预期结果：单 jar 可启动，页面和健康接口可访问。
