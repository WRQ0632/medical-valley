# 04 数据库设计

数据库名 `medical_valley`，表统一 `mv_` 前缀，InnoDB + utf8mb4。脚本位于 `medical-valley-server/sql/`。

## 脚本清单

| 脚本 | 内容 |
|------|------|
| `mysql_bootstrap.sql` | **全新安装唯一脚本**：建表（共 15 张，含 `mv_dict` 字典表、`mv_enterprise_user` 企业端用户表、`mv_id_generator` 发号器表、`mv_session` 会话表、`mv_model_config` / `mv_ai_chat_record` AI 表，`mv_contract` 含 `(enterprise_id, status)` 复合索引）+ 15 类字典数据 + 递归 CTE（`WITH RECURSIVE`）生成种子数据；原 `dict_data.sql` / `optimization_v2.sql` / `settlement_enterprise_user.sql` 及各 migration 脚本内容均已并入本脚本（2026-08-14 合并，旧脚本已删除，git 历史可溯） |
| `init.sh` | 一键初始化：检查 mysql 客户端、读取环境变量/交互输入连接信息、建库并执行 `mysql_bootstrap.sql`、校验表数量与数据量 |
| `migration_repair_enterprise_name.sql` | 存量库迁移：`mv_repair_order` 补 `enterprise_name` 列 |
| `migration_id_generator.sql` | 存量库迁移：新增 `mv_id_generator` 发号器表 |
| `migration_session.sql` | 存量库迁移：新增 `mv_session` 登录会话表 |
| `migration_enterprise_isolation.sql` | 存量库迁移：`mv_enterprise_user` / `mv_apply_record` / `mv_repair_order` / `mv_feedback` 增加 `enterprise_id` 列（BIGINT NULL + 索引），并按企业名匹配回填（幂等，可重复执行；匹配不上的保留 NULL，查询端按名称兜底） |
| `migration_ai.sql` | 存量库迁移：新增 `mv_model_config` AI 模型配置表、`mv_ai_chat_record` AI 对话记录表（幂等，可重复执行） |

种子数据量：企业 60、场地 120、入驻申请 80、合同 90、车位 180、报修 100、公告 36、管理员 18、反馈 100、字典 53；`mv_enterprise_user` / `mv_session` 无种子数据。入驻申请种子随 `enterprise_id` 一并生成（申请与企业按 ID 关联）；报修/反馈种子无企业归属，`enterprise_id` 为 NULL。**种子数据的日期字段（合同签订/到期日、报修与反馈提交时间、公告发布时间、企业入驻与申请日期等）均相对初始化当天（`CURDATE()`/`NOW()` 加减间隔）生成**：合同到期日按已过期 / 未来 30 天内（临期）/ 远期三组各约 1/3 分布，pending/processing 工单提交时间控制在 48h 内，公告散布近两个月且近一周内有数条——合同/工单种子状态统一写合理初值，expired/expiring/timeout 由启动时的状态流转定时任务按日期收敛。

## 数据表

### `mv_enterprise` — 入驻企业

企业名称唯一（`uk name`），含行业、规模（`scale_value` 1-4）、联系人、电话、状态、入驻日期等；`idx status/industry`。

### `mv_space` — 场地

`uk code`（场地编号），含名称、位置、楼栋、楼层、面积、容量、状态；`enterprise_id → mv_enterprise(id)` 外键，并冗余 `enterprise_name` 列。

### `mv_apply_record` — 入驻申请

`uk apply_no`（编号规则 `SQ+yyyyMMdd+4位序号`），含企业名、联系人、电话、行业、规模、地址、简介、申请日期、提交时间、状态、驳回原因；`enterprise_id`（BIGINT NULL，索引）关联 `mv_enterprise`，创建时按企业名匹配写入，审批通过建档后回写；历史数据已按企业名回填，未匹配的保留 NULL。企业端提交入驻申请时行业/规模/地址/简介一并入库，审批通过自动建档时行业与规模取自申请单（缺省按"其他"/"50人以下"）。

### `mv_contract` — 合同

`uk contract_no`，`enterprise_id` 外键，含合同类型、签订日期、到期日期、状态、金额；`idx expire_date`（到期预警查询）。

### `mv_parking_space` — 车位

`uk space_no`，`enterprise_id` 外键，含区域/位置、车牌 `plate_no`、车主 `owner_name`、状态、入场时间 `entry_time`。

### `mv_repair_order` — 报修工单

`uk repair_no`（编号规则 `BX+yyyyMMdd+4位序号`），含类型、报修内容、报修人、电话、提交时间、状态、处理人 `handler_name`、进度 `progress`；`idx status/type/submit_time`；企业端提交时写入 `enterprise_name` 与 `enterprise_id`（BIGINT NULL，索引，关联 `mv_enterprise`），历史数据已按企业名回填，未匹配的保留 NULL。

### `mv_notice` — 公告

含标题、类型、内容、状态、发布时间 `publish_time` / 发布日期 `publish_date` 双字段、发布人、浏览量 `views`。

### `mv_admin_user` — 管理员

`uk account`，`login_password` 存 PBKDF2 哈希（种子数据为明文 `123456`，首次登录时自动升级为哈希），含姓名、角色 `role_code`、部门、状态、`last_login`。

### `mv_feedback` — 意见反馈

**主键为 VARCHAR**（`FB+日期+序号`），含用户名、类型、内容、提交时间、状态、处理时长 `process_time`（小时）；企业端反馈以企业名为 `user_name` 提交，并写入 `enterprise_id`（BIGINT NULL，索引，关联 `mv_enterprise`），历史数据已按 `user_name = 企业名` 回填，未匹配的保留 NULL。

### `mv_dict` — 字典

主键 `(type, code)`，含 `label`、`sort_order`。字典类型共 15 类：

`apply_status`、`space_status`、`contract_status`、`contract_type`、`repair_type`、`repair_status`、`notice_status`、`notice_type`、`feedback_status`、`feedback_type`、`parking_status`、`enterprise_status`、`enterprise_scale`、`admin_role`、`admin_status`。

> 说明：历史上 `optimization_v2.sql` 曾给出另一版 `mv_dict` 结构（多 `id`/`status`/审计字段），后端仅查询 `type/code/label/sort_order` 四列，该版已废弃；2026-08-14 起字典表与数据统一并入 `mysql_bootstrap.sql`，以 `(type, code)` 复合主键版为准。

### `mv_enterprise_user` — 企业端用户

`uk account`，含密码哈希、企业名 `enterprise_name`、`enterprise_id`（BIGINT NULL，索引，关联 `mv_enterprise`；注册时企业已建档则写入，审批通过建档后按 `apply_id` 回写）、联系人、电话、状态（默认 `pending`）、`apply_id` 关联入驻申请（仅索引，无外键）、`last_login`。

### `mv_id_generator` — ID 发号器

主键 `name`（序列名称，如 `notice`/`repair`/`feedback`），`value` 为当前序列值。所有表的 ID/序列号统一由此发号：`INSERT ... ON DUPLICATE KEY UPDATE value = LAST_INSERT_ID(value + 1)` 后读 `SELECT LAST_INSERT_ID()`，行锁 + 连接级取值保证并发安全。

### `mv_session` — 登录会话

主键 `token`（`park-{UUID}` / `settlement-{UUID}`），管理端与企业端会话共表，按 `user_type`（`park` / `settlement`）区分；`user_id` 仅企业端会话有值（企业用户 ID），`payload` 为用户信息 JSON（管理端 `{name, role}`，企业端 `{account, enterpriseName, enterpriseUserId}`）；`expires_at` 为过期时间（创建后 8 小时），`idx expires_at` 供过期清理。过期会话由应用在读写时顺带删除，无定时任务；服务重启后登录态不丢失。

### `mv_model_config` — AI 模型配置

自增主键（AI 内部表，不走 `mv_id_generator` 发号），含名称、`base_url`、`api_key`（明文存储，接口回显时打码）、`chat_model`、`embedding_model`（可空，空则 RAG 降级关闭）、`enabled`、`created_at` / `updated_at`；`idx enabled`。允许多行配置，`enabled=1` 唯一生效（同时只启用一条由后端 `ModelConfigService` 保证）。

### `mv_ai_chat_record` — AI 对话记录

自增主键，含 `session_id`（索引）、`user_type`（`park` / `settlement`）、`user_name`、`role`（`user` / `assistant`）、`content`（MEDIUMTEXT）、`created_at`。每轮对话的 user 消息与 assistant 最终全文各落库一条，供审计与多轮记忆回放。

## 表关系

```
mv_enterprise ──┬──< mv_space           (enterprise_id 外键 + enterprise_name 冗余)
                ├──< mv_contract        (enterprise_id 外键 + enterprise_name 冗余)
                ├──< mv_parking_space   (enterprise_id 外键 + enterprise_name 冗余)
                ├──< mv_apply_record    (enterprise_id 索引关联，非外键)
                ├──< mv_repair_order    (enterprise_id 索引关联，非外键)
                ├──< mv_feedback        (enterprise_id 索引关联，非外键)
                └──< mv_enterprise_user (enterprise_id 索引关联，非外键)

mv_apply_record ──< mv_enterprise_user (apply_id 索引关联)
mv_notice / mv_session / mv_model_config / mv_ai_chat_record 独立存在
```

- 强关联仅三处外键（`mv_space` / `mv_contract` / `mv_parking_space` → `mv_enterprise`）。
- 企业端「我的申请/合同/报修/反馈」以 `enterprise_id` 关联过滤为主（企业改名不断联），`enterprise_name` / `user_name` 字符串匹配兜底（覆盖 `enterprise_id` 为 NULL 的历史数据）。

## 主要状态枚举（字典定义）

| 字典 | 取值 |
|------|------|
| `apply_status` | pending / processing / approved / rejected |
| `space_status` | available / reserved / in-use / maintenance |
| `contract_status` | active / expiring / expired |
| `repair_status` | pending / processing / completed / timeout |
| `repair_type` | water / ac / fire / access / 其他 |
| `parking_status` | occupied / idle / reserved |
| `enterprise_status` | active / pending / expired |
| `admin_role` | super / park / property |
