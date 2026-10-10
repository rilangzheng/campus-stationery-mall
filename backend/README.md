# 校园文具与学习用品商城后端

当前已实现公开商品、账户、购物车、订单创建/列表/模拟支付/取消、管理员分类与商品维护。商品图片上传与公开读取已实现；管理员订单查询、详情与发货已实现，发货同时创建待发送通知任务；顾客确认收货已实现；商品删除、管理员取消、邮件发送及重试均已实现，本地SMTP验证通过，真实邮箱稍后配置。各阶段报告见根目录README。

商品管理支持包含下架的分页/搜索/分类/状态筛选、GET管理详情、POST新增及PATCH修改。库存修改附expectedStock，商品行锁后比较，过期库存409；普通编辑不提交stock。整套94项测试及25项实际HTTP检查通过，见[商品后端报告](../docs/21-管理员商品后端验证报告.md)。

购物车完整验证：`python tools/dev_backend.py verify-cart`，64项自动测试、39项实际运行检查通过。脚本清理测试购物车及账号，保留数据库数据。

历史账户验证：`python tools/dev_backend.py verify-auth`，49项自动测试、30项实际运行检查通过。HTTP账号仅写独立测试库，结束清理临时账号及验证进程；凭据不保存到证据。重打包前先停止正在运行的本项目JAR。下文商品阶段37项结果属于历史报告。

## 技术与阅读入口

- JDK 17、Maven、Spring Boot 3.5.16、MyBatis Starter 3.0.5、MySQL 8。
- [文件架构](../docs/07-后端文件架构.md)、[数据库设计](../docs/03-数据库设计.md)、[接口契约](../docs/04-接口文档.md)。
- `StationeryApplication.java`负责启动；`application.yml`负责数据库与公共配置。
- `SecurityConfig.java`控制公开读取、角色和CSRF；`ErrorResponse.java`定义错误JSON。
- `DatabaseConnectionCheck.java`启动时执行SELECT 1，连接失败会使启动失败。
- MyBatisConfig按@Mapper扫描接口，resources/mapper/catalog存放商品和分类XML；Controller → Service → Mapper → XML是查询阅读顺序。

Spring Boot 3.5与JDK 17的要求见[官方系统要求](https://docs.spring.io/spring-boot/3.5/system-requirements.html)，MyBatis Starter 3.0.x支持Boot 3.2—3.5见[官方兼容说明](https://github.com/mybatis/spring-boot-starter)。两个固定版本已核对Maven Central可获取，不自动追随新版。

## 推荐本地使用步骤

以下命令从项目根目录`<PROJECT_ROOT>`执行，需要java、mvn、mysql可用，mysqld与mysql在同一安装目录。

1. 构建、测试、验证启动（验证结束自动停止本次数据库与应用）：

```powershell
python tools/dev_backend.py verify
```

2. 启动已打包的后端，在当前终端持续运行：

```powershell
python tools/dev_backend.py run
```

看到“数据库连接验证成功”后说明数据库已实际连接。默认地址`http://127.0.0.1:18080`，Ctrl+C退出。商品查询、账户、购物车、订单与管理员分类/商品已实现。管理访问401表示需要管理员登录。

3. 如只需要准备数据库或执行测试：

```powershell
python tools/dev_backend.py prepare
python tools/dev_backend.py test
python tools/dev_backend.py stop-db
```

prepare/test结束后私有数据库会保留运行，stop-db只停止本项目实例，不删除数据。verify/run退出时停止私有数据库。首次使用会初始化数据，后续不会重导入商品覆盖库存。

## 数据与密钥存放

- `.local/mysql-dev/data/`：私有MySQL数据，只监听127.0.0.1随机端口，与现有服务分开。
- `.local/mysql-dev/credentials.json`：首次生成的本地随机数据库凭据，禁止提交或截图公开。
- `.local/maven-repository/`：项目依赖缓存。
- `.local/backend-startup.log`：打包应用的启动验证日志。
- `docs/evidence/backend-foundation.json`：历史初始化证据；`backend-catalog.json`为最新商品查询HTTP证据。

开发库campus_stationery、测试库campus_stationery_test分别导入7张表、5分类和18商品。应用使用stationery_app，开发库只有SELECT/INSERT/UPDATE/DELETE权限，测试库允许测试所需DDL。root仅用于本地初始化和停止实例，不作为应用账户。

本地JDBC允许loopback连接的公钥获取并关闭SSL，仅适用于本项目本地实例；上线时须另配数据库传输与凭据，不能照抄开发URL。

## 手动使用自己的MySQL

准备独立开发库和测试库并导入SQL，按`.env.example`设置环境变量。该模板不会自动加载。

```powershell
$env:DB_URL = 'jdbc:mysql://127.0.0.1:3306/campus_stationery?connectionTimeZone=Asia/Shanghai'
$env:DB_USERNAME = 'stationery_app'
# 在当前终端配置DB_PASSWORD，不写进公开文档或命令历史。
$env:SPRING_PROFILES_ACTIVE = 'local'
Set-Location <PROJECT_ROOT>/backend
mvn spring-boot:run
```

完整测试还必须配置TEST_DB_URL、TEST_DB_USERNAME、TEST_DB_PASSWORD；缺失时真实数据库测试会失败，不跳过或改用H2。推荐辅助脚本自动传入环境变量，避免手工接触密码。

## 已有测试的含义

- FoundationWebTest：6项，公开读取、401 JSON、顾客拒绝管理、未知入口拒绝、CSRF拒绝/允许。
- JsonContractTest：3项，拒绝未知字段、浮点数转整数和字符串转整数。
- DatabaseBootstrapTest：1项，在真实MySQL测试库确认数据库、分类和商品记录。
- CatalogIntegrationTest：27项，真实MySQL查询、分页、分类搜索、金额/时区、非法参数、特殊字符和下架隐藏。
- verify额外启动打包JAR，验证开发库连接以及10个实际HTTP商品/安全响应；共37项自动测试和11项运行检查。

Web测试中的ProbeController及模拟用户仅位于测试源码，不进入生产JAR，不等于已完成商品或登录模块。

## 订单创建验证

```powershell
python tools/dev_backend.py verify-order
```

执行整套真实MySQL测试并启动打包JAR，以真实Cookie/CSRF验证购物车→订单→重试→详情。使用独立测试库；完成或失败时清理本次临时账户的订单/明细/购物车，并按其待付款订单明细恢复库存，然后停止验证进程。证据见`docs/evidence/backend-order.json`，说明见`docs/16-订单创建后端验证报告.md`。订单接口要求顾客身份，创建还要求CSRF；金额不可由客户端指定。

## 订单列表、模拟支付及取消

```powershell
python tools/dev_backend.py verify-lifecycle
```

GET /api/orders支持page、size和status，仅本人订单；POST /api/orders/{id}/mock-payment和/cancel输入必须是空对象且携带CSRF。列表不返回收货信息。配置payment.mode从PAYMENT_MODE读取，local默认mock，其他配置默认disabled；只有mock启用模拟支付，否则接口404，allowedActions仅允许取消。没有真实支付渠道或资金交易。

验证脚本使用独立测试库，完成后仅按本次账号未取消的订单明细恢复预占库存；已取消订单不再恢复，删除夹具并停止验证进程。82项后端测试和60项实际运行检查，详见`docs/18-订单状态后端验证报告.md`。

当前完整验证：124项后端测试、34项前端测试、生产构建通过，见[完整验收报告](../docs/32-完整功能验收报告.md)。本地邮件工具和配置见[31号报告](../docs/31-邮件发送与重试验证报告.md)，真实邮箱与部署尚未验收。

生产部署配置和使用边界见[33号部署文档](../docs/33-部署准备与上线操作.md)。prod启用代理HTTPS识别且仅信任loopback，上传目录独立持久化，保留Secure Cookie；不要为HTTP登录取消生产Secure。
