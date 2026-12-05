# Campus Stationery Mall · 校园文具商城

面向校园学习场景的单商家商城，提供商品浏览、购物车、订单处理与后台管理。采用 Vue 3 与 Spring Boot 前后端分离架构，使用 MySQL 持久化业务数据，支持 Nginx 同源部署。

完整流程：**注册登录 → 浏览商品 → 购物车 → 下单 → 模拟支付 → 管理员发货 → 邮件通知 → 确认收货**。

> 支付采用模拟方式，无真实扣款。邮件通过 SMTP 发送；本地捕获及一次 QQ 邮箱真实收件已验证，各部署环境仍需自行配置并验证收件。

## 在线演示

[访问校园文具商城](https://mall.leozlab.cn/products)

可直接浏览、搜索商品；购物车和订单功能需要注册并登录顾客账号。支付为模拟支付，无真实扣款。管理功能需要管理员权限。

## 页面预览

以下为 **2026-10-22 线上版本**的真实页面截图，未合成界面或修改图中文字。管理页与购物车中的账号、商品为临时验收资料，已在验证后清理；统计页保留实际空数据。

**商品目录**

![商品目录：品牌横幅、分类与搜索](docs/acceptance/visual-catalog-20261022.png)

<details>
<summary>查看更多：商品管理、销售统计与手机购物车</summary>

**商品管理**

分类筛选、商品编辑和列表采用统一布局，支持图片上传及上下架。

![商品管理：编辑表单与筛选列表](docs/acceptance/visual-admin-product-20261022.png)

**销售统计**

按付款日期展示订单数、模拟销售额和商品销量；没有交易时显示空数据。

![销售统计：日期筛选、指标与空状态](docs/acceptance/visual-statistics-20261022.png)

**手机购物车**

窄屏下商品信息、数量操作及结算区域纵向排列。以下为手机视口截图的可见区域。

<img src="docs/acceptance/visual-cart-20261022.png" alt="手机购物车：商品卡片与数量操作" width="280">

</details>

截图来源与历史版本说明见 [截图索引](docs/screenshots/README.md)，本轮操作及数据清理见 [页面验收记录](docs/56-商城文案与视觉统一.md)。

## 功能

| 顾客端 | 管理端 |
|---|---|
| 注册、登录、退出、刷新恢复登录状态 | 分类与商品的新增、查询、修改、删除 |
| 分类筛选、关键词搜索、分页、商品详情 | 商品上下架、库存维护、图片上传 |
| 购物车添加、数量修改、删除、勾选结算 | 订单查询、详情、取消待付款订单、发货 |
| 收货信息填写、订单创建与模拟支付 | 邮件任务状态查询、失败重试 |
| 订单历史、状态筛选、取消与确认收货 | 按日期查询付款订单数、销售额及销量排行 |
| 发货邮件可直达订单详情 | 客户搜索、商品浏览记录和购买记录 |

## 实现要点

- **库存与订单事务**：下单时保存订单和明细、扣减库存、清理结算商品；取消待付款订单恢复库存。购物车不预占库存。
- **请求幂等与状态机**：请求键防止重复下单；付款、取消、发货、收货校验合法状态，重复操作不重复产生业务副作用。
- **订单快照**：保存购买时的名称、规格与价格，商品后续修改不影响历史订单。
- **身份与权限**：Session/Cookie 登录、BCrypt 密码哈希、CSRF 校验，以及角色和资源归属检查。
- **库存编辑冲突处理**：管理员提交读取时的库存值，后端在行锁内比较，拒绝覆盖已变化的库存。
- **持久化邮件任务**：发货与通知任务入库同事务，独立工作器发送、重试与恢复；邮件失败不撤销发货。超时情况下可能重复投递。
- **图片处理**：校验图片内容、限制大小、解码后重新编码并随机命名，文件独立于发布目录保存。

## 技术栈

| 层次 | 技术 |
|---|---|
| 前端 | Vue 3、Vue Router、Vite、JavaScript、CSS |
| 后端 | Java 17、Spring Boot 3、Spring MVC、Spring Security |
| 数据访问 | MyBatis、MySQL 8、InnoDB |
| 邮件 | Spring Mail、SMTP、本地邮件捕获工具 |
| 部署 | Nginx、systemd、HTTPS、证书续期钩子 |
| 验证 | Spring Boot Test、真实 MySQL 集成测试、Node.js Test Runner、HTTP 验证脚本 |

具体依赖版本锁定在 `backend/pom.xml` 与 `frontend/package-lock.json`。

## 架构

```mermaid
flowchart TD
    Browser[浏览器 · Vue] -->|HTTPS| Nginx[Nginx]
    Nginx --> Static[前端静态资源]
    Nginx -->|API 反向代理| Backend[Spring Boot · 内嵌 Tomcat]
    Backend --> Controller[Controller · 请求与响应]
    Controller --> Service[Service · 业务与事务]
    Service --> Mapper[MyBatis Mapper]
    Mapper --> Database[(MySQL)]
    Backend --> Worker[邮件任务工作器]
    Worker --> Database
    Worker --> SMTP[SMTP 服务]
```

后端按账户、商品、购物车、订单、通知、统计和客户活动划分模块，模块内采用 Controller → Service → Mapper 分层。开发期由 Vite 代理 `/api` 和 `/media`，生产环境由 Nginx 统一提供同源入口。

## 项目结构

```text
backend/       Spring Boot 后端、配置与测试
frontend/      Vue 页面、接口封装、样式与测试
database/      建表 SQL、迁移与商品演示数据
deploy/        Nginx、systemd、环境配置示例与备份脚本
tools/         本地运行、邮件捕获、验证与发布包工具
docs/          需求、设计、接口、部署与验证文档
```

数据层包含用户、分类、商品、购物车项、订单、订单明细、邮件通知和顾客浏览记录共 8 张表。购买记录从已付款订单生成。演示数据提供 5 个分类和 18 件商品。

## 本地运行

环境：Java 17、Maven、MySQL 8、Python 3、Node.js 22.12+、npm。以下命令均从项目根目录执行，本地脚本主要在 Windows 环境验证。

确保 `java`、`mvn`、`mysql` 位于 PATH，`mysqld` 与 `mysql` 在同一安装目录。脚本在 `.local/mysql-dev` 创建独立 MySQL 实例，首次初始化演示数据，后续保留数据。

**终端一：构建、测试并启动后端**

```powershell
python tools/dev_backend.py test
python tools/dev_backend.py run
```

**终端二：安装依赖并启动前端**

```powershell
npm --prefix frontend ci
npm --prefix frontend run dev
```

访问 [本地商城](http://127.0.0.1:5173/products)，后端默认监听 `127.0.0.1:18080`。停止前台进程使用 Ctrl+C，数据库数据保留。

顾客通过页面注册。后端运行时，可在另一终端执行 `python tools/dev_admin.py`，按交互提示创建**本地管理员**；该工具不用于远程服务器。

本地邮件测试可运行 `python tools/dev_mailbox.py`，在启动后端前设置 `$env:SMTP_ENABLED='true'`。捕获邮箱位于 [本地邮件查看器](http://127.0.0.1:8025)，不会向外部邮箱投递。

更详细的环境配置见 [后端运行说明](backend/README.md) 和 [前端运行说明](frontend/README.md)。

## 验证与构建

```powershell
# 后端测试、打包及本地订单生命周期 HTTP 验证
python tools/dev_backend.py verify-lifecycle

# 前端测试与生产构建
npm --prefix frontend test
npm --prefix frontend run build
```

验证脚本使用独立测试数据库。重新打包前应停止本项目正在运行的后端。

已有阶段记录包含 124 项后端测试、34 项前端测试及 65 项云端业务接口检查通过。这些是对应阶段的验证结果，不代表每次提交均重新执行完整测试；详细范围及限制见 [功能验收记录](docs/32-完整功能验收报告.md)。

2026-10-11 重新运行后端、前端及工具测试，并验证桌面/390px视口的主要页面操作、本地 SMTP 成功与失败重试、隔离数据库与图片恢复。结果与待验收项见 [本地复验矩阵](docs/48-功能复验与仓库检查.md)。

2026-10-12 完成项目发货通知的 QQ SMTP 发送与真实收件验收：一次发送尝试，用户确认收到且中文正文正常。范围和隐私处理见 [真实邮件验收](docs/49-QQ邮箱真实收件验收.md)。

2026-10-22 前端 37 项测试及生产构建通过；线上完成注册登录、购物车、分类与商品增删改、图片上传、上下架、订单取消及相关页面检查。验证范围、清理和限制见 [页面验收记录](docs/56-商城文案与视觉统一.md)。此前模拟支付、发货与确认收货的线上结果见 [购买流程复验](docs/54-线上购买主流程复验.md)。

2026-12-04 本地复验客户管理、浏览和购买记录，以及邮件直达订单的确认收货流程。接口覆盖、自动化测试与浏览器验证见[接口文档验收记录](docs/04-接口文档.md#11-联调顺序与验收记录)。

## 部署与配置

`deploy/` 提供 Nginx、systemd、环境变量模板、备份脚本和证书续期钩子；`python tools/build_release.py` 生成包含校验清单的发布包，输出到 `.local/releases`。

生产环境通过环境变量配置数据库、SMTP、模拟支付和上传目录。将 `PUBLIC_SITE_URL` 设置为商城 HTTPS 根地址后，新发货邮件会带订单详情链接。已有数据库在升级前执行 [客户活动迁移](database/003-customer-product-views.sql)。数据库及后端监听内网，Nginx 提供静态资源、API 反向代理和 HTTPS。数据库与图片独立于版本目录持久保存。

发布包、数据库数据、上传文件、依赖缓存、日志及真实配置不提交 Git。仓库只提供配置示例；部署时需自行替换域名、路径和凭据。操作步骤见 [部署说明](docs/33-部署准备与上线操作.md)。

## 设计文档

- [需求与业务边界](docs/01-需求文档.md)
- [开发设计与模块职责](docs/02-开发文档.md)
- [数据库设计](docs/03-数据库设计.md)
- [接口契约](docs/04-接口文档.md)
- [商品演示数据](docs/06-商品演示数据说明.md)
- [后端目录结构](docs/07-后端文件架构.md)

## 许可证

本项目源码采用 [MIT 许可证](LICENSE)。第三方依赖适用其各自的许可证。
