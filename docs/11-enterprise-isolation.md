# 企业身份核验与业务数据隔离

> 文档同步：2026-10-12。当前全项目状态见 [文档索引](README.md)，完整升级步骤见 [部署与配置](07-deployment-and-configuration.md)；下文阶段验证记录保留各自范围。

## 修复后的访问规则

- 自助注册保存账号和申报企业名称，不按名称关联企业；账号为 pending，可登录、查看公告、使用公开知识库和提交申请。
- 企业端申请始终绑定当前账号 `owner_user_id`，提交时不关联已有企业。待审核或审核中不能重复申请，已核验账号不能通过重新申请自行换绑企业。
- 管理员核实申请人的企业身份和授权后审批通过，按申请确定企业档案，仅核验该申请的提交账号；同名的其他账号不会被激活或获得企业权限。审批通过弹窗明确提示这一授权结果。已禁用账号不会因审批被自动启用。
- 企业用户的 `enterprise_verified` 为 true 时，其 `enterprise_id` 才参与企业数据查询；身份及账号状态每次请求从数据库读取。
- 合同只允许核验后的企业 ID 查询。申请可查询核验企业的记录或本人提交的记录；报修、反馈可查询核验企业的记录，以及本人提交且尚未关联企业的记录。列表与 COUNT 使用一致条件，完全移除名称兜底。
- 企业端报修和反馈绑定当前提交账号，未核验时不写入企业 ID。明确归属其他企业的数据不因为同名或提交账号相同而开放。
- 当前申请的审批改为非通过状态时撤销账号核验；已关联企业的申请禁止修改企业名称，撤回后也不能通过改名重新授权其他企业；需要重新提交申请并核验。
- 删除入驻申请时先锁账号再锁申请；若该申请是账号当前核验来源，同事务撤销该账号的核验并写入审计，再删除申请。
- 企业被删除或置为非 active 时，同事务批量撤销该企业名下全部已核验账号；审计来源标记为 `enterprise`，并保留企业 ID 快照。
- 资料页面展示「企业归属待核验」。禁用或删除企业账号后，旧 Token 不能继续访问业务、AI 工具或知识来源。

管理员审批是身份核验的人工环节，需要核实证照、联系人授权等实际依据；目前没有外部工商认证或自动证照验证。企业名称只是申报信息。

## 存量升级

先备份数据库，在已确认的目标 schema 核对相关字段、类型和索引。企业用户、申请、报修或反馈表缺少 `enterprise_id` 列/索引时，仅执行 `medical-valley-server/sql/migration_enterprise_isolation_schema.sql` 补结构；再按目标库实际缺项执行 `migration_settlement_ownership.sql` 和 `migration_enterprise_verification.sql`，然后部署匹配版本的服务及前端。不要运行按名称回填的历史脚本 `migration_enterprise_isolation.sql`，不要在存量库运行 bootstrap，也不要从迁移文件存在与否推断目标库状态。新装 bootstrap 已包含这些字段。

结构迁移只添加缺失列和索引，不更新业务记录；归属迁移添加核验标记和提交账号字段，不删除记录、不自动回填提交账号或将历史账号标记为已核验。重复执行结构迁移不会修改既有 `enterprise_id` 值；执行前仍须检查列类型和索引定义是否符合预期。

历史企业 ID 曾经可能来自名称自动关联，不能直接批量标记为已核验。管理员应逐账号核对真实企业归属后，在新增的企业账号核验页面选择明确企业 ID 并填写依据，系统统一记录授权与审计；不要手工改核验标记或用企业名称批量 JOIN 授权。见 [企业账号核验管理](12-enterprise-verification.md)。

历史记录 `owner_user_id` 默认 NULL；无法确定归属的记录仅管理端可见。核实历史申请的真实提交账号后，可按明确的申请 ID 和账号 ID 补齐 owner_user_id，并核对用户 apply_id，再通过管理端审批完成关联。报修和反馈也只能按已核实的记录归属补齐企业 ID 或提交账号，禁止按同名自动认领。

升级后企业端历史列表可能减少或为空，这是取消不可靠名称授权后的预期行为。原始记录保留。应在切换前完成关键账号的身份核验和必要的数据归属整理。

## 验证

`SettlementIsolationTest` 使用实际 MyBatis 查询和独立 MySQL 库，默认跳过；显式设置 `ISOLATION_DB_TEST=true`、`DB_URL`、`DB_USERNAME`、`DB_PASSWORD` 后运行。测试事务回滚业务测试数据，但 Spring 启动任务会更新合同/工单状态，因此只能用隔离测试库。使用本机已核实的 `REVIEW_DB_*` 配置替换变量；不要复制历史临时端口作为当前连接目标。

```sh
DB_URL="${REVIEW_DB_URL:?set a verified isolated MySQL URL}" \
DB_USERNAME="${REVIEW_DB_USERNAME:?set the isolated DB username}" \
DB_PASSWORD="${REVIEW_DB_PASSWORD?set the isolated DB password; it may be empty}" \
APP_AI_ENABLED=false ISOLATION_DB_TEST=true \
./medical-valley-server/mvnw -f medical-valley-server/pom.xml -Dtest='SettlementIsolationTest,EnterpriseVerificationTest,ReviewRegressionIntegrationTest,ContractStatsIsolationTest' test
```

覆盖同名企业注册不授予权限、本人申请与重复提交、待审核登录、人工审批前后隔离、企业改名、撤回核验、旧的未核验绑定、列表与总数、报修反馈提交者隔离、审批不能启用禁用账号、旧 Token 禁用与删除失效。

2026-10-12 验证结果：完整后端构建及 20 项测试全部通过（含 4 项真实 MySQL 隔离回归），前端类型检查、生产构建与 lint 通过。临时 MySQL 9.6 库的新装 bootstrap 和存量库迁移重复执行均通过，未修改现有业务库。正式环境数据库版本及真实企业身份仍须按部署环境核验。

2026-10-12 复审修复：账号与申请的锁定读取返回数据库最新完整状态并绕过 MyBatis 缓存，审批和提交统一先锁账号、再锁申请。新增“撤回后改名审批”和“旧事务快照下另一事务已提交”的回归测试；完整后端构建与 22 项测试通过，其中 6 项实际 MySQL 隔离测试。此次未增加数据库字段，无新增迁移脚本。

2026-10-12 复审修复（第二轮）：删除入驻申请联动撤销核验（先锁账号再锁申请、同事务撤销并审计）、企业删除或置非 active 批量撤销该企业全部已核验账号（审计 source="enterprise"、保留企业 ID 快照）已修复并补回归——`SettlementIsolationTest` 与 `EnterpriseVerificationTest`（新增 2 条）各新增用例。完整后端构建与 51 项测试通过（0 失败、0 跳过），使用独立临时库 `medical_valley_isolation_test@127.0.0.1:13316`；前端 vue-tsc 构建与 oxlint/eslint 通过；未调用真实模型。此次未增加数据库字段，无新增迁移脚本。
