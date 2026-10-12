# 校园商城前端

管理员分类及商品管理已接入`/admin/categories`和`/admin/products`，支持商品新增、编辑、上下架、库存冲突核对与分页筛选。使用见[分类报告](../docs/20-管理员分类管理验证报告.md)、[商品前端报告](../docs/22-管理员商品前端验证报告.md)。图片上传与预览已实现，选择后自动上传，保存商品才应用；清除也需保存。见[图片前端报告](../docs/24-商品图片前端验证报告.md)。管理员订单列表/详情/发货已实现，见[管理订单使用步骤](../docs/26-管理员订单前端验证报告.md)。顾客确认收货已接入，见[使用与验证步骤](../docs/28-确认收货前端验证报告.md)。发货邮件和管理员失败重试已实现，本机项目完成一次QQ邮箱真实收件验收，见[邮件验收记录](../docs/49-QQ邮箱真实收件验收.md)。

已实现商品浏览、账户、购物车、订单确认、本人订单列表/详情及模拟支付/取消。页面调用真实后端，不内置演示商品数组。商品图片为空时显示占位图。阅读顺序见[账户前端报告](../docs/13-账户前端验证报告.md)、[购物车前端报告](../docs/15-购物车前端验证报告.md)、[订单前端报告](../docs/17-订单前端验证报告.md)和[订单状态前端报告](../docs/19-订单状态前端验证报告.md)。

## 本地使用

需要 Node.js 22.12+ 或本次验证使用的 24.15.0。依赖固定为 Vue 3.5.43、Vue Router 4.6.4、Vite 8.3.4、Vue 插件 6.0.9，完整依赖锁定在 package-lock.json。参考 [Vue 官方指南](https://vuejs.org/guide/quick-start.html)和 [Vite 官方指南](https://vite.dev/guide/)。

在第一个 PowerShell 终端启动后端：

```powershell
cd .
python tools/dev_backend.py run
```

在第二个终端启动前端：

```powershell
cd frontend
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

订单状态阶段21项前端测试涵盖商品、账户、购物车、订单重试/刷新恢复/身份隔离/重复点击/Vue响应式数据序列化，以及订单筛选和操作结果不确定时的核对。分类阶段23项，商品管理阶段26项。实际浏览器验证见各阶段报告。

订单使用步骤：注册登录→加入购物车→勾选可结算商品→去确认订单→填写收货人、11位手机号及校园地址→提交订单→查看详情。编辑数量后须点击更新再结算。创建失败且结果不确定时，保持原订单信息并点击重试；当前标签页刷新也能恢复待确认请求。导航“我的订单”可分页和按状态筛选，在待付款详情点击“确认模拟支付”，或“取消订单”后确认取消。模拟支付无真实扣款；付款/取消失败时重新GET核对状态，查询也失败则要求重新加载，不以点击当作成功。

待确认订单请求使用按账号区分的sessionStorage，包含商品预览、收货信息和requestKey，供本标签页刷新重试；成功、400/401/409失败或身份变化后清除。未保存密码、Cookie、CSRF。关闭标签页会结束该会话存储；清除浏览器存储会丢失本地恢复信息。

阅读入口：`src/views/order/CheckoutView.vue`表单和请求生命周期、`checkout.js`持久化重试、`OrdersView.vue`列表、`OrderDetailView.vue`本人快照和状态操作、`lifecycle.js`失败结果核对；后台见`src/views/admin/CategoriesView.vue`、`ProductsView.vue`和`productForm.js`。图片入口另见src/api/productImages.js与ProductsView.vue；管理员订单入口为src/views/admin/OrdersView.vue、OrderDetailView.vue及src/api/adminOrders.js。确认收货入口仍在顾客OrderDetailView.vue，通知发送及重试已实现，详情页可查看发送状态；统计入口为StatisticsView.vue。

2026-10-11 重新验证：124项后端测试、34项前端测试及生产构建通过；桌面和390px视口的主要操作流程见[验收矩阵](../docs/48-功能复验与仓库检查.md)。本地邮件工具和配置见[31号报告](../docs/31-邮件发送与重试验证报告.md)。线上部署已有阶段记录，用户确认商品页正常；2026-10-12 本机项目QQ邮箱真实收件验收通过，线上SMTP配置仍待独立验证。
