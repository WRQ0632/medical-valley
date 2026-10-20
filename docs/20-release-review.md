# 20 交付前累计改动与迁移复核

2026-10-20，基于 `main / 2e5516c` 的累计未提交改动完成本轮复核。保留已有修改，没有提交、推送或执行业务库迁移。

## 审查范围与结论

核对了认证拦截器与异步线程清理、双端Token域、禁用账号错误码、权限切面和材料控制器、受保护下载、正式申请共享校验、早期启动检查与配置、AI/状态作业开关、字典/列表竞态，以及相关测试和文档。其余累计页面修改主要是样式与响应式布局，结合本轮前端测试、类型检查、构建和lint核对；本轮没有重新穷举所有浏览器页面。

未发现需要改变既有认证域或权限矩阵的证据。物业 `property` 有 `apply:view`，按当前设计可以读取、下载申请材料；审批和删除仍要求对应写权限。最初新增HTTP断言误将物业只读访问预期为403，实际返回200后核对 `AuthUser.permissions()`、权限快照和文档，纠正了测试，没有为符合错误假设改权限。

本轮修复以下可复现问题：

| 位置 | 根因与复现 | 修复与回归 |
|---|---|---|
| `config/StartupSafetyEnvironmentPostProcessor.java` | 只检查显式active profiles，`spring.profiles.default=test/prod` 生效时遗漏限制。两个最小上下文回归修复前均未抛异常；上下文没有数据源或模型客户端。 | 使用 `environment.acceptsProfiles`，默认test同样拒绝真实AI/状态作业，默认prod拒绝mock。两项回归进入完整后端测试。 |
| `medical-valley-web/src/views/park/apply/index.vue` | A材料请求慢、切换B后B先完成，A的结果/错误又覆盖B。实际SFC setup中控制Promise顺序，旧成功覆盖文件ID、旧失败写入错误，两项均先失败。 | 材料列表增加请求序号，结果、错误、finally均只由最新请求更新；修复后回归通过。 |
| `sql/migration_ai.sql`、`migration_id_generator.sql`、`migration_session.sql`、`migration_repair_enterprise_name.sql` | 固定 `USE medical_valley`，不服从连接选中的隔离schema；新实例无该schema时实际报1049。若实例恰有同名库则存在误选目标风险，本轮未创建/访问该库。 | 移除固定USE，使用明确选中的schema。报修名称列和索引分别幂等补齐，支持重放；实际运行仓库SQL原文，不在测试时替换schema名。 |
| `sql/migration_settlement_ownership.sql` | 列和索引检查绑定，列已存在但索引缺失时静默漏补；部分迁移样本的结构比对失败。 | 三表owner索引独立检查，接受以owner为首列的等价索引；重复执行不重复创建。 |
| `sql/migration_apply_record_profile.sql` | 回填submit_time触发ON UPDATE，历史updated_at变为迁移当天；原始字段保留断言失败并查到具体时间变化。 | 回填时显式保留updated_at；已有submit_time保持不变。 |

另修正 `RepairSubmissionIntegrationTest` 的种子依赖：原测试硬编码管理员ID=6，在旧表合成样本上报“无权创建工单”；改为创建独立管理员并在finally清理，使测试不依赖bootstrap演示账号。未放松真实服务端权限。

## 迁移验收

独立原生MySQL **9.6.0 / 13389**，全新 `/private/tmp` 数据目录、专用Socket，使用 `--no-defaults`，核实 `@@version/@@port/@@datadir/@@socket` 后才创建测试schema。没有使用业务库、业务备份或现有本地数据目录。

新增 `medical-valley-server/scripts/accept_migrations.py` 和冻结的 `scripts/fixtures/legacy_schema.sql`。样本代表迁移前缺项，不宣称还原任一实际历史发布版本。16项常规迁移依赖顺序见脚本 `MIGRATIONS`，历史按企业名回填的 `migration_enterprise_isolation.sql` 不执行。

两组样本各执行首次升级及原文重放，**83项断言通过**：

- 原11张基础表的旧字段和行保留；新增结构后24张表与bootstrap的列定义、索引和外键列关系一致。比较忽略列顺序、索引名称和自增计数。
- 部分已迁移样本包含缺失索引、另名等价索引、既有企业关联、提交账号和提交时间；保留这些值，不将同名企业自动绑定或自动核验。
- 允许按created_at回填空提交时间，但保留updated_at和已有提交时间；不从原反馈伪造回复；只替换约定旧字典标签，保留自定义标签。
- 发号器较大计数不倒退；插入合成材料原件和聊天记录后，再次迁移不改变数据或结构。
- 3306端口、业务schema名称、非临时数据目录三类输入均在连接前退出2；已存在同名前缀schema拒绝复用。

这是合成结构和数据上的验收，不证明目标业务库已迁移。已有列类型/约束错误、异构历史分支、迁移期间并发写入、DDL故障后的恢复、正式版本和业务备份恢复均需针对明确目标另行验证。

## 实际验证

后端连接升级后的 `medical_valley_review_final_legacy`，随机应用账号只授予该schema权限，`test` profile、AI/mock/状态作业均关闭，四类数据库测试门禁开启。

| 验证 | 本轮实际结果 |
|---|---|
| 隔离配置下 `./mvnw -o test` | 232通过，0失败/错误/跳过 |
| `./mvnw -o -DskipTests package` | 通过 |
| `scripts/accept_business.py` 对本机18089后端 | 63项真实HTTP/业务断言通过 |
| `scripts/accept_materials.py` 对同一后端 | 82项通过，新增物业只读及跨域/匿名下载断言；与原件逐字节比对 |
| 前端 `npm test` | 99通过，0失败/跳过 |
| 前端 `npm run build` / `npm run lint` | vue-tsc、Vite、oxlint、eslint通过 |
| `git diff --check` | 通过 |

审查的配置文件没有默认数据源地址/密码；本地 `application.local.yml` 被忽略且不在打包资源目录，未读取其内容。对本轮文件只报告路径的凭据模式检查未发现私钥或疑似live key，但模式检查不等于全面凭据审计；未回显真实密钥、密码或Token。

HTTP检查覆盖注册登录、审批核验/同名账号隔离、管理与企业认证域、物业写权限拒绝、报修幂等/版本冲突/终态、反馈原文保留、草稿/附件/提交，以及材料下载。模型配置在测试前后均为0，未请求真实模型。下载的HTTP通过不替代本轮未重复的全量浏览器验收；上一轮正常登录/上传下载的浏览器证据见[业务记录](16-business-acceptance.md)。

## 交付边界与证据

正式部署数据库版本尚未确认，MySQL9.7及GitHub Actions首次成功仍无证据；本轮未执行生产迁移，也不评估真实模型/RAG/OCR/证照真实性。

安全报告保留于本地 `release-review-20261020` 证据目录（绝对路径及资源清理状态见根目录HANDOFF）。包含迁移83项、后端232项摘要及两套HTTP结果，不包含随机账号或会话。临时服务、实例和凭据在结束时清理，复现需重新创建环境，不能复用旧包装器的已删除配置。
