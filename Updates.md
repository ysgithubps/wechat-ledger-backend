## 2026-09-08

补充后端日志：接入 Logback 控制台与滚动文件输出，并在启动、HTTP 访问、登录鉴权、房源/收支变更、汇总看板、备份清空及异常路径记录关键节点。优先写入工作目录 `logs/`；若无权限则回退到用户目录或临时目录，避免因无法建目录导致启动失败。不写入 token 和微信 Secret。

微信 jscode2session 按 text/plain 明文读取再解析 JSON，避免 RestTemplate 因 Content-Type 不是 application/json 导致登录失败。

房源唯一约束从全局 `uk_house_code` 改为按用户 `(user_id, code)`，避免微信用户新建相同房源ID时撞上开发模式遗留数据。

## 2026-09-10

完成多人共管（工作空间）设计说明，见 `../docs/superpowers/specs/2026-09-10-workspace-collab-design.md`。

实现计划见 `../docs/superpowers/plans/2026-09-10-workspace-collab.md`。

已实现多人共管：工作空间表与迁移脚本、登录创建默认空间、邀请/加入/退出/移除 API、业务数据按 workspace 隔离、小程序协作管理与邀请页。上线前对已有库执行 `sql/migrate_workspace.sql`。

## 2026-09-14

新增测试环境配置 `application-test.yml`（profile=`test`）：端口 8081、库 `ledger_test`、开发登录模式、日志目录 `logs-test`。

完善多环境打包：Maven `-Pprod`/`-Ptest` 写入 `spring.profiles.active`，产物分别为 `ledger-backend-prod.jar`、`ledger-backend-test.jar`；日志优先写在 jar 同级目录，失败则回退到用户目录/临时目录，文件日志不可写时不再导致进程启动失败。