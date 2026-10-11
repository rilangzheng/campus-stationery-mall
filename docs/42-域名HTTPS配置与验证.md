# 域名 HTTPS 配置与验证

日期：2026-10-11。

## 已执行

用户已授权直接 SSH 部署。商城域名 mall.leozlab.cn 从本机与云服务器均解析至指定公网 IPv4。用户反馈实名认证及 ICP 备案已通过；此为用户提供的状态，不代表助手查看了官方账号或备案号。

通过 Ubuntu 软件包安装 Certbot 2.9.0，使用 HTTP-01 webroot /var/www/acme 验证并申请 Let's Encrypt 免费正式证书。未收到用户邮箱，Certbot 账户未填写邮箱；自动续期由服务器计时器执行，不依赖邮件提醒。证书私钥和账户密钥仅保存在服务器，未读取或提交到 Git。

证书包含 mall.leozlab.cn，签发者 Let's Encrypt YE2，当前到期时间 UTC 2027-01-09 03:43:34，即北京时间 2027-01-09 11:43:34。未来以实际续期后的证书为准。

## Nginx 与续期

实际域名站点 /etc/nginx/conf.d/campus-stationery.conf 由 deploy/nginx.conf.example 替换占位符生成。80 保留 ACME 路径并跳转 HTTPS；443 提供前端与反向代理。已执行 nginx -t 并重载，服务器本机正常验证证书链和域名的 HTTPS 请求成功。

原 IP 预览配置及 ACME 引导配置保存在 /etc/nginx/campus-preview-backup-20261011。因公网 443 尚待放行核对，暂时保留单独 server_name 为公网 IP 的预览配置，以便继续商品浏览；不关闭 Secure Cookie。后续公网 HTTPS 验收后再停用 IP 预览。

新增 deploy/certbot-nginx-renew-hook.sh，部署为 root 所有、0750 的 /etc/letsencrypt/renewal-hooks/deploy/campus-nginx-reload；成功续期后先 nginx -t，再重载 Nginx。certbot.timer 已启用并处于 active。发布工具白名单已纳入此钩子，4 项发布包测试通过；既有云端应用 JAR 未重新替换。

首次 certbot renew --dry-run 的一个 secondary validation 节点连接超时，失败；检查 Nginx 日志发现其他验证请求已返回 200。一次有限重试成功，并实际运行 deploy hook。nginx -t 把诊断写到标准错误，Certbot 显示 hook error output 文本，但重试命令退出 0 且报告全部模拟续期成功。测试证书未替换正式证书。

首次 ACME 公网预检查曾返回 403；对比本机与公网请求、日志确认首个请求命中重载切换中的旧 IP 预览规则，后续相同 URL 返回 200 且内容匹配。未通过修改应用权限或关掉 TLS 验证处理。

## 证据与限制

见 [HTTPS 准备验证 JSON](evidence/cloud-https-preparation.json)。服务器端使用 loopback 连接且保持 mall.leozlab.cn 域名与正常 TLS 校验，共 11 项检查通过：页面和商品详情刷新、登录页面、分类及商品接口、缺失资源、匿名 me 拒绝、CSRF 接口和 HTTP 301 跳转。分类数 5、公开商品 total 16；会话 Cookie 含 Secure、HttpOnly、SameSite=Lax，未保存 Cookie 值或 CSRF token。

首次从开发机公网访问 HTTPS 超时。已确认 Nginx 监听 0.0.0.0:443，Ubuntu UFW inactive；用户随后确认控制台尚无 443 规则，按指引添加并反馈“已开放”。此后公网 HTTPS 实际连通，防火墙规则内容未由助手读取。

开放后实际通过 13 项公网检查：正常证书链及域名校验、TLSv1.3、页面与刷新路由、商品接口、匿名身份拒绝、Secure/HttpOnly/SameSite=Lax Cookie、缺失资源、JS/CSS 缓存及 HTTP 301 跳转。证据见 [公网 HTTPS 验证 JSON](evidence/cloud-https-public.json)。未使用跳过证书验证的参数。

验证后已将临时 IP 预览配置移入原备份目录的 preview.retired.conf，nginx -t 及重载成功。再次实际核对域名 HTTPS 商品页 200，IP HTTP 商品页 301 跳转至正式域名。三个服务 nginx、campus-stationery、certbot.timer 均 active，数据库和后端仍仅监听本机。

当前未创建生产测试账号或订单，完整注册、登录、购物车、订单和管理员流程尚未进行实际 HTTPS 验收。
