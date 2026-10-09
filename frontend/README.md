# 校园商城前端

已实现商品浏览、账户及购物车。页面调用真实后端，不内置演示商品数组。商品图片为空时显示占位图。阅读顺序见[账户前端报告](../docs/13-账户前端验证报告.md)和[购物车前端报告](../docs/15-购物车前端验证报告.md)。

## 本地使用

需要 Node.js 22.12+ 或本次验证使用的 24.15.0。依赖固定为 Vue 3.5.43、Vue Router 4.6.4、Vite 8.3.4、Vue 插件 6.0.9，完整依赖锁定在 package-lock.json。参考 [Vue 官方指南](https://vuejs.org/guide/quick-start.html)和 [Vite 官方指南](https://vite.dev/guide/)。

在第一个 PowerShell 终端启动后端：

```powershell
cd <PROJECT_ROOT>
python tools/dev_backend.py run
```

在第二个终端启动前端：

```powershell
cd <PROJECT_ROOT>\frontend
npm ci
npm run dev
```

打开 http://127.0.0.1:5173/products。若当前演示已经运行，无须重复启动。停止两个终端时分别按 Ctrl+C；后端脚本保留数据库数据。

前端 /api 由 Vite 代理到 http://127.0.0.1:18080。不同后端端口可在启动前设置 `$env:BACKEND_URL`。这是本地开发代理，`npm run preview` 仅用于查看构建产物，生产环境需要另配同源 /api 代理及 SPA 路由回退。

## 学习入口

1. [CatalogView.vue](src/views/shop/CatalogView.vue)：搜索表单和分类按钮修改路由参数，监听参数变化后请求商品。
2. [catalog.js](src/api/catalog.js)：将筛选条件编码成 API 查询参数；保持 ID 字符串。
3. [request.js](src/api/request.js)：集中处理 Cookie、取消请求、HTTP 与网络错误。
4. [ProductCard.vue](src/components/ProductCard.vue)：展示后端返回数据，点击后进入详情。
5. [ProductView.vue](src/views/shop/ProductView.vue)：加载单件商品，返回列表时保留筛选条件。
6. [vite.config.js](vite.config.js)：浏览器 → Vite /api 代理 → Spring Boot → MySQL。

```powershell
npm test
npm run build
```

12项前端测试涵盖商品、账户、购物车金额/数量、PATCH/DELETE、401身份和安全返回路径。实际浏览器验证见[商品](../docs/10-商品前端验证报告.md)、[账户](../docs/13-账户前端验证报告.md)与[购物车](../docs/15-购物车前端验证报告.md)报告。
