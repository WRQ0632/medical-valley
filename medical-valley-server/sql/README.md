# MySQL 初始化说明

这套脚本面向园区管理平台后端，完成建库建表、字典数据与可用于联调和页面展示的种子数据。

## 文件

- `mysql_bootstrap.sql` — 全新安装唯一脚本：19 张表结构（含知识文档、知识片段、企业核验审计与报修提交凭证表）+ 15 类字典数据 + 种子数据。业务数据日期基于执行当天生成，便于仪表盘和状态流转演示。
- `init.sh` — 一键初始化：检查 mysql 客户端、读取环境变量或交互输入连接信息、建库并执行 bootstrap、校验表数量与数据量。
- `migration_*.sql` — 存量库升级脚本（新装库无需执行，内容已并入 bootstrap）。
- `migration_knowledge.sql` — 知识库管理所需的两张新表。在已存在的目标库中执行，可重复执行，不删除业务数据。升级示例：`mysql -uroot -p medical_valley < migration_knowledge.sql`。
- `migration_repair_workflow.sql` — 报修乐观锁与提交幂等：`mv_repair_order.revision` 列与 `mv_repair_submission` 凭证表。在已存在的目标库中执行，可重复执行，不删除业务数据。

## 适用环境

- MySQL `8.0+`
- 字符集 `utf8mb4`

脚本里使用了 `WITH RECURSIVE` 生成种子数据，所以不建议在 MySQL 5.7 上执行。

## 一键初始化（推荐）

```bash
./init.sh
# 或指定连接信息：
# DB_HOST=127.0.0.1 DB_PORT=3306 DB_USER=root DB_PASSWORD=123456 DB_NAME=medical_valley ./init.sh
```

注意：bootstrap 会 DROP 重建业务表，仅用于全新安装；目标库已有业务表时 `init.sh` 会提示确认。

## 手动导入

先创建数据库：

```sql
CREATE DATABASE medical_valley
DEFAULT CHARACTER SET utf8mb4
DEFAULT COLLATE utf8mb4_unicode_ci;
```

然后导入：

```bash
mysql -uroot -p medical_valley < mysql_bootstrap.sql
```

## 导入后数据规模

- `mv_enterprise`: 60 条
- `mv_space`: 120 条
- `mv_apply_record`: 80 条
- `mv_contract`: 90 条
- `mv_parking_space`: 180 条
- `mv_repair_order`: 100 条
- `mv_notice`: 36 条
- `mv_admin_user`: 18 条
- `mv_feedback`: 100 条
- `mv_dict`: 53 条（15 类字典）
- `mv_enterprise_user` / `mv_session`: 无种子数据

## 表与前端模块对应关系

- 企业管理: `mv_enterprise`
- 场地管理: `mv_space`
- 入驻申请: `mv_apply_record`
- 合同管理: `mv_contract`
- 车位管理: `mv_parking_space`
- 报修管理: `mv_repair_order`
- 公告通知: `mv_notice`
- 管理员管理: `mv_admin_user`
- 建议反馈: `mv_feedback`
- 数据字典: `mv_dict`
- 企业端用户: `mv_enterprise_user`

## 企业身份与记录归属升级

存量库先执行 `migration_settlement_ownership.sql` 再部署新版服务。历史账号默认未核验，历史提交账号不自动回填；需要管理员按实际身份依据核实并恢复授权。详见 [升级与验收说明](../../docs/11-enterprise-isolation.md)。脚本可重复执行，须连接正确目标库。

## 企业账号核验管理升级

执行 `migration_enterprise_verification.sql` 后部署前后端。核验与撤销通过管理页面完成并留下审计，请勿直接修改核验标记。见 [核验管理说明](../../docs/12-enterprise-verification.md)。

## 本轮存量升级顺序

对已经完成早期迁移的数据库，在本目录依次执行：

```bash
mysql -u root -p medical_valley < migration_knowledge.sql
mysql -u root -p medical_valley < migration_settlement_ownership.sql
mysql -u root -p medical_valley < migration_enterprise_verification.sql
mysql -u root -p medical_valley < migration_repair_workflow.sql
```

先备份并将示例库名替换为实际目标库。更早版本先核对缺失的历史迁移，部分历史脚本含固定库名及按名称回填逻辑，执行前检查；历史关联不等于已核验授权。新增脚本可重复执行，不自动补历史提交者。升级后旧管理端会话重新登录，历史企业账号通过核验页面恢复授权。

聊天限流不新增表，不需要 SQL 迁移。知识文档、片段、核验审计及模型/聊天记录也是备份范围。新装、升级与测试数据库步骤见 [部署与配置](../../docs/07-deployment-and-configuration.md)。
