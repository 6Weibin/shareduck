# 基于 IP 的无登录用户识别技术设计

## 背景与现状

当前系统已支持前后端一体化部署。后端是 Spring Boot 2.7.18 + Java 8，现有接口只有 `/api/health`。前端在线用户列表仍由 `FileSharePortal/src/app/App.tsx` 内的 `MOCK_USERS` 提供，没有真实后端用户数据。

本需求要在无登录前提下，用客户端 IP 建立本地持久化用户身份，并通过前端心跳维持在线状态。

## 设计目标

- 用户首次访问自动按 IP 入库。
- 同 IP 再次访问复用已有用户，并刷新最近访问时间。
- 前端每 30 秒发送心跳，后端据此刷新 `lastHeartbeatAt`。
- 在线用户列表只返回 5 分钟内有心跳的用户。
- 当前用户可修改自己的备注名，所有人看到备注名。
- 前端不再使用 `MOCK_USERS` 作为在线用户数据源。
- 保持 Java 8、Spring Boot 2.7.x 和单 jar 部署能力。

## 非目标

- 不实现登录、注册、权限、密码。
- 不区分 NAT 或代理后多个真实用户。
- 不实现 WebSocket 或 SSE 在线推送。
- 不引入远程数据库。

## 技术方案

### 1. 数据存储

使用 Spring JDBC + H2 文件数据库。

选择理由：

- 当前后端尚无 ORM 和数据层，JDBC 足够覆盖单表增删改查。
- H2 文件模式满足本地持久化，部署简单。
- 相比 JPA，依赖和抽象更少，适合当前初始化阶段。

新增依赖：

```xml
spring-boot-starter-jdbc
h2
```

新增配置：

```yaml
spring:
  datasource:
    url: jdbc:h2:file:./data/fileshare;MODE=MySQL;DATABASE_TO_UPPER=false
    driver-class-name: org.h2.Driver
    username: sa
    password:

fileshare:
  user:
    trust-proxy-headers: false
    online-timeout-seconds: 300
```

### 2. 数据模型

新增表：`fs_user`

| 字段 | 类型 | 约束 | 说明 |
| --- | --- | --- | --- |
| `id` | BIGINT | 主键自增 | 用户记录 ID |
| `ip_address` | VARCHAR(64) | NOT NULL UNIQUE | IP 地址 |
| `remark_name` | VARCHAR(30) | NULL | 用户备注名 |
| `first_seen_at` | TIMESTAMP | NOT NULL | 首次访问时间 |
| `last_seen_at` | TIMESTAMP | NOT NULL | 最近访问时间 |
| `last_heartbeat_at` | TIMESTAMP | NULL | 最近心跳时间 |
| `created_at` | TIMESTAMP | NOT NULL | 创建时间 |
| `updated_at` | TIMESTAMP | NOT NULL | 更新时间 |

建表方式：

- 新增 `src/main/resources/schema.sql`
- Spring Boot 启动时执行建表 SQL。

### 3. 后端包结构

```text
com.fileshare.server.user
├── UserController
├── UserService
├── UserRepository
├── ClientIpResolver
├── UserProperties
├── UserRecord
├── UserResponse
└── UpdateRemarkRequest
```

职责：

| 类 | 职责 |
| --- | --- |
| `UserController` | 暴露 `/api/users/**` REST 接口 |
| `UserService` | 编排 IP 识别、用户创建、心跳、备注、在线查询 |
| `UserRepository` | 使用 `JdbcTemplate` 访问 H2 |
| `ClientIpResolver` | 根据配置解析客户端 IP |
| `UserProperties` | 绑定 `fileshare.user.*` 配置 |
| `UserRecord` | 数据库记录模型 |
| `UserResponse` | 前端响应模型 |
| `UpdateRemarkRequest` | 修改备注请求体 |

### 4. 后端接口设计

#### GET /api/users/current

签名：

```java
public UserResponse getCurrentUser(HttpServletRequest request)
```

行为：

- 解析当前 IP。
- 获取或创建用户。
- 刷新 `last_seen_at`。
- 返回当前用户响应，`current=true`。

#### POST /api/users/current/heartbeat

签名：

```java
public UserResponse heartbeat(HttpServletRequest request)
```

行为：

- 解析当前 IP。
- 获取或创建用户。
- 刷新 `last_seen_at` 和 `last_heartbeat_at`。
- 返回当前用户响应，`status=active`。

#### GET /api/users/online

签名：

```java
public List<UserResponse> listOnlineUsers(HttpServletRequest request)
```

行为：

- 解析当前 IP。
- 查询 `last_heartbeat_at >= now - onlineTimeout` 的用户。
- 按 `last_heartbeat_at desc` 排序。
- 标记当前 IP 用户 `current=true`。

#### PUT /api/users/current/remark

签名：

```java
public UserResponse updateRemark(HttpServletRequest request, UpdateRemarkRequest requestBody)
```

行为：

- 解析当前 IP。
- 获取或创建用户。
- 对 `remarkName` 做 trim。
- trim 后长度大于 30 返回 HTTP 400。
- trim 后为空则保存 `NULL`。
- 返回更新后的当前用户响应。

### 5. IP 解析

`ClientIpResolver` 签名：

```java
public String resolve(HttpServletRequest request)
```

规则：

- 默认 `trustProxyHeaders=false`，只使用 `request.getRemoteAddr()`。
- 启用 `trustProxyHeaders=true` 后：
  1. 优先读 `X-Forwarded-For` 的第一个非空 IP。
  2. 再读 `X-Real-IP`。
  3. 最后读 `request.getRemoteAddr()`。
- 所有结果 trim 后返回。

### 6. 响应模型

`UserResponse` 字段：

| 字段 | Java 类型 | 说明 |
| --- | --- | --- |
| `id` | `Long` | 用户 ID |
| `ipAddress` | `String` | IP |
| `remarkName` | `String` | 备注名 |
| `displayName` | `String` | 备注名优先，否则 IP |
| `current` | `boolean` | 是否当前用户 |
| `firstSeenAt` | `LocalDateTime` | 首次访问时间 |
| `lastSeenAt` | `LocalDateTime` | 最近访问时间 |
| `lastHeartbeatAt` | `LocalDateTime` | 最近心跳时间 |
| `status` | `String` | `active` 或 `offline` |

时间格式使用 Spring Boot 默认 JSON 序列化。若测试发现 Java 8 时间序列化缺少模块，再补 `jackson-datatype-jsr310`。

### 7. 前端接入

#### 类型调整

扩展 `OnlineUser`：

```ts
interface OnlineUser {
  id: string;
  ipAddress: string;
  name: string;
  remarkName?: string | null;
  initials: string;
  joinedAt: Date;
  lastSeenAt: Date;
  lastHeartbeatAt?: Date | null;
  filesShared: number;
  status: "active" | "offline";
  hue: number;
  current: boolean;
}
```

`name` 映射自后端 `displayName`。

#### API 函数

在 `App.tsx` 内先局部定义，避免过早拆分文件：

```ts
async function fetchCurrentUser(): Promise<ApiUser>
async function fetchOnlineUsers(): Promise<ApiUser[]>
async function sendHeartbeat(): Promise<ApiUser>
async function updateCurrentUserRemark(remarkName: string): Promise<ApiUser>
```

#### 页面行为

- 初始化：
  - 调 `GET /api/users/current`
  - 调 `POST /api/users/current/heartbeat`
  - 调 `GET /api/users/online`
- 心跳：
  - `setInterval` 每 30 秒调 `POST /api/users/current/heartbeat`
  - 心跳成功后刷新在线用户列表
  - 组件卸载时清理 interval
- 在线用户列表：
  - 使用 `users` state，不再使用 `MOCK_USERS`
  - 顶部在线人数使用 `users.length`
  - `current=true` 的用户项展示编辑入口
- 备注编辑：
  - 点击当前用户项进入编辑态
  - 保存调用 `PUT /api/users/current/remark`
  - 成功后刷新当前用户和在线列表
  - 失败时显示错误提示

### 8. 测试方案

后端测试：

- `ClientIpResolverTests`
  - 默认忽略代理 Header
  - 启用代理 Header 后读取 `X-Forwarded-For`
  - `X-Forwarded-For` 多 IP 取第一个
- `UserControllerTests`
  - 首次访问创建用户
  - 同 IP 重复访问不重复创建
  - 心跳刷新 `lastHeartbeatAt`
  - 备注 trim 后保存
  - 超长备注返回 400
  - 清空备注恢复 IP 展示名
  - 在线列表只返回 5 分钟内有心跳的用户

前端验证：

- `npm run build`
- 页面初始化后在线用户来自后端接口
- 当前用户可编辑备注
- 非当前用户不可编辑
- 心跳每 30 秒发送

一体化验证：

- `mvn test`
- `mvn package -Pwith-frontend`
- 启动 jar 后访问 `/`、`/api/users/current`、`/api/users/online`

## 变更文件

| 文件 | 变更 |
| --- | --- |
| `FileShareServer/pom.xml` | 增加 JDBC/H2 依赖 |
| `FileShareServer/src/main/resources/application.yml` | 增加 datasource 和用户配置 |
| `FileShareServer/src/main/resources/schema.sql` | 新增 `fs_user` 表 |
| `FileShareServer/src/main/java/com/fileshare/server/user/*` | 新增用户识别、心跳、备注和在线列表实现 |
| `FileShareServer/src/test/java/com/fileshare/server/user/*` | 新增用户接口与 IP 解析测试 |
| `FileSharePortal/src/app/App.tsx` | 替换在线用户 mock，接入用户接口和心跳 |

## 风险与权衡

| 风险 | 影响 | 应对 |
| --- | --- | --- |
| 多用户共享同一出口 IP | 会被识别为同一用户 | 需求明确接受该限制 |
| 代理 Header 被伪造 | 用户身份被冒用 | 默认不信任代理 Header |
| 心跳失败 | 用户可能被判离线 | 前端下个周期继续重试 |
| H2 文件不可写 | 用户接口不可用 | 通过错误日志和接口错误暴露 |
| 前端单文件体积继续增大 | 后续维护成本增加 | 本需求先局部改造，后续再拆组件 |

## 任务拆分

### T1：后端引入 H2/JDBC 与用户表

目标：新增 H2 文件库、用户表初始化和配置项。

涉及文件：

- `FileShareServer/pom.xml`
- `FileShareServer/src/main/resources/application.yml`
- `FileShareServer/src/main/resources/schema.sql`
- `FileShareServer/src/main/java/com/fileshare/server/user/UserProperties.java`
- `FileShareServer/src/main/java/com/fileshare/server/user/UserRecord.java`

预期结果：

- 服务启动自动创建 `fs_user`。
- 数据库文件路径可配置。

### T2：实现后端用户接口

目标：实现 IP 识别、用户获取/创建、心跳、在线列表和备注修改。

涉及文件：

- `ClientIpResolver`
- `UserRepository`
- `UserService`
- `UserController`
- `UserResponse`
- `UpdateRemarkRequest`

预期结果：

- 四个 `/api/users/**` 接口符合 spec。

### T3：补充后端测试

目标：覆盖 IP 解析、用户创建、心跳、在线过滤、备注修改和超长备注校验。

涉及文件：

- `FileShareServer/src/test/java/com/fileshare/server/user/*`

预期结果：

- `mvn test` 通过。

### T4：前端接入用户接口与心跳

目标：用后端用户接口替换 `MOCK_USERS` 在线用户数据源。

涉及文件：

- `FileSharePortal/src/app/App.tsx`

预期结果：

- 页面初始化获取当前用户和在线用户。
- 每 30 秒发送心跳并刷新在线列表。

### T5：前端实现当前用户备注编辑

目标：只允许当前用户编辑自己的备注名，保存后刷新用户列表。

涉及文件：

- `FileSharePortal/src/app/App.tsx`

预期结果：

- 当前用户项可编辑。
- 非当前用户不可编辑。
- 超长或接口失败时有提示。

### T6：一体化构建与运行验收

目标：验证后端测试、前端构建、单 jar 运行和用户接口。

涉及命令：

- `mvn test`
- `npm run build`
- `mvn package -Pwith-frontend`

预期结果：

- 单 jar 启动后前端页面、用户接口、心跳和备注修改可用。

## 设计自检

- [x] 所有 spec 功能需求都有对应技术方案
- [x] 所有技术决策都有理由
- [x] 接口定义完整
- [x] 数据模型变更明确
- [x] 任务拆分覆盖全部设计内容
- [x] 任务总量与需求规模匹配
- [x] 无实现代码方法体
- [x] 已覆盖风险与验证方案
