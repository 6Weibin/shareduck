# FileShareServer 部署说明

by AI.Coding：此发布包用于将前端页面和后端服务作为一个 Spring Boot 服务部署运行。

## 环境要求

- JDK 1.8 或更高版本
- 服务器开放 `config/application.yml` 中配置的端口，默认 `8080`

## 目录说明

```text
file-share-server-deploy/
├── bin/
│   ├── start.sh
│   ├── stop.sh
│   └── status.sh
├── config/
│   └── application.yml
├── data/
│   └── uploads/
├── logs/
├── file-share-server.jar
└── README.md
```

## 启动与停止

```bash
cd file-share-server-deploy
bin/start.sh
bin/status.sh
bin/stop.sh
```

## 访问地址

启动后访问：

```text
http://服务器IP:8080/
```

## 常用配置

部署前可修改 `config/application.yml`：

- `server.port`：服务端口
- `spring.datasource.url`：H2 数据库文件位置，默认写入 `./data/fileshare`
- `fileshare.file.storage-dir`：上传文件保存目录，默认 `./data/uploads`
- `fileshare.file.max-size`：单个上传文件大小限制
- `fileshare.file.allowed-extensions`：允许上传的文件扩展名
- `fileshare.file.public-retention-minutes`：公开共享文件有效期，当前默认 `7200` 分钟
- `fileshare.file.private-retention-minutes`：指定共享文件与文本消息有效期，当前默认 `21600` 分钟
- `fileshare.user.offline-removal-days`：用户离线超过该天数后从用户列表移除，默认 `5` 天
- `fileshare.user.trust-proxy-headers`：部署在 Nginx 等反向代理后必须置为 `true`；同时需把 `/ws` 的 Upgrade 请求转发到后端

## 数据与日志

- 业务数据：`data/fileshare.mv.db`
- 上传文件：`data/uploads/`
- 运行日志：`logs/file-share-server.log`

升级部署时建议先执行 `bin/stop.sh`，备份 `data/` 目录后再替换 `file-share-server.jar`。
