# 04 数据库设计

schema由显式数据源配置决定，应用无默认数据库回退；历史业务库名`medical_valley`不构成可访问授权。当前bootstrap定义25张表，统一`mv_`前缀，InnoDB + utf8mb4。脚本位于 `medical-valley-server/sql/`。

## 脚本清单

| 脚本 | 内容 |
|------|------|
| `mysql_bootstrap.sql` | **全新安装唯一脚本**：建表（共 25 张，含 `mv_repair_event` 处理轨迹表、`mv_dict` 字典表、`mv_enterprise_user` 企业端用户表、`mv_id_generator` 发号器表、`mv_session` 会话表、AI 表、`mv_ai_conversation` 企业助手会话表、`mv_repair_submission` 报修提交凭证表、`mv_notice_read_state` 用户级公告已读表、`mv_apply_material` 与办理任务表，`mv_contract` 含 `(enterprise_id, status)` 复合索引）+ 15 类字典数据 + 递归 CTE（`WITH RECURSIVE`）生成种子数据。当前 bootstrap 包含新装所需结构；各 `migration_*.sql` 仍用于按实际差异升级存量库。 |
| `init.sh` | 一键初始化：检查 mysql 客户端、读取环境变量/交互输入连接信息、建库并执行 `mysql_bootstrap.sql`、校验表数量与数据量 |
| `migration_repair_enterprise_name.sql` | 存量库迁移：`mv_repair_order` 补 `enterprise_name` 列 |
| `migration_id_generator.sql` | 存量库迁移：新增 `mv_id_generator` 发号器表 |
| `migration_password_change_required.sql` | 双域账号补password_change_required TINYINT(1) NOT NULL DEFAULT 0，校验兼容定义，不按哈希/用户名回填存量标记；DDL非整体事务 |
| `migration_session.sql` | 存量库迁移：新增 `mv_session` 登录会话表 |
| `migration_enterprise_isolation_schema.sql` | 存量库结构迁移：为 `mv_enterprise_user` / `mv_apply_record` / `mv_repair_order` / `mv_feedback` 补齐缺失的 `enterprise_id` 列（BIGINT NULL）和索引；按当前选中的 schema 定位，不回填数据 |
| `migration_enterprise_isolation.sql` | 历史迁移：按企业名称回填 `enterprise_id`；名称匹配不构成身份核验或记录归属证据，不用于当前升级 |
| `migration_knowledge.sql` | 新增知识文档与解析片段表 |
| `migration_settlement_ownership.sql` | 新增账号核验标记和申请/报修/反馈提交者字段；历史账号默认未核验，不自动回填提交者 |
| `migration_enterprise_verification.sql` | 新增核验修订号与审计表 |
| `migration_feedback_reply.sql` | 为意见反馈增加独立回复内容字段 |
| `migration_notice_read_state.sql` | 新增公告按园区用户隔离的已读状态表 |
| `migration_ai.sql` | 存量库迁移：新增 `mv_model_config` AI 模型配置表、`mv_ai_chat_record` AI 对话记录表（幂等，可重复执行） |
| `migration_ai_conversation.sql` | 存量库迁移：新增企业端会话索引、聊天记录账号/会话元数据及 Agent 卡片事件列（依赖 `mv_ai_chat_record` 已存在；幂等；不回填旧记录） |
| `migration_repair_workflow.sql` | 存量库迁移：`mv_repair_order` 增加 `revision` 乐观锁列，新增 `mv_repair_submission` 提交凭证表（幂等，可重复执行，不删除业务数据） |
| `migration_repair_history.sql` | 依赖报修基础表与workflow修订号结构，新增可空实际时间和`mv_repair_event`，不回填未知历史时间；按结构缺项升级 |
| `migration_apply_material.sql` | 存量库迁移：新增 `mv_apply_material` 入驻申请材料表（幂等，可重复执行；新装库已包含此表） |
| `migration_apply_task.sql` | 存量库迁移：新增 `mv_apply_task` 与 `mv_apply_task_material` 办理任务/材料表；依赖 `migration_apply_material.sql`，不改写存量申请 |
| `migration_apply_record_profile.sql` | 存量库迁移：幂等补齐 `mv_apply_record` 的 `industry`、`scale`、`address`、`description`、`submit_time` 字段；历史空提交时间回填为 `created_at`，不推造资料内容 |
| `migration_interface_copy.sql` | 可选数据迁移：只更新约定旧字典标签，不改变字典类型、代码或业务记录 |

种子数据量：企业 60、场地 120、入驻申请 80、合同 90、车位 180、报修 100、公告 36、管理员 18、反馈 100、字典 53；`mv_enterprise_user` / `mv_session` 无种子数据。入驻申请种子随 `enterprise_id` 一并生成（申请与企业按 ID 关联）；报修/反馈种子无企业归属，`enterprise_id` 为 NULL。**种子数据的日期字段（合同签订/到期日、报修与反馈提交时间、公告发布时间、企业入驻与申请日期等）均相对初始化当天（`CURDATE()`/`NOW()` 加减间隔）生成**：合同到期日按已过期 / 未来 30 天内（临期）/ 远期三组各约 1/3 分布，pending/processing 工单提交时间控制在 48h 内，公告散布近两个月且近一周内有数条——合同/工单种子状态统一写合理初值，expired/expiring/timeout仅在显式启用状态作业后按日期收敛。默认两个作业开关均false；启动立即收敛还需独立的run-on-startup=true，导入种子不保证自动重算状态。

存量库没有由仓库自动维护的迁移版本表。目标库状态须通过已确认目标库的 schema 检查确认，不能从脚本清单或本文推断；迁移脚本的依赖与当前状态核对见 [SQL 使用说明](../medical-valley-server/sql/README.md)。

## 数据表

### `mv_enterprise` — 入驻企业

企业名称唯一（`uk name`），含行业、规模（`scale_value` 1-4）、联系人、电话、状态、入驻日期等；`idx status/industry`。

### `mv_space` — 场地

`uk code`（场地编号），含名称、位置、楼栋、楼层、面积、容量、状态；`enterprise_id → mv_enterprise(id)` 外键，并冗余 `enterprise_name` 列。

### `mv_apply_record` — 入驻申请

`uk apply_no`（编号规则 `SQ+yyyyMMdd+4位序号`），含企业名、联系人、电话、行业、规模、地址、简介、申请日期、提交时间、状态、驳回原因；`enterprise_id`（BIGINT NULL，索引）关联 `mv_enterprise`，企业自助申请由审批关联企业后回写；`owner_user_id` 保存提交账号，不以企业名授予访问权限。企业端提交入驻申请时行业/规模/地址/简介一并入库，审批通过自动建档时行业与规模取自申请单（缺省按"其他"/"50人以下"）。

### `mv_apply_material` — 入驻申请材料

自增主键，保存申请补充上传的材料：`apply_id`（索引）关联 `mv_apply_record`、`owner_user_id`（索引）保存上传账号、`file_name` VARCHAR(255)、`mime_type` VARCHAR(64)、`size_bytes` BIGINT、原件 `content` MEDIUMBLOB（沿用知识库先例）、`created_at` 默认 CURRENT_TIMESTAMP；`idx apply_id/owner_user_id`。不设申请外键（与 `mv_repair_submission` 同考虑：申请记录调整不得级联删除已传材料）。格式/大小/份数上限（≤5 MB、PDF/JPG/PNG、每申请 ≤5 份）为应用层技术约束。

### `mv_contract` — 合同

`uk contract_no`，`enterprise_id` 外键，含合同类型、签订日期、到期日期、状态、金额；`idx expire_date`（到期预警查询）。

### `mv_parking_space` — 车位

`uk space_no`，`enterprise_id` 外键，含区域/位置、车牌 `plate_no`、车主 `owner_name`、状态、入场时间 `entry_time`。

### `mv_repair_order` — 报修工单

`uk repair_no`（编号规则 `BX+yyyyMMdd+4位序号`），含类型、报修内容、报修人、电话、提交时间、状态、处理人 `handler_name`、进度 `progress`；`revision` 为乐观锁版本号（每次更新 +1，管理端更新须携带 `expectedRevision`，`completed` 为终态）；`idx status/type/submit_time`；企业端提交时写入 `enterprise_name` 与 `enterprise_id`（BIGINT NULL，索引，关联 `mv_enterprise`），`owner_user_id` 保存提交账号；历史无提交者记录不自动回填。

`received_at` / `first_processed_at` / `completed_at` 为可空DATETIME(6)，分别记录系统接收、首次处理与完成时间；历史不回填，不依赖申报时间推算。

### `mv_repair_event` — 报修处理轨迹

自增ID，`repair_id` 外键关联工单且删除级联；`(repair_id,revision)` 唯一。保存操作类型、前后状态/处理人/进度、操作人显示名、数据库时间。与工单同事务写入；详情最多取最新100条，按revision倒序。不是删除后保留的审计档案。

### `mv_repair_submission` — 报修提交凭证

主键 `(user_type, user_id, request_id)`：`user_type` 区分 `settlement`/`park` 命名空间，`request_id` 为客户端生成的 UUID 幂等键；`request_hash` 为请求内容 SHA-256，`response_json` 保存首个成功响应快照（重试重放用，不使用工单外键——工单删除后凭证仍保留，重试不会重新建单）。详见 [报修工作流](15-repair-workflow.md)。

### `mv_notice` — 公告

含标题、类型、内容、状态、发布时间 `publish_time` / 发布日期 `publish_date` 双字段、发布人、浏览量 `views`。

### `mv_admin_user` — 管理员

`uk account`，`login_password` 存 PBKDF2 哈希（种子数据为预计算哈希，对应初始密码 `123456`），含姓名、角色 `role_code`、部门、状态、`last_login`。

### `mv_notice_read_state` — 公告已读状态

主键 `(user_id, notice_id)`，保存每个园区管理用户对公告的已读时间；分别外键关联 `mv_admin_user` 与 `mv_notice`，删除用户或公告时级联清理。

### `mv_feedback` — 意见反馈

**主键为 VARCHAR**（`FB+日期+序号`），含用户名、类型、原始内容、提交时间、状态、处理时长 `process_time`（小时）和独立的园区回复正文 `reply_content`（VARCHAR(1000) NULL）。存量库通过 `migration_feedback_reply.sql` 增列，历史回复未知时保持 NULL，不回填原始内容；企业端反馈以企业名为 `user_name` 提交，并写入 `enterprise_id`（BIGINT NULL，索引，关联 `mv_enterprise`），`owner_user_id` 保存提交账号，展示用名称不参与授权。

### `mv_dict` — 字典

主键 `(type, code)`，含 `label`、`sort_order`。字典类型共 15 类：

`apply_status`、`space_status`、`contract_status`、`contract_type`、`repair_type`、`repair_status`、`notice_status`、`notice_type`、`feedback_status`、`feedback_type`、`parking_status`、`enterprise_status`、`enterprise_scale`、`admin_role`、`admin_status`。

> 说明：历史上 `optimization_v2.sql` 曾给出另一版 `mv_dict` 结构（多 `id`/`status`/审计字段），后端仅查询 `type/code/label/sort_order` 四列，该版已废弃；2026-08-14 起字典表与数据统一并入 `mysql_bootstrap.sql`，以 `(type, code)` 复合主键版为准。

### `mv_enterprise_user` — 企业端用户

`uk account`，含密码哈希、企业名 `enterprise_name`、`enterprise_id`（BIGINT NULL，索引，关联 `mv_enterprise`；注册时不按企业名称关联，核验或本人最新申请审批通过后关联）、联系人、电话、状态（默认 `pending`）、`apply_id` 关联入驻申请（仅索引，无外键）、`last_login`；`enterprise_verified` 默认 false，`verification_revision` 用于防止过期页面覆盖授权。

### `mv_id_generator` — ID 发号器

主键 `name`（序列名称，如 `notice`/`repair`/`feedback`），`value` 为当前序列值。主要业务表的 ID/序列号由此发号（AI 与审计等自增表除外）：`INSERT ... ON DUPLICATE KEY UPDATE value = LAST_INSERT_ID(value + 1)` 后读 `SELECT LAST_INSERT_ID()`，行锁 + 连接级取值保证并发安全。

### `mv_session` — 登录会话

主键 `token`（`park-{UUID}` / `settlement-{UUID}`），管理端与企业端会话共表，按 `user_type`（`park` / `settlement`）区分；`user_id` 保存各身份域内的稳定账号 ID，`payload` 为用户信息 JSON（管理端 `{userId, name, role}`，企业端 `{account, enterpriseName, enterpriseUserId}`）；`expires_at` 为过期时间（创建后 8 小时），`idx expires_at` 供过期清理。过期会话由应用在读写时顺带删除，无定时任务；服务重启后登录态不丢失。

### `mv_model_config` — AI 模型配置

自增主键（AI 内部表，不走 `mv_id_generator` 发号），含名称、`base_url`、`api_key`（明文存储，接口回显时打码）、`chat_model`、`embedding_model`（可空，空则 RAG 降级关闭）、`enabled`、`created_at` / `updated_at`；`idx enabled`。允许多行配置，`enabled=1` 唯一生效（同时只启用一条由后端 `ModelConfigService` 保证）。

### `mv_ai_chat_record` — AI 对话记录

自增主键，含 `session_id`（索引，身份域＋账号 ID＋客户端对话 UUID 的派生键）、`user_type`（`park` / `settlement`）、`user_name`、`role`（`user` / `assistant` / `event`）、`content`（MEDIUMTEXT）、`created_at`。企业助手新增可空的 `owner_user_id`、`external_session_id`、`event_type`、`event_id`、`event_payload` 与账号/会话/顺序索引；聊天文本供审计和多轮记忆回放，结构化事件保存 Agent 生成的入驻/报修卡片及关联任务/状态。旧聊天行不含可验证账号和外部 UUID，因此不回填到会话列表。

### `mv_ai_conversation` — 企业助手会话

`session_id` 为客户端 UUID 主键，`owner_user_id` 为登录认证得到的企业账号 ID；含会话标题、最近内容摘要、创建与更新时间，按 `(owner_user_id, updated_at)` 索引供每个企业账号读取最近 50 条对话。该索引表只属于企业端；管理端聊天记录仍使用原表和身份派生 `session_id`。

### `mv_knowledge_document` / `mv_knowledge_chunk` — 知识文档与片段

文档保存标题、分类、版本、可见范围（public/internal）、状态（draft/published/disabled）、文件名、大小、原件 MEDIUMBLOB 与片段数量。生成列与唯一索引确保同标题、同可见范围只有一份已发布版本。片段包含序号、位置与正文，按文档外键级联删除。向量索引存于应用内存及序列化缓存，不是数据库向量表。

### `mv_enterprise_verification_audit` — 企业核验审计

保存账号和操作人 ID/名称快照、操作来源、申请 ID、授予/撤销动作、前后企业 ID 与核验状态、核验依据及时间。核验状态与审计同事务写入；应用无修改/删除接口，未设账号外键以保留删除后的历史。数据库管理员仍可修改数据，不具备签名防篡改能力。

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
mv_apply_record ──< mv_apply_material   (apply_id 索引关联，非外键)
mv_notice / mv_session / mv_model_config / mv_ai_chat_record 独立存在
```

- 业务企业关联有三处外键（`mv_space` / `mv_contract` / `mv_parking_space` → `mv_enterprise`）；另有知识片段 → 知识文档的级联删除外键。
- 企业端查询只接受已核验企业 ID；申请另可按本人提交账号访问，报修/反馈另可按未关联企业且本人提交访问；合同必须有已核验企业身份。没有名称兜底，详见 [企业隔离](11-enterprise-isolation.md)。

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


### 企业助手办理任务（2026-10-15）

- `mv_apply_task`：UUID 主键、`owner_user_id`、`status`（editing/submitted）、`revision`、七字段草稿 JSON 文本、提交后的 `apply_id/apply_no`。按账号与创建时间索引读取最近任务。草稿属于账号本人，不按企业名称共享。
- `mv_apply_task_material`：任务 ID 索引、文件名/MIME/大小/原始 MEDIUMBLOB、用户选定的类别、文本提取状态及可选企业名称建议。原件不送模型；不存储全文提取结果。
- 新迁移 `migration_apply_task.sql`，不改写存量申请。提交事务锁序为账号 → 任务 → 原有申请提交锁；预上传材料在提交事务内复制到 `mv_apply_material`，任一步失败全部回滚；同一任务重试不重复复制。
