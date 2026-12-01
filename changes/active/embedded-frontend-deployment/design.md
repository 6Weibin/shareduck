# 前后端一体化部署技术设计

## 背景与现状

`FileSharePortal` 是 Vite + React 前端工程，构建命令为 `npm run build`，产物输出到 `FileSharePortal/dist`。`FileShareServer` 是 Spring Boot 2.7.18 + Maven 后端工程，编译目标为 Java 8，当前只包含启动类和 `/api/health` 健康检查接口。

当前两个工程互相独立。目标是在发布时只部署 `FileShareServer` 的 Spring Boot jar，后端同端口托管前端静态页面和 `/api/**` 后端接口。

## 设计目标

- `mvn package` 保持后端普通构建，不依赖 Node 和前端工程。
- `mvn package -Pwith-frontend` 执行前端构建，并把 `FileSharePortal/dist` 打入后端 jar。
- 后端启动后通过 `/` 访问前端首页。
- `/api/**` 和 `/actuator/**` 不被前端路由 fallback 接管。
- 非 API、非静态资源扩展名路径 forward 到 `index.html`。
- 继续兼容 Java 8 和 Spring Boot 2.7.x。

## 非目标

- 不实现文件上传、下载、登录、权限等业务接口。
- 不引入 Nginx、网关或独立前端部署。
- 不提交前端 `dist` 生成物到源码。
- 不改变前端运行时交互逻辑。

## 技术方案

### 1. Maven 构建集成

在 `FileShareServer/pom.xml` 新增 `with-frontend` profile。

设计：

- 使用 `frontend-maven-plugin` 在 profile 内执行 Node/npm 相关命令。
- Node 与 npm 由插件下载到后端工程 `target` 或插件默认工作目录，避免依赖开发机全局 Node 版本。
- `workingDirectory` 指向 `../FileSharePortal`。
- 执行顺序：
  1. 安装 Node/npm。
  2. 执行 `npm install`。
  3. 执行 `npm run build`。
- 使用 `maven-resources-plugin` 在 `process-resources` 阶段把 `../FileSharePortal/dist` 复制到 `${project.build.outputDirectory}/static`。

关键配置项：

| 配置 | 值 |
| --- | --- |
| profile id | `with-frontend` |
| frontend workingDirectory | `${project.basedir}/../FileSharePortal` |
| frontend build command | `npm run build` |
| copy source | `${project.basedir}/../FileSharePortal/dist` |
| copy target | `${project.build.outputDirectory}/static` |

为什么选择 Maven profile：

- 普通后端构建不受 Node 环境影响。
- 一体化发布时只需显式开启 `-Pwith-frontend`。
- 构建失败能自然中断 Maven，避免产出缺失前端资源的 jar。

为什么不提交 `dist`：

- `dist` 是构建产物，提交会造成源码膨胀和资源版本漂移。
- Maven 构建时复制产物更容易保证 jar 内容与当前源码一致。

### 2. Spring Boot 静态资源托管

Spring Boot 默认会从 classpath 的 `/static` 路径提供静态资源。前端产物进入 `BOOT-INF/classes/static` 后：

- `/index.html` 由静态资源处理器返回。
- `/assets/**` 由静态资源处理器返回。
- `/` 由 Spring Boot welcome page 机制返回 `index.html`。

无需新增静态资源目录配置。

### 3. SPA fallback

新增 Servlet 过滤器 `SpaForwardFilter`，只处理前端页面路径回退。

建议包路径：

```text
FileShareServer/src/main/java/com/fileshare/server/web/SpaForwardFilter.java
```

方法签名：

```java
@Component
public class SpaForwardFilter extends OncePerRequestFilter {
    protected boolean shouldNotFilter(HttpServletRequest request)
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
}
```

返回值：

```text
forward:/index.html
```

路由约束：

- 不匹配 `/api` 根路径。
- 不匹配 `/actuator` 根路径。
- 不匹配带 `.` 的资源路径，例如 `/assets/app.js`、`/favicon.ico`。

为什么选择 Filter forward：

- 依赖 Spring MVC 已有能力，不增加额外库。
- 能用普通字符串判断明确排除 `/api/**` 和 `/actuator/**`。
- 避免 Spring Boot 2.7 默认 PathPatternParser 对 `/**` 复合正则映射的限制。
- 适合 React/Vite SPA 刷新场景。

### 4. 前端 API 地址约束

当前前端没有真实 API 调用。本需求不需要修改前端业务代码。

后续新增 API 调用时约束：

```text
/api/...
```

禁止默认写死 `http://127.0.0.1:8080`、公网域名或独立前端服务地址。

### 5. 测试方案

新增 MVC 测试类：

```text
FileShareServer/src/test/java/com/fileshare/server/web/SpaForwardFilterTests.java
```

测试方式：

- 使用 `@SpringBootTest`
- 使用 `@AutoConfigureMockMvc`
- 注入 `MockMvc`

测试场景：

| 场景 | 断言 |
| --- | --- |
| `GET /api/health` | HTTP 200，JSON `status=UP` |
| `GET /files` | forward 到 `/index.html` |
| `GET /users/online` | forward 到 `/index.html` |
| `GET /assets/app.js` | 不被 `SpaForwardFilter` forward |

构建验收：

- `mvn package`
- `mvn package -Pwith-frontend`
- `jar tf target/file-share-server-0.0.1-SNAPSHOT.jar | grep BOOT-INF/classes/static/index.html`

运行验收：

- 启动 jar。
- 访问 `/` 返回前端 HTML。
- 访问 `/api/health` 返回 JSON。
- 访问 `/files` 返回前端 HTML。

## 变更文件

| 文件 | 变更 |
| --- | --- |
| `FileShareServer/pom.xml` | 新增 `with-frontend` profile、前端构建插件、资源复制配置 |
| `FileShareServer/src/main/java/com/fileshare/server/web/SpaForwardFilter.java` | 新增 SPA fallback 过滤器 |
| `FileShareServer/src/test/java/com/fileshare/server/web/SpaForwardFilterTests.java` | 新增 fallback 与 API 边界测试 |
| `FileShareServer/README.md` | 补充一体化部署构建、运行、验收命令 |

## 风险与权衡

| 风险 | 影响 | 应对 |
| --- | --- | --- |
| 首次 `with-frontend` 构建需要下载 Node/npm 和前端依赖 | 构建耗时变长 | 只在 `with-frontend` profile 中执行，普通后端构建不受影响 |
| 前端依赖网络下载失败 | Maven 构建失败 | 失败即停止发布，符合 spec 要求 |
| SPA fallback 误接管 API | API 行为错误 | 通过路径正则排除 `/api/**` 和测试覆盖 |
| 不存在静态资源请求被 fallback | 静态资源错误不明显 | 带扩展名路径不参与 fallback |

## 任务拆分

### T1：配置后端 Maven 一体化构建

目标：在 `FileShareServer/pom.xml` 新增 `with-frontend` profile，使 `mvn package -Pwith-frontend` 能构建前端并复制 `dist` 到后端静态资源输出目录。

涉及文件：

- `FileShareServer/pom.xml`

预期结果：

- 普通 `mvn package` 不执行 npm。
- `mvn package -Pwith-frontend` 执行前端 npm 构建。
- jar 包含 `BOOT-INF/classes/static/index.html` 和 assets。

### T2：实现 SPA fallback 过滤器

目标：新增 Servlet 过滤器，将非 API、非 Actuator、非静态资源路径 forward 到 `index.html`。

涉及文件：

- `FileShareServer/src/main/java/com/fileshare/server/web/SpaForwardFilter.java`

预期结果：

- `/files` forward 到 `/index.html`。
- `/users/online` forward 到 `/index.html`。
- `/api/health` 不受影响。
- `/actuator/**` 不受影响。

### T3：补充自动化测试

目标：补充 MockMvc 测试，覆盖健康检查、SPA fallback 和静态资源边界。

涉及文件：

- `FileShareServer/src/test/java/com/fileshare/server/web/SpaForwardFilterTests.java`

预期结果：

- `mvn test` 通过。
- 测试能防止 fallback 误接管 API。

### T4：更新部署说明并完成验收

目标：更新 README，说明一体化构建、启动和验收命令，并执行构建验证。

涉及文件：

- `FileShareServer/README.md`

预期结果：

- README 包含 `mvn package -Pwith-frontend`。
- README 包含单 jar 访问前端和 API 的说明。
- 完成 `mvn package`、`mvn package -Pwith-frontend` 验证。

## 设计自检

- [x] 所有 spec 功能需求都有对应技术方案
- [x] 所有技术决策都有理由
- [x] 接口定义完整到方法签名级
- [x] 数据模型无变更
- [x] 任务拆分覆盖全部设计内容
- [x] 任务总量与需求规模匹配
- [x] 无实现代码方法体
- [x] 已覆盖风险与回滚关注点
