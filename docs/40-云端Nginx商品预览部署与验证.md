# 云端 Nginx 商品预览部署与验证

日期：2026-10-11。

## 本步结果

用户授权直接 SSH 部署后，已安装 Nginx HTTP 商品预览站点，前端页面与只读商品接口可以通过服务器公网访问。访问入口：http://<SERVER_IP>/products。本步不是完整 HTTPS 上线，未验收生产登录、购物车写入、下单或支付，不修改后端 Secure Cookie 配置。

## 修改与回退

新增仓库模板 deploy/nginx-http-preview.conf.example，将服务器地址占位符替换后上传。云端配置为 /etc/nginx/conf.d/campus-stationery-preview.conf，前端根目录为 /opt/campus-stationery/current/frontend，/api 和 /media 保留 URI 转发至本机 18080。静态资源使用缓存，SPA 路由刷新回退 index.html，缺失资源不回退网页。代理覆盖转发头、关闭写请求自动重放。

安装前已实际核对：conf.d 为空，sites-enabled 仅有指向发行版默认站点的 default 链接。原默认链接和站点文件已备份到 /etc/nginx/campus-preview-backup-20261011（root 专用目录），仅移除启用链接，未删除原 sites-available/default 文件。

已运行 nginx -t 通过，再重载 nginx，服务 active。安装脚本包含语法校验失败时恢复默认站点的分支；本次校验成功，未执行故障恢复。以后启用正式 HTTPS 站点时先备份、停用此临时配置并验证新配置，避免重复站点；不能把未执行的回退记作成功。

## 实际验证

证据见 [Nginx 商品预览验证 JSON](evidence/cloud-nginx-preview.json)。

- 服务器通过 Nginx 请求：/、/products、/products/105 均 HTTP 200。
- /api/categories HTTP 200，返回 5 个分类。
- /api/products?page=1&size=1 HTTP 200，total=16；/api/products/105 HTTP 200。
- 构建 HTML 引用的 JavaScript 和 CSS 均 HTTP 200，含 immutable 缓存响应头。
- 缺失静态 JS 和商品图片 HTTP 404；/.env HTTP 403。
- 未登录访问未知 API 由后端安全规则返回 HTTP 401，不回退 SPA。首次验证对该路径错误预期 404，按实际保护规则校正预期后重新验证；没有修改应用安全行为。
- 本机不使用代理直接请求服务器公网 /products、分类和商品列表，均 HTTP 200，分类和商品数量符合预期。

共 12 项服务器 HTTP 检查、3 项外部 HTTP 检查通过。这里验证了响应、路由、资源和接口数据，未进行真实浏览器完整交互验收，也不能据此保证用户所在网络的访问速度。

数据库未重复初始化，后端继续仅监听 loopback。域名、HTTPS、证书续期、完整登录及订单业务流程尚待配置和验收。
