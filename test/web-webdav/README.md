# WebDAV 请求回归

在仓库根目录使用 Node.js 18+ 运行，无需安装依赖：

```powershell
node test/web-webdav/request.test.cjs
# Windows 启动器集成测试
node test/web-webdav/launcher.test.cjs
```

请求测试读取 Web 端实际请求与诊断函数，使用模拟 fetch。启动器测试使用 Windows PowerShell、临时回环端口和不开放 CORS 的模拟 WebDAV 服务。两组测试均使用假凭据。

覆盖 #131：HTTPS 页面请求 HTTP WebDAV 时确实调用 fetch；成功响应正常返回；网络失败只推断可能的混合内容拦截；超时和 HTTP 状态码保持原有诊断；定时器在各路径均清理。

覆盖 #149：本地页面使用同源启动器，保留鉴权状态，能建目录、上传和原样下载备份。启动器拒绝其他来源和未用到的方法，向浏览器丢弃远端 Cookie 和重定向地址。
