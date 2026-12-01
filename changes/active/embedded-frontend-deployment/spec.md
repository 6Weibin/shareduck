# 前后端一体化部署规格

## 背景

`FileSharePortal` 当前作为独立 Vite 前端工程构建运行，`FileShareServer` 当前作为 Spring Boot 后端工程构建运行。新需求要求发布时不再分别部署两个服务，而是通过后端 Spring Boot 服务统一承载前端静态页面和后端 API。

## 功能需求

### FR1：后端构建包内包含前端静态资源

Given 前端工程已存在于 `../FileSharePortal`
When 在 `FileShareServer` 执行包含前端构建的 Maven 打包命令
Then Maven 构建流程必须先生成前端 `dist` 产物
And 必须把 `dist` 下的 `index.html`、CSS、JS、资源文件打包进后端 jar 的静态资源路径
And 不得要求提交 `FileSharePortal/dist` 到源码仓库

验收标准：

- `mvn package -Pwith-frontend` 执行成功
- jar 内存在 `BOOT-INF/classes/static/index.html`
- jar 内存在前端 assets 静态资源

### FR2：后端启动后同端口访问前端首页

Given 使用包含前端资源的后端 jar 启动服务
When 用户访问 `GET /`
Then 后端必须返回前端 `index.html`
And 浏览器必须能继续加载前端构建出的 CSS、JS 和静态资源

验收标准：

- `java -jar target/file-share-server-0.0.1-SNAPSHOT.jar` 启动成功
- `GET /` 返回 HTTP 200
- 响应内容包含前端 HTML 根节点和 Vite 构建资源引用

### FR3：后端 API 路径保持不变

Given 后端服务已启动
When 用户访问 `GET /api/health`
Then 后端必须返回现有健康检查响应
And 前端静态资源路由不得覆盖 `/api/**`

验收标准：

- `GET /api/health` 返回 HTTP 200
- 响应体为 `{"status":"UP"}`

### FR4：支持前端 SPA 刷新回退

Given 前端存在客户端路由
When 用户访问非 API、非静态资源扩展名的路径，例如 `/files` 或 `/users/online`
Then 后端必须返回 `index.html`
And 浏览器由前端应用继续处理路由

边界：

- `/api/**` 不参与 SPA 回退
- `/actuator/**` 不参与 SPA 回退
- 包含文件扩展名的静态资源请求不参与 SPA 回退

验收标准：

- `GET /files` 返回 HTTP 200 且内容为前端 `index.html`
- `GET /api/health` 仍返回 JSON
- 不存在的静态资源路径返回 404 或由 Spring 静态资源机制处理，不返回 API JSON

### FR5：前端 API 调用使用同源路径

Given 前端被后端同端口托管
When 前端代码访问后端服务
Then API 地址必须使用 `/api/**` 相对路径
And 不要求配置跨域访问

验收标准：

- 前端工程中不得引入固定后端域名作为默认 API 地址
- 后端不需要为同源页面访问额外放开 CORS

### FR6：普通后端构建仍可使用

Given 开发者只想构建后端
When 执行 `mvn package`
Then 后端必须正常编译测试并打包
And 不强制执行前端 npm 构建

验收标准：

- `mvn package` 执行成功
- `mvn package -Pwith-frontend` 执行成功并包含前端资源

## 非功能需求

- 继续兼容 JDK 1.8 编译目标。
- 继续使用 Spring Boot 2.7.x。
- 构建脚本应使用现有 `FileSharePortal/package.json` 的 `build` 命令。
- 构建失败时 Maven 必须失败，避免产出缺失前端资源的“成功包”。
- 本需求不引入数据库、登录、文件上传下载业务接口。

## 失败路径

| 场景 | 期望行为 |
| --- | --- |
| 前端依赖未安装 | `with-frontend` 构建流程应安装依赖或明确失败 |
| 前端构建失败 | Maven 打包失败 |
| `FileSharePortal` 目录不存在 | `with-frontend` 构建失败并输出原因 |
| 后端普通构建 | 不依赖前端目录和 Node 环境 |
| `/api/**` 请求 | 不被 SPA fallback 接管 |

## 任务拆分

| 任务 | 内容 | 前端估算 | 后端估算 | QA估算 | 预期结果 |
| --- | --- | ---: | ---: | ---: | --- |
| T1 | 配置后端 Maven `with-frontend` profile，执行前端安装/构建并复制 `dist` 到后端静态资源输出目录 | 0.5d | 0.5d | 0d | `mvn package -Pwith-frontend` 产出包含前端资源的 jar |
| T2 | 增加 Spring MVC SPA fallback，确保非 API 页面路径回退到 `index.html` | 0d | 0.5d | 0d | `/` 和前端路由路径可返回首页，`/api/**` 不受影响 |
| T3 | 补充一体化部署说明和构建命令 | 0d | 0.25d | 0d | README 说明单 jar 部署方式 |
| T4 | 补充自动化测试和手工验收，覆盖 jar 静态资源、首页访问、健康检查、SPA fallback | 0d | 0.25d | 0.5d | 构建与运行验收可重复执行 |

总估算：前端 0.5d，后端 1.5d，QA 0.5d，合计 2.5d。

## 验收清单

- [ ] `mvn package` 构建后端成功
- [ ] `mvn package -Pwith-frontend` 构建成功
- [ ] jar 内包含 `BOOT-INF/classes/static/index.html`
- [ ] jar 启动后 `GET /` 返回前端首页
- [ ] jar 启动后 `GET /api/health` 返回 `{"status":"UP"}`
- [ ] jar 启动后 `GET /files` 返回前端首页
- [ ] 不需要单独启动 Vite 服务即可访问前端
- [ ] 不需要配置跨域即可由前端访问后端同源 API
