# MySQL 初始化说明

这套脚本面向园区管理平台后端，完成建库建表、字典数据与可用于联调和页面展示的种子数据。

## 文件

- `mysql_bootstrap.sql` — 全新安装唯一脚本：15 张表结构（含 `mv_dict` 字典、`mv_enterprise_user` 企业端用户、`mv_id_generator` 发号器、`mv_session` 会话）+ 15 类字典数据 + 种子数据。原 `dict_data.sql` / `optimization_v2.sql` / `settlement_enterprise_user.sql` 已并入本脚本并删除（2026-08-14，git 历史可溯）。种子数据的日期字段（合同签订/到期日、报修与反馈提交时间、公告发布时间、入驻/申请日期等）均基于执行当天的 `CURDATE()`/`NOW()` 相对生成：合同按已过期/30 天内临期/远期三组分布，pending/processing 工单提交时间控制在 48h 内，公告散布近两个月且近一周有数条，保证仪表盘与状态流转定时任务演示效果。
- `init.sh` — 一键初始化：检查 mysql 客户端、读取环境变量或交互输入连接信息、建库并执行 bootstrap、校验表数量与数据量。
- `migration_*.sql` — 存量库升级脚本（新装库无需执行，内容已并入 bootstrap）。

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
