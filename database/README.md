# 数据库建表与约束验证

## 文件

- `001-schema.sql`：7张表的完整DDL，字段说明见[数据库设计](../docs/03-数据库设计.md)。
- `002-demo-data.sql`：5个分类、18件商品，包含缺货和下架场景。
- `003-customer-product-views.sql`：新增顾客浏览记录表。基础 DDL 导入后执行一次，已有数据库升级时只执行此迁移。脚本可重复执行。
- `verify_constraints.py`：只用Python标准库和已安装的MySQL程序，在独立实例中建库并验证。
- [首次验证报告](../docs/05-数据库验证报告.md)：实际结果、证据和验证范围。

[商品数据清单与验证结果](../docs/06-商品演示数据说明.md)。商品脚本不包含账号；约束验证中的账号是测试夹具，不是正式账户或可用于登录的密码。

## 复跑验证

在项目根目录执行：

```powershell
python database/verify_constraints.py
```

同时验证商品演示数据（在另一个独立空库导入，不与约束夹具混合）：

```powershell
python database/verify_constraints.py --demo-data
```

前提：Python可用，mysql在PATH中，同目录下存在mysqld，MySQL版本8.0.16以上。不需要现有数据库密码、Docker或额外Python包。

脚本每次创建独立数据目录和随机本地端口，仅监听127.0.0.1；初始化后设置随机root凭据，凭据不写入脚本、命令行参数或报告。只操作该实例的`campus_stationery_test`和启用演示验证时的`campus_stationery_demo_test`，不连接现有3306服务。退出时停止自己启动的进程。

退出码0且RESULT为全部通过表示验证成功；非零需检查报告中的failed/fatalError。约束被预期拒绝也是测试通过：例如重复账号必须返回1062，而不是插入成功。

每次报告位于`docs/evidence/mysql-constraints-*.json`；完整SHOW CREATE TABLE、初始化和服务器日志位于`.local/mysql-validation/<runId>/`。该目录已加入.gitignore，不提交数据库文件。脚本不自动删除验证数据目录。

## 将SQL导入开发库

准备好MySQL访问权限后，先创建一个新的空开发库。不要将DDL直接导入已有业务库。

以下为操作说明，本次没有连接本机现有服务或建立其开发库：

```powershell
mysql --default-character-set=utf8mb4 -h 127.0.0.1 -u root -p
```

在MySQL交互提示符中执行（将路径替换为自己的实际项目路径）：

```sql
CREATE DATABASE campus_stationery
  CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE campus_stationery;
SOURCE database/001-schema.sql;
SOURCE database/002-demo-data.sql;
SOURCE database/003-customer-product-views.sql;
SHOW TABLES;
SELECT status, COUNT(*) FROM product GROUP BY status;
SHOW CREATE TABLE orders;
```

密码在提示符中输入，不写进SQL或命令行。脚本不包含DROP、USE或CREATE DATABASE。建表不使用IF NOT EXISTS，已有同名表会报错，避免掩盖结构差异；演示数据只导入空分类/商品表，重复导入报错且不覆盖修改。

MySQL DDL不按整份文件自动回滚，部分失败可能留下已创建表；不要忽略错误继续初始化。已存在开发数据时使用迁移方案，不删除重建。

## 约束与业务验证的边界

| 数据库负责 | 后端还需负责 |
|---|---|
| 唯一账户、购物车项、订单号与请求标识 | 用户名/邮箱归一化、格式、BCrypt、身份与归属 |
| 外键引用及禁止破坏引用的删除 | 分类删除提示、下架策略、删除购物车项的流程 |
| 库存、数量、金额取值 | 当前库存校验、完整下单事务、取消只恢复一次 |
| 合法状态和付款/时间字段组合 | 只允许合法状态迁移，不能从已完成退回待付款 |
| 明细小计等于单价乘数量 | 总额等于全部明细合计、最多20种商品 |
| 通知唯一、状态与尝试次数 | 领取token、超时恢复、重试、SMTP投递与真实收件 |

DECIMAL会按列精度保存金额；第三位小数的输入必须在API层拒绝，不能依赖数据库替代请求校验。主键正常由自增生成，API不接受客户端任意指定主键。

隔离实例测试不证明已上线、HTTP权限正确或真实邮箱收到通知，后端实现后需要另行集成验证。
