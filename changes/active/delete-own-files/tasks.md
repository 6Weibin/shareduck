# Tasks: 手动删除自己上传的文件

> 来源: design.md
> 生成时间: 2026-05-25

## 任务清单

- [x] 【删除接口】(后端) 实现统一删除接口
  - 目标：提供 `DELETE /api/files/{fileId}`，仅上传者可删除公开或指定共享文件。
  - 涉及文件：`FileController.java`、`FileService.java`、`FileControllerTests.java`、`PrivateShareControllerTests.java`
  - 预期结果：204、403、404、实体缺失继续删除等行为被测试覆盖。

- [x] 【删除入口】(前端) 实现公共文件删除交互
  - 目标：公共文件列表仅本人上传文件显示删除按钮，删除成功后刷新列表和批量选择。
  - 涉及文件：`FileSharePortal/src/app/App.tsx`
  - 预期结果：公共文件删除调用统一接口，失败展示提示。

- [x] 【私有删除】(前端) 实现指定共享删除交互
  - 目标：指定共享消息仅本人发送文件显示删除按钮，删除成功后刷新会话和摘要。
  - 涉及文件：`FileSharePortal/src/app/App.tsx`
  - 预期结果：指定共享删除使用 `message.fileId`，失败展示提示。

- [x] 【联调测试】联调 + 回归验证
  - 目标：完成后端测试、前端构建、统一打包验证。
  - 涉及命令：`mvn test`、`npm run build`、`mvn package -Pwith-frontend`
  - 预期结果：构建测试通过，不影响上传、下载、批量下载、过期清理。
