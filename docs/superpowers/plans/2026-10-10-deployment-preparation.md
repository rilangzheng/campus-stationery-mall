# 单机部署准备实施计划

目标：按02号开发文档既定Nginx/Spring Boot/MySQL同机方案补齐文件和文档。用户确认没有服务器/域名，先完成部署准备；实际发布不在本步。

文件：deploy/nginx.conf.example（HTTPS、SPA与同源代理）；campus-stationery.service（后台运行、环境文件、数据目录）；backend.env.example（无真实凭据）；backup.sh（停服后一致备份数据库与图片）；tools/build_release.py（白名单打包、校验清单）；33号部署文档与34号准备验证报告。

- [x] 白名单打包测试观察缺失工具失败，实现工具及配置；输出忽略目录.local/releases。
- [x] prod识别loopback代理HTTPS，保留Secure Cookie；测试构建。
- [x] 实际Nginx语法及本地HTTPS反代验证，shell语法校验；systemd服务器运行尚未验证。
- [x] 完成文档、证据、Git提交推送，给出资源准备建议。

执行方式：当前会话inline，按executing-plans执行；一次最终只读复核。Ruling：依据既定架构和用户本次确认做准备，不引入Docker/云资源/公开账户；发布包不含数据、密码、依赖缓存，生成产物不进Git。已有main逐步提交和push遵循用户AGENTS规则。

执行结果：4项工具测试、124项后端测试、63模块构建通过；真实Nginx -t、本地HTTPS14项检查与Bash -n通过。复核发现冷认证缺参，临时账号重现失败后修复验证成功；ZIP权限另补失败测试后通过。Linux服务/备份恢复/公网/真实邮箱均未验收。
