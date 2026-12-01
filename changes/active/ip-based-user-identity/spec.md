# 基于 IP 的无登录用户识别规格

## 背景

文件共享系统是开放式系统，不要求用户登录。系统需要在无登录条件下识别访问者，并在在线用户列表中展示可理解的用户名称。当前前端在线用户来自 `MOCK_USERS`，后端没有用户数据库和用户接口。

## 功能需求

### FR1：访问系统时自动识别并记录当前 IP 用户

Given 用户访问前端页面
When 前端初始化调用当前用户接口
Then 后端必须获取该请求的客户端 IP
And 如果该 IP 不存在用户记录，则创建用户记录
And 如果该 IP 已存在用户记录，则读取该用户记录
And 每次调用都刷新该用户最近访问时间

验收标准：

- `GET /api/users/current` 返回 HTTP 200
- 首次访问的 IP 会写入本地数据库
- 再次访问同 IP 不创建重复记录
- 再次访问同 IP 会更新 `lastSeenAt`

### FR2：用户默认显示名为 IP 地址

Given 当前 IP 用户没有备注名
When 前端展示当前用户或在线用户列表
Then 用户名称必须显示该用户 IP 地址

验收标准：

- 用户记录 `remarkName` 为空时，接口返回的 `displayName` 等于 `ipAddress`
- 前端在线用户列表显示 `displayName`

### FR3：当前用户可以修改自己的备注名

Given 当前用户已被 IP 识别
When 当前用户在在线用户列表点击自己的用户项并提交备注名
Then 后端只修改当前请求 IP 对应用户的备注名
And 修改后该用户的 `displayName` 使用备注名
And 所有用户再次查询在线用户列表时看到该备注名

验收标准：

- `PUT /api/users/current/remark` 支持修改当前 IP 用户备注名
- 请求体备注名去除首尾空格后保存
- 备注名为空字符串时清空备注名，显示名恢复为 IP 地址
- 用户不能通过接口参数指定其他 IP 用户并修改其备注名

### FR4：在线用户列表来自后端数据库和心跳状态

Given 多个 IP 用户访问过系统
When 前端查询在线用户列表
Then 后端返回最近 5 分钟内收到过心跳的用户列表
And 每个用户包含 IP、显示名、备注名、是否当前用户、首次访问时间、最近访问时间、最近心跳时间和在线状态

验收标准：

- `GET /api/users/online` 返回 HTTP 200
- 返回列表只包含 `lastHeartbeatAt` 在在线阈值内的用户
- 返回列表按 `lastHeartbeatAt` 倒序排列
- 前端不再使用 `MOCK_USERS` 作为在线用户数据源
- 前端只允许编辑 `current=true` 的用户项

### FR5：在线状态由前端心跳控制

Given 用户页面仍在打开
When 前端按固定间隔调用心跳接口
Then 后端必须刷新当前 IP 用户的 `lastHeartbeatAt`
And 后端查询在线用户时，只把最近 5 分钟内收到心跳的用户视为在线
And 超过 5 分钟未收到心跳的用户视为离线，不出现在在线用户列表中

验收标准：

- 在线阈值默认为 5 分钟
- 前端心跳间隔默认为 30 秒
- `POST /api/users/current/heartbeat` 返回 HTTP 200
- 当前用户成功发送心跳后状态为 `active`
- 超过 5 分钟未收到某 IP 心跳时，该用户不出现在 `GET /api/users/online` 返回列表中
- 该阈值在后端配置中可调整

### FR6：IP 获取规则明确

Given 后端接收到用户请求
When 识别客户端 IP
Then 默认使用 `request.getRemoteAddr()`
And 仅当配置启用可信代理 Header 时，才允许从 `X-Forwarded-For` 或 `X-Real-IP` 读取 IP
And `X-Forwarded-For` 存在多个 IP 时取第一个非空 IP

验收标准：

- 默认配置不信任代理 Header
- 启用代理 Header 后，优先级为 `X-Forwarded-For`、`X-Real-IP`、`remoteAddr`
- IP 字符串保存前必须去除首尾空格

### FR7：数据本地持久化

Given 服务重启
When 使用同一个本地数据库文件
Then 已记录的 IP 用户和备注名必须保留

验收标准：

- 使用本地 H2 文件数据库
- 数据库文件路径可通过配置调整
- 服务启动时自动创建用户表

## 接口契约

### GET /api/users/current

响应字段：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | number | 用户记录 ID |
| `ipAddress` | string | 用户 IP |
| `remarkName` | string/null | 备注名 |
| `displayName` | string | 展示名，优先备注名，否则 IP |
| `current` | boolean | 是否当前用户，固定为 true |
| `firstSeenAt` | string | 首次访问时间 |
| `lastSeenAt` | string | 最近访问时间 |
| `lastHeartbeatAt` | string/null | 最近心跳时间 |
| `status` | string | `active` 或 `offline` |

### GET /api/users/online

响应为用户对象数组，字段同上；`current` 表示该列表项是否为当前请求 IP 用户。

### POST /api/users/current/heartbeat

行为：

- 根据当前请求 IP 获取或创建用户。
- 刷新当前用户的 `lastSeenAt` 和 `lastHeartbeatAt`。
- 返回更新后的当前用户对象。

### PUT /api/users/current/remark

请求体：

```json
{
  "remarkName": "会议室电脑"
}
```

响应：返回更新后的当前用户对象。

约束：

- `remarkName` 允许为空或空白字符串，表示清空备注。
- 去除首尾空格后最大长度 30 个字符。
- 超过 30 个字符返回 HTTP 400。

## 前端行为

- 页面初始化时调用 `GET /api/users/current` 和 `GET /api/users/online`。
- 页面初始化成功后立即调用一次 `POST /api/users/current/heartbeat`。
- 页面打开期间每 30 秒调用一次 `POST /api/users/current/heartbeat`。
- 页面关闭或网络中断后无需发送离线请求，由后端按 5 分钟心跳超时判定离线。
- 每次心跳成功后刷新在线用户列表，或至少按不超过 30 秒的间隔刷新在线用户列表。
- 在线用户列表展示 `displayName`。
- 当前用户项应有可编辑状态或编辑按钮。
- 非当前用户项不可编辑。
- 修改备注成功后刷新当前用户和在线用户列表。
- 接口失败时保留页面可用性，并显示空列表或错误提示，不恢复使用 mock 用户数据。

## 非功能需求

- 不实现登录、注册、权限、密码。
- 不新增远程数据库依赖。
- 继续支持 Java 8 与 Spring Boot 2.7.x。
- 前端 API 使用同源 `/api/**` 相对路径。
- 数据库初始化不得要求人工执行 SQL。

## 失败路径

| 场景 | 期望行为 |
| --- | --- |
| 备注名超过 30 字符 | 返回 HTTP 400，前端提示失败 |
| 数据库不可写 | 用户接口返回错误，后端日志记录原因 |
| 代理 Header 未启用 | 忽略 `X-Forwarded-For` 和 `X-Real-IP` |
| 在线用户接口失败 | 前端在线用户列表显示为空或错误状态 |
| 心跳接口失败 | 前端保留页面可用性，下次心跳周期继续重试 |
| 某 IP 超过 5 分钟未发送心跳 | 该用户从在线用户列表移除 |
| 清空备注名 | 后端保存空备注，`displayName` 恢复为 IP |

## 任务拆分

| 任务 | 内容 | 前端估算 | 后端估算 | QA估算 | 预期结果 |
| --- | --- | ---: | ---: | ---: | --- |
| T1 | 后端引入 H2/JDBC，新增用户表初始化、配置项和实体模型 | 0d | 0.5d | 0d | 服务启动后可自动创建并持久化 IP 用户 |
| T2 | 后端实现 IP 解析、当前用户获取/创建、心跳、在线用户查询、备注修改接口 | 0d | 1d | 0d | 四个 `/api/users/**` 接口符合契约 |
| T3 | 后端补充单元/接口测试，覆盖首次访问、重复访问、备注修改、代理 Header、心跳超时离线 | 0d | 0.5d | 0.5d | `mvn test` 覆盖核心行为 |
| T4 | 前端替换在线用户 mock 数据源，接入当前用户、心跳和在线列表接口 | 0.75d | 0d | 0d | 用户列表来自后端数据库并由心跳维持在线 |
| T5 | 前端实现当前用户备注编辑交互和失败提示 | 0.5d | 0d | 0.25d | 只能编辑自己的备注名，修改后列表刷新 |
| T6 | 一体化构建与运行验收 | 0d | 0.25d | 0.25d | `mvn package -Pwith-frontend` 后单 jar 可访问前端和用户接口 |

总估算：前端 1.25d，后端 2.25d，QA 1d，合计 4.5d。

## 验收清单

- [ ] 首次访问 `/api/users/current` 自动创建 IP 用户
- [ ] 同 IP 再次访问不创建重复用户
- [ ] 用户无备注时在线列表显示 IP 地址
- [ ] 当前用户可修改自己的备注名
- [ ] 修改备注后所有用户查询在线列表都看到备注名
- [ ] 清空备注后显示名恢复 IP
- [ ] 备注名超过 30 字符返回 HTTP 400
- [ ] 前端每 30 秒发送当前用户心跳
- [ ] 心跳成功后刷新当前用户 `lastHeartbeatAt`
- [ ] 超过 5 分钟未收到心跳的 IP 不出现在在线用户列表
- [ ] `/api/users/online` 按最近心跳时间倒序返回
- [ ] 默认不信任代理 Header
- [ ] 启用配置后可按 Header 识别 IP
- [ ] 前端在线用户列表不再使用 `MOCK_USERS`
- [ ] 单 jar 一体化部署后前端和用户接口均可访问
