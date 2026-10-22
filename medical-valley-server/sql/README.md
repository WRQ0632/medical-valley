# MySQL 初始化说明

这套脚本面向园区管理平台后端，完成建库建表、字典数据与可用于联调和页面展示的种子数据。

## 文件

- `mysql_bootstrap.sql` — 全新安装唯一脚本：25 张表结构（含报修处理轨迹、知识文档、知识片段、企业核验审计、报修提交凭证、公告已读状态、入驻申请材料表和企业助手会话表）+ 15 类字典数据 + 种子数据。业务数据日期基于执行当天生成，便于仪表盘和状态流转演示。
- `init.sh` — 一键初始化：检查 mysql 客户端、读取环境变量或交互输入连接信息、建库并执行 bootstrap、校验表数量与数据量。
- `migration_*.sql` — 存量库升级脚本（新装库无需执行，内容已并入 bootstrap）。
- `migration_knowledge.sql` — 知识库管理所需的两张新表。在已确认的目标 schema 中核对缺项后执行，可重复执行，不删除业务数据。连接命令见下方隔离目标示例。
- `migration_repair_history.sql` — 报修实际时间与轨迹，依赖workflow修订号等基础结构；新增时间为NULL，不重建历史事件或回填未知时间。详情见文末。
- `migration_repair_workflow.sql` — 报修乐观锁与提交幂等：`mv_repair_order.revision` 列与 `mv_repair_submission` 凭证表。在已存在的目标库中执行，可重复执行，不删除业务数据。
- `migration_feedback_reply.sql` — 为 `mv_feedback` 增加可空的 `reply_content` 列。在已存在的目标库中执行，可重复执行；历史回复正文未知，保持为空，不从原反馈内容回填。
- `migration_notice_read_state.sql` — 新增按园区用户隔离的公告已读状态表；外键在用户或公告删除时级联清理，不改写现有数据。
- `migration_apply_material.sql` — 入驻申请补充材料表 `mv_apply_material`（文件内容存 MEDIUMBLOB；格式与份数上限由服务端校验，见 ApplyMaterialService）。在已存在的目标库中执行，可重复执行，不删除业务数据。
- `migration_apply_task.sql` — 新增企业助手办理草稿与材料表；依赖 `mv_apply_material` 已存在，不回写历史申请。
- `migration_apply_record_profile.sql` — 为 `mv_apply_record` 幂等补齐行业、规模、地址、简介和提交时间字段；历史空提交时间按 `created_at` 回填且保留原 `updated_at`。先核对目标库结构并选择目标 schema 后执行，不固定 `USE`。
- `migration_ai_conversation.sql` — 企业助手可恢复会话表及聊天记录归属/卡片事件列；依赖 `mv_ai_chat_record` 已存在（必要时先执行 `migration_ai.sql`），执行前选择目标 schema，可重复执行，不固定 `USE`，不回填旧聊天记录。

## 适用环境

- CI使用`mysql:9.7`；历史实际日志为两个独立`9.7.2`实例。早期24表81项/后端232项见[PR审查](../../docs/23-draft-pr-review.md)，新增轨迹后的25表84项/功能后端241项见[报修记录](../../docs/29-repair-pr-ci.md)，不同提交的结果分开引用；正式部署版本仍待确认，不能等同于目标环境浏览器或生产迁移验收。
- 本机 MySQL `9.6.0`：2026-10-20 独立临时实例完整230项后端回归及代表性真实业务链路通过，不能替代9.7或正式部署验收，见 [验收记录](../../docs/16-business-acceptance.md#2026-10-20-隔离环境复验)。
- 字符集 `utf8mb4`

脚本里使用了 `WITH RECURSIVE` 生成种子数据，所以不建议在 MySQL 5.7 上执行。

> 安全边界：`mysql_bootstrap.sql` 会 DROP 重建业务表，绝不能用于存量库。当前工作区禁止连接 `127.0.0.1:3306/medical_valley`，包括只读查询；运行迁移前先核实目标主机、端口和 schema。下方 `medical_valley_dev` 和 `REVIEW_DB_*` 仅作隔离目标示例，须替换为已确认配置。

## 一键初始化（推荐）

```bash
DB_HOST="$TARGET_DB_HOST" DB_PORT="$TARGET_DB_PORT" DB_USER="$TARGET_DB_USER" DB_NAME=medical_valley_dev ./init.sh
# 或指定连接信息：
# 先从本地安全配置读取 TARGET_DB_HOST / TARGET_DB_PORT / TARGET_DB_USER，再执行此命令
```

注意：bootstrap 会 DROP 重建业务表，仅用于全新安装；目标库已有业务表时 `init.sh` 会提示确认。

## 手动导入

先从本地安全配置读取并核实隔离目标，再显式连接该目标创建新 schema：

```bash
mysql --host="$TARGET_DB_HOST" --port="$TARGET_DB_PORT" --user="$TARGET_DB_USER" --password \
  -e 'CREATE DATABASE medical_valley_dev DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;'
```

然后导入：

```bash
mysql --host="$TARGET_DB_HOST" --port="$TARGET_DB_PORT" --user="$TARGET_DB_USER" --password \
  --database=medical_valley_dev < mysql_bootstrap.sql
```

存量迁移示例（先对已确认目标做只读 schema 核对，仅执行缺项）：

```bash
mysql --host="$TARGET_DB_HOST" --port="$TARGET_DB_PORT" --user="$TARGET_DB_USER" --password --database="$TARGET_DB_NAME" < migration_knowledge.sql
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
- 入驻申请材料: `mv_apply_material`
- 合同管理: `mv_contract`
- 车位管理: `mv_parking_space`
- 报修管理: `mv_repair_order`
- 公告通知: `mv_notice`
- 公告已读: `mv_notice_read_state`
- 管理员管理: `mv_admin_user`
- 建议反馈: `mv_feedback`
- 数据字典: `mv_dict`
- 企业端用户: `mv_enterprise_user`

## 企业身份与记录归属升级

存量库先检查企业用户、申请、报修、反馈表的 `enterprise_id` 列和索引。缺少时，先在已选择并核实的目标 schema 执行 `migration_enterprise_isolation_schema.sql`（只补结构，不回填数据），再按缺项执行 `migration_settlement_ownership.sql` 和 `migration_enterprise_verification.sql`，然后部署匹配版本。历史账号默认未核验，历史提交者和业务记录归属不自动回填；需要依据实际身份和记录证据人工核实。详见 [升级与验收说明](../../docs/11-enterprise-isolation.md)。

## 企业账号核验管理升级

执行 `migration_enterprise_verification.sql` 后部署前后端。核验与撤销通过管理页面完成并留下审计，请勿直接修改核验标记。见 [核验管理说明](../../docs/12-enterprise-verification.md)。

## 存量库迁移清单与依赖

仓库没有已应用迁移版本表；脚本存在或 bootstrap 含目标结构，都不能证明某个存量库已执行对应迁移。先对明确的目标库做 schema 检查并确认备份可恢复，再只执行缺失项。不得对存量库执行 `mysql_bootstrap.sql`。

| 迁移 | 依赖 / 注意事项 |
|---|---|
| `migration_repair_enterprise_name.sql` | 使用当前 schema；列与索引分别检查，支持列已存在而索引缺失时补齐，可重复执行。 |
| `migration_id_generator.sql` | 使用当前 schema；依赖基础业务表。依据现有最大 ID 初始化发号器，重放保留较大的现有计数。 |
| `migration_session.sql` | 使用当前 schema；会话表不存在时创建，已有表不覆盖。 |
| `migration_enterprise_isolation_schema.sql` | 仅为企业用户、申请、报修、反馈表补齐缺失的 `enterprise_id` 列和索引；使用当前选中的 `DATABASE()`，不执行 `USE`，不回填数据。运行前仍须核实目标 schema 和现有列/索引定义。 |
| `migration_enterprise_isolation.sql` | 历史脚本，固定 `medical_valley` 并按企业名回填归属；名称匹配不等于身份或记录归属核验。保留供历史追溯，不用于当前补结构或常规升级。 |
| `migration_settlement_ownership.sql` | 依赖企业账号、申请、报修、反馈基础表；补核验标记与提交账号字段，单独补齐缺失的 owner 索引，不回填历史提交者。 |
| `migration_enterprise_verification.sql` | 依赖企业账号表；补修订号与审计表。 |
| `migration_knowledge.sql` | 新增知识文档、片段表。 |
| `migration_ai.sql` → `migration_ai_conversation.sql` | 会话迁移依赖 `mv_ai_chat_record`；两者均使用当前 schema；先补模型配置和聊天记录表，再补会话及事件字段。 |
| `migration_repair_workflow.sql` | 依赖 `mv_repair_order`；补 revision 与幂等提交凭证表。 |
| `migration_apply_record_profile.sql` | 补申请资料与提交时间；仅为空的提交时间按 created_at 回填，保留更新时间和已有提交时间。 |
| `migration_feedback_reply.sql` | 依赖 `mv_feedback`；部署读取 `reply_content` 的服务前执行。 |
| `migration_notice_read_state.sql` | 依赖管理员与公告表。 |
| `migration_apply_material.sql` → `migration_apply_task.sql` | 办理任务迁移依赖材料表；先补正式申请材料表，再补任务与任务材料表。 |
| `migration_interface_copy.sql` | 可选的数据标签兼容更新；逐项只替换匹配到的旧标签，不改字典代码或业务记录。 |

上述脚本面向不同历史版本，不应机械地对每个库全部重放。当前常规升级清单均使用连接选中的 schema；仅历史追溯脚本 `migration_enterprise_isolation.sql` 仍固定 `USE medical_valley` 且按名称回填，不在当前升级清单内，禁止为补结构运行。列/索引存在性检查不等于验证类型和约束一致，遇到已有定义不同应先人工核对，不能靠重放强行修正。迁移顺序应以实际缺项和依赖为准，详细字段见 [数据库设计](../../docs/04-database-design.md)。

### 迁移状态核对（2026-10-15）

本次只核对了仓库脚本、bootstrap、Mapper 依赖与文档，未连接任何业务数据库；当前目标库的实际迁移状态仍未知。此前交接记录称 `migration_apply_material.sql` 和 `migration_apply_task.sql` 已在业务库执行，而本文件原有段落称任务迁移未在业务库执行；两条记录冲突，不能据此判定当前 schema。需要在确认目标环境后，通过只读 schema 检查逐项对照上表，再更新本节记录。没有授权时不得执行迁移。

反馈回复迁移必须在部署读取新字段的服务版本前完成。历史企业账号需按核验流程恢复授权；历史提交者不会自动回填。升级后旧管理端会话重新登录。

聊天限流不新增表，不需要 SQL 迁移。知识文档、片段、核验审计及模型/聊天记录也是备份范围。新装、升级与测试数据库步骤见 [部署与配置](../../docs/07-deployment-and-configuration.md)。

## 界面文案统一

`migration_interface_copy.sql` 仅更新已确认的旧字典标签（水电维修、设施建议、预留、到期、超时），不改变类型、代码或业务记录。脚本无固定 `USE`，可重复执行，非约定旧标签不会被覆盖。部署前核实目标库；2026-10-20 已仅在新建临时实例的合成样本执行与重放，未执行业务库迁移。新版前端按字典类型和代码统一显示旧库返回的标签，因此页面更新不依赖执行此脚本。初始化脚本已同步新标签。


### 企业助手办理任务（2026-10-15）

`migration_apply_task.sql` 新建 `mv_apply_task`、`mv_apply_task_material`。存量库先确保已执行 `migration_apply_material.sql`，再执行任务迁移；无固定 `USE`，无存量数据改写。新装 bootstrap 已并入两表。部署前需核实目标数据库并备份；是否已在业务库执行以本文件「迁移状态核对」为准，当前记录存在冲突且尚未通过 schema 查询消解。

任务归属为登录企业账号 ID，所有写操作按账号 → 任务加锁，revision 防止旧草稿覆盖；材料先保存在任务中，确认提交时在同一事务内创建申请、复制材料、记录申请编号。重复提交同一已提交任务返回原结果。任务草稿和正式材料各自保留文件内容。

隔离回归需额外设置 `APPLY_TASK_DB_TEST=true`，且 `DB_URL` 必须明确指向经核实的隔离 MySQL schema；用本地实例时选择独立端口，不要复制历史端口作为当前目标。未满足门禁的测试是跳过而非验证通过。不得使用业务库或业务备份。

## 2026-10-20 隔离旧表升级与重放验收

`../scripts/accept_migrations.py` 使用冻结的合成旧表 `scripts/fixtures/legacy_schema.sql`，分别模拟完整缺项与“列已存在、索引缺失”的中间状态。样本代表迁移边界，不宣称还原某个历史发布版本，不使用业务备份。

脚本只接受 `/private/tmp` 内的数据目录及同级专用 Socket，先核实实例的 `@@port/@@datadir/@@socket`；拒绝 3306 和非 review 前缀，建库不使用 IF NOT EXISTS，已有同名 schema 时拒绝重跑。需要 mysql 客户端和由维护人员先准备的新临时原生实例；不启动应用、不调用模型。示例中的变量必须来自该临时实例：

```sh
python3 medical-valley-server/scripts/accept_migrations.py \
  --socket "${REVIEW_SOCKET:?请配置临时实例Socket}" \
  --expected-datadir "${REVIEW_DATADIR:?请配置新临时数据目录}" \
  --port "${REVIEW_PORT:?请核实独立端口}" \
  --prefix medical_valley_review_migration_run \
  --output-dir "${REVIEW_OUTPUT:?请配置测试输出目录}"
```

2026-10-20 在 MySQL 9.6.0 / 13389 新实例实测83项断言通过：16项常规迁移各执行两遍、原始字段/行/时间戳保留、迁移后24表的列/索引/外键与当前bootstrap一致、无名称归属回填、无伪造回复、已有提交时间保留、发号器高水位不倒退、重放保留材料二进制与聊天内容。允许的变化仅为新增字段/表、空提交时间回填和约定旧字典标签替换；自定义标签保留。完整后端回归另在迁移后的legacy样本库执行，结果见[验收记录](../../docs/16-business-acceptance.md)。

脚本成功后留下三个测试schema供检查，不自动删除；维护人员须正常关闭并销毁自己创建的整个临时实例及凭据。本轮实例已销毁与否以HANDOFF为准。该结果不证明任何业务库迁移状态，也不替代正式目标版本、真实旧结构差异和备份恢复验收。

## 候选版本24表备份恢复（历史记录）

2026-10-20 已用两个全新原生MySQL9.6.0实例完成24表合成数据跨实例备份恢复81项验证，含草稿/正式材料/知识原件、核验审计、会话、提交凭证与发号器；恢复后API27项与完整后端232项通过。没有使用业务备份或修改业务库，不能据此判定正式备份可恢复。发布/回滚顺序、GTID与私密文件策略、恢复后重登和T0之后数据处理见[发布回滚清单](../../docs/21-release-and-rollback.md)。

## 2026-10-21 开发分支报修轨迹迁移

`migration_repair_history.sql` 在 `migration_repair_workflow.sql` 所需的修订号等结构存在后，新增三个可空DATETIME(6)时间字段和 `mv_repair_event`（工单外键删除级联、repair_id/revision唯一键）。不回填历史时间，无固定USE，重复执行保留已有时间与轨迹。新装bootstrap和init.sh已同步为25表。

先确认目标实例/schema、结构差异与备份方案；在明确指定的schema执行迁移后再运行新代码。回滚应用时保留新增结构与数据；本轮只执行临时合成库演练，未操作业务库。详细口径、回归记录见[报修工作流](../../docs/15-repair-workflow.md)。上文24表候选验收属于之前版本，不能代替新增轨迹表的验证。

本轮开发分支实际验证：MySQL9.6.0迁移重放89项、25表合成数据跨实例恢复84项、完整后端241项（0跳过）通过；不代表正式目标MySQL版本或真实业务备份的验收。细节见上述报修工作流记录。

## 2026-10-22 须改密生命周期迁移

新增migration_password_change_required.sql，依赖mv_admin_user与mv_enterprise_user，使用连接选中的schema，无固定USE；新增password_change_required TINYINT(1) NOT NULL DEFAULT 0。同名列类型/非空/默认值不兼容时拒绝，不覆盖定义。MySQL DDL不提供整体回滚：异常后核对部分完成项，修正后可重跑，保留所有账号数据/标记；不自动清标记或DROP列。

新装bootstrap的演示管理员显式须改密；存量迁移只补结构，不按用户名、盐或哈希识别默认口令。负责人须核定正式账号ID、初始化证据及会话处理；未知不等于安全。部署此代码前必须补齐列，本轮仅在独立临时合成库验证，未连接业务库。不要对存量库执行DROP重建的bootstrap。

新旧版本不可在标记激活后混跑；回退不识别标记的旧版须关闭外部入口或使用同等门禁版本，仅撤销会话不足。旧HTTP验收脚本的业务测试账号须先完成自助改密；不要为验收清空真实账号标记。锁序、双域会话语义及实测范围见[本地验收](../../docs/reviews/20261021-p0-baseline/11-password-lifecycle-validation.md)。
