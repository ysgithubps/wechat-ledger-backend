# 二房东经营台账后端

Spring Boot + MySQL 后端，为微信小程序提供房源、收入、支出、汇总、回本和看板接口。

## 环境要求

- JDK 8 或更高版本
- Maven 3.6 或更高版本
- MySQL 5.7 / 8.0

## 初始化数据库

执行 `sql/schema.sql`：

```bash
mysql -u root -p < sql/schema.sql
```

脚本会创建 `ledger` 数据库和 `house`、`income_record`、`expense_record` 三张表。

## 修改配置

配置文件含密钥，未纳入版本库，需自己从模板复制：

```bash
cp src/main/resources/application.example.yml src/main/resources/application.yml
```

正式 / 测试环境同理（`application-prod.example.yml`、`application-test.example.yml`）。

然后按需修改 `src/main/resources/application.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/ledger?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true
    username: root
    password: root
```

改成你自己的 MySQL 用户名和密码。

## 用户登录配置

后端默认开启开发模式：

```yaml
ledger:
  auth:
    wechat-appid: ""
    wechat-secret: ""
    dev-mode: true
```

- 开发模式：小程序端用 `config.js` 的 `DEV_USER_ID` 区分测试用户，默认所有人共用 `dev` 用户。
- 上线模式：把 `dev-mode` 改为 `false`，填入小程序 AppID 和 AppSecret。用户通过 `wx.login` 的 code 换取 openid，每个用户只看到自己的数据。

数据隔离规则：

- 业务数据按工作空间 `workspace_id` 隔离；用户通过 `active_workspace_id` 访问当前台账
- `house`、`income_record`、`expense_record` 仍保留创建者 `user_id` 作审计
- 所有查询、汇总、看板、回本、备份都只作用于当前工作空间
- 清空数据仅空间管理员可执行

## 工作空间迁移（已有库）

若库是旧版（仅按 user_id），部署前执行：

```bash
mysql -u ledger -p ledger < sql/migrate_workspace.sql
```

部分 `ALTER`/`DROP INDEX` 若已执行过会报错，可忽略对应语句后继续。新库直接用 `sql/schema.sql`。

## 启动

### 打包（同一台服务器建议分两个 jar）

正式环境：

```bash
mvn clean package -DskipTests -Pprod
# 产物：target/ledger-backend-prod.jar（内置 profile=prod）
```

测试环境：

```bash
mvn clean package -DskipTests -Ptest
# 产物：target/ledger-backend-test.jar（内置 profile=test）
```

宝塔分别部署两个项目/两个启动项即可，**不必再加** `--spring.profiles.active`：

```bash
java -jar ledger-backend-prod.jar    # 8080，库 ledger，日志 logs/ledger.log
java -jar ledger-backend-test.jar    # 8081，库 ledger_test，日志 logs-test/ledger-test.log
```

### 本地开发

```bash
# 正式配置
mvn spring-boot:run -Pprod

# 测试配置（先建库 ledger_test）
mvn spring-boot:run -Ptest
```

IDEA：Active profiles 填 `prod` 或 `test`；或用上面的 Maven 命令。

测试库初始化示例：

```bash
mysql -u ledger_test -p -e "CREATE DATABASE IF NOT EXISTS ledger_test DEFAULT CHARACTER SET utf8mb4;"
mysql -u ledger_test -p ledger_test < sql/schema.sql
```

默认正式端口 `8080`；测试端口 `8081`。

## 接口一览

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/auth/login` | 微信登录，换取 token |
| GET | `/api/auth/me` | 当前用户信息 |
| GET | `/api/houses` | 当前用户房源列表 |
| POST | `/api/houses` | 新增房源 |
| PUT | `/api/houses/{id}` | 修改房源 |
| DELETE | `/api/houses/{id}` | 删除房源及关联收支 |
| GET | `/api/incomes` | 收入列表，可按 `month`、`houseCode` 过滤 |
| POST | `/api/incomes` | 新增收入 |
| PUT | `/api/incomes/{id}` | 修改收入 |
| DELETE | `/api/incomes/{id}` | 删除收入 |
| GET | `/api/expenses` | 支出列表，可按 `month`、`houseCode` 过滤 |
| POST | `/api/expenses` | 新增支出 |
| PUT | `/api/expenses/{id}` | 修改支出 |
| DELETE | `/api/expenses/{id}` | 删除支出 |
| GET | `/api/summary/monthly` | 月度汇总 |
| GET | `/api/summary/annual` | 年度汇总 |
| GET | `/api/summary/monthly/all` | 全房源月收入 |
| GET | `/api/summary/annual/all` | 全房源年收入 |
| GET | `/api/payback` | 回本分析 |
| GET | `/api/dashboard?year=2026` | 总览看板 |
| GET | `/api/backup` | 全量数据备份 |
| DELETE | `/api/data` | 清空全部数据 |

## 数据模型

- `house`：房源基础信息，`code` 为房源ID且唯一
- `income_record`：月度收入，`month` 使用 `YYYY-MM`
- `expense_record`：月度支出，`month` 使用 `YYYY-MM`

计算规则：

- 月收入 = 实收租金 + 其他收入
- 月利润 = 月收入 - 月支出
- 累计利润按月份从早到晚累加
- 回本状态：累计利润 >= 装修总投入
- 回本进度 = 累计利润 / 装修总投入
