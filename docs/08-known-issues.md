# 08 已知问题与遗留代码

以下为代码分析中发现的现存问题、不一致与待改进点，供后续维护参考。

## 当前未完成与优化边界

| 项目 | 当前事实 | 后续工作 |
|---|---|---|
| 真实模型与 RAG 质量 | 模型接入代码已实现，按项目安排暂缓真实联调；mock 不检索 | 使用目标模型验证检索命中、拒答、工具调用和费用 |
| 交付环境验收 | 临时库回归、部分 HTTP/UI 检查通过；备份恢复演练与单实例负载实测（非正式基准）已在独立临时实例完成（见 [部署与配置](07-deployment-and-configuration.md)） | 目标数据库兼容性、实际业务流程、正式环境备份恢复复核与持续负载验收 |
| 多实例 AI 保护 | 单进程限流与并发控制已实现；重启清零 | 多副本部署前补共享限流与索引协调 |
| 知识规模 | 内存索引、全量重建；检索前检查摘要并读取语料 | 用真实规模测量，优化摘要查询、增量索引或采用向量数据库 |
| 文档能力 | PDF/DOCX/MD/TXT；无 OCR，不支持部门/企业私有知识域 | 按实际客户需求补扫描件解析与更细权限 |
| 模型中断与预算 | SSE 截止会关连接，真实调用持有名额到结束；不统计费用配额 | 如有需求，补供应商取消机制、Token 预算及监控 |
| AI Agent 后续业务 | 智能客服与报修草稿确认已实现；管理端自然语言查数的只读统计工具底座已完成（2026-10-12，见 [AI 规划](09-ai-agent-plan.md) 步骤 3） | 真实模型工具选择准确率与回答质量待联调验证；招商辅助、工单闭环仍待实施 |

2026-10-12 阶段完整后端构建为 71 项测试通过（0 失败、0 跳过，2026-10-12，独立临时库 `medical_valley_isolation_test@127.0.0.1:13316`，用后已销毁，未调用真实模型）；前端 vue-tsc 构建与 oxlint/eslint 通过。本轮修复明细见下文各分类「已修复（2026-10-12）」条目。此前阶段性验收记录保留在专题文档。本清单不能视为已经完成商业交付认证。以下保留早期修复记录。

## 已知边界与有意保留行为（2026-10-12 复核记录）

以下行为经复核确认存在，暂不改动，供维护参考：

- **撤销核验后的可见性不对称**：撤销核验后，申请仍按 owner 分支对提交账号可见（申请 owner 分支无 `enterprise_id IS NULL` 限制），报修/反馈则不再对未核验账号可见。方向安全（不扩大数据暴露），语义有意保留——申请是核验来源单据。
- **`PasswordHasher` 明文兼容分支为非常数时间比较**：仅在存量库升级期存在（未哈希的旧密码登录时触发）；新装库种子密码已预哈希，不触发该分支。
- **`/api/settlement/auth/me` 未登录返回 400 而非 401**：该路径被拦截器放行，服务层按参数错误处理；不泄露数据，暂未调整。
- **管理端 `updateAdmin` 改密后全量踢会话**：包含操作人自己（改自己的密码后需重新登录）；该接口拿不到当前 token，无法像企业端改密一样保留当前会话。
- **同标题不同可见范围的知识文档可并存发布**：设计如此，用于按受众分版本；仅同标题且同可见范围的新发布会停用旧版。

## 后端

### 安全与数据一致性

- ~~企业注册接口无 Bean Validation，并发注册唯一键冲突返回 500。~~ **已修复（2026-10-12）**：`SettlementRegisterRequest` 增加校验（account 4~64 位字母/数字/下划线、密码最少 6 位、名称/联系人/电话长度限制）；并发注册唯一键冲突返回「账号已存在」而非 500；`GlobalExceptionHandler` 新增 `DuplicateKeyException` → 409「数据已存在，请勿重复提交」。新增 `SettlementRegisterRequestTest`（4 例）。
- ~~列表分页参数无边界校验，可传入任意 page/pageSize。~~ **已修复（2026-10-12）**：新增 `common/PageBounds` 统一分页边界（page 1~100000、pageSize 1~500，越界 400），接入企业端 5 个列表与管理端 9 个服务；`EnterpriseVerificationService.bounds` 委托该方法。
- ~~删除入驻申请不联动其核验授权，删除后账号仍保留核验标记。~~ **已修复（2026-10-12）**：`deleteApply` 删除前先锁账号再锁申请，若该申请是账号当前核验来源则同事务撤销核验并写审计，再删除；`SettlementIsolationTest` 新增回归。
- ~~删除或禁用企业不影响其名下已核验账号，账号仍可访问已删除/停用企业的数据。~~ **已修复（2026-10-12）**：企业删除或置非 active 时同事务批量撤销该企业全部已核验账号（`EnterpriseVerificationService.revokeAllForEnterprise`，审计 source="enterprise"，保留企业 ID 快照）；`EnterpriseVerificationTest` 新增 2 条回归。
- ~~修改密码后旧会话继续有效。~~ **已修复（2026-10-12）**：`SessionMapper` 新增 `deleteUserSessions(userId, userType, keepToken)`；企业端 `changePassword` 保留当前 token 踢其余会话；管理端 `updateAdmin` 改密后全量下线该管理员会话（接口拿不到当前 token）。新增 `PasswordChangeSessionTest`（4 例，Mockito）。
- ~~`AiConfigController` 六个写操作挂在 `admin:view` 权限下，只读权限账号可改模型配置。~~ **已修复（2026-10-12）**：改为 `admin:create/update/delete`（enable/disable/test 用 `admin:update`）。
- ~~`AiChatService.doChat` 两处 catch 仅捕获 Exception，Error 逃逸时准入名额不回收。~~ **已修复（2026-10-12）**：catch 放宽到 Throwable，`lease.close/complete` 后精确重抛。
- **后台工作永不结束时的处置（2026-10-13 修复）**：原硬超时依赖连接状态，软超时关闭连接后跳过回调；原测试使用硬超时小于软超时的无效配置。现已独立跟踪后台完成状态，长时间工作在连接关闭后仍告警，实际结束后幂等回收。由于没有可确认取消接口，不强制释放仍运行的工作名额，永不回调仍需排障；见 [流量控制](13-ai-traffic-control.md)。
- ~~`KnowledgeService` 构建中被并发失效打断会误报索引失败；mock/AI 关闭时索引状态含义不清。~~ **已修复（2026-10-12）**：打断（`IllegalStateException` 且代际已变）保持 pending，不再误报 failed；mock 或 AI 关闭时索引状态显式为 disabled（提示分别为「演示模式（mock）不建立索引…」与「AI 功能未启用，不建立索引」）。`KnowledgeServiceTest` 新增 2 例，详见 [知识库](10-knowledge-base.md)。

### 遗留 / 冗余代码

- ~~`service/ParkQueryService.java`（约 950 行）：聚合式「上帝服务」，与按域拆分的独立 Service（`EnterpriseService`、`ApplyService` 等）功能大量重复。当前 Controller 实际注入的是拆分后的独立 Service，`ParkQueryService` 属于遗留代码；其 `getChartData` 内部还有基于 `Math.random()` 的模拟图表数据逻辑。~~ **已修复（2026-08-14）**：全库 grep 确认零引用（含测试与配置）后已删除；其中基于 `Math.random()` 的模拟图表逻辑随之一并移除，相关图表改由真实统计接口供数（见「硬编码 / Mock 数据」一节）。
- ~~`data/ParkDataStore.java`：硬编码的演示数据（10 条企业/场地/申请等 mock 数据），未被任何业务链路引用。~~ **已修复（2026-08-14）**：全库 grep 确认零引用后已删除，`data/` 包随之移除。

### SQL 脚本与代码不一致

- ~~`mapper/ParkQueryMapper.listSettlementRepairs` 查询 `mv_repair_order.enterprise_name` 列，但 `mysql_bootstrap.sql` 的建表语句中 `mv_repair_order` **没有该列**；企业端提交报修时 `RepairUpsertRequest` 第一个参数是企业名，但 insert SQL 也未写入该列。~~ **已修复（2026-08-11）**：建表脚本补充 `enterprise_name` 列及索引，新增迁移脚本 `sql/migration_repair_enterprise_name.sql` 供存量库执行；`RepairUpsertRequest` 增加 `enterpriseName` 字段并打通 insert 链路；同时修复了 `SettlementService.submitRepair` 构造参数错位（企业名被当作报修类型、手机号被当作提交时间）的问题，提交时间改为服务端自动生成。
- ~~`dict_data.sql` 与 `optimization_v2.sql` 中 `mv_dict` 表结构不一致（后者多 `id`/`status`/审计字段），执行顺序不当可能冲突。~~ **已修复（2026-08-14）**：后端仅查询 `type`/`code`/`label`/`sort_order` 四列，故保留 `dict_data.sql` 的 `(type, code)` 复合主键版结构，舍弃 optimization_v2 版的 `id`/`status`/审计字段；字典数据以现网 12 类为准，另并入 optimization_v2 独有的 `enterprise_scale`/`admin_role`/`admin_status` 三类（共 15 类 53 行）；`mv_contract(enterprise_id, status)` 复合索引并入建表语句，`mv_dict`、`mv_enterprise_user` 全部合并进 `mysql_bootstrap.sql`（新装只需这一个脚本），`dict_data.sql` / `optimization_v2.sql` / `settlement_enterprise_user.sql` 已删除（git 历史可溯）。

### 设计局限

- ~~**内存会话**：Token 存于 `ConcurrentHashMap`，重启即全员掉线，不支持多实例。`SessionService` 接口已预留替换空间（如 Redis）。~~ **已修复（2026-08-14）**：新增 `mv_session` 表 + `SessionMapper` + `DbSessionService`（`@Primary`），会话持久化到 MySQL（用户信息 JSON 存 `payload` 列，TTL 8 小时不变，读写时顺带清理过期行），重启后登录态不失效，多实例可共享会话；`InMemorySessionService` 保留作回退/测试；存量库执行 `sql/migration_session.sql` 迁移。
- ~~**无定时任务**：合同「即将到期」（`expiring`）与工单「超时」（`timeout`）均靠状态字段手工维护，无自动流转。~~ **已修复（2026-08-14）**：启动类加 `@EnableScheduling`，新增 `job/StatusScheduler` + `mapper/StatusJobMapper` + `config/AppJobsProperties`（`app.jobs` 前缀）；合同每天 01:17 流转（过期置 `expired`、30 天内到期置 `expiring`，阈值 `app.jobs.contract-expiring-days`），工单每小时第 23 分钟流转（超 48 小时未完成置 `timeout`，阈值 `app.jobs.repair-timeout-hours`），启动后经 `ApplicationRunner` 立即执行一遍收敛存量数据；管理端手工改状态能力保留。
- ~~**ID 生成**：全部 `SELECT MAX(id)+1` 应用层取号，高并发下有主键冲突风险。~~ **已修复（2026-08-11）**：改为 `mv_id_generator` 发号器表取号（行锁 + `LAST_INSERT_ID`），并发安全；存量库执行 `sql/migration_id_generator.sql` 迁移。
- ~~**「伪分页」**：除企业列表外，所有列表接口全量返回后包分页壳，数据量大时有性能隐患。~~ **已修复（2026-08-14）**：管理端 spaces/applies/contracts/parkings/repairs/notices/feedbacks/admins 与企业端 5 个 list 全部改为服务端真分页（`LIMIT/OFFSET` + 独立 `COUNT`，筛选条件下推 `WHERE`），`PageResponse` 结构不变；各列表新增可选 `page`/`pageSize` 参数（默认 1/500，企业列表保持 1/10），对齐前端无分页 UI、全量展示的现状；企业页行业/规模分布、管理员页角色/部门分布两处「前端聚合当前页数据」的图表改由新增统计接口供数（`GET /api/enterprises/stats/distribution`、`GET /api/admins/stats/distribution`）。
- **企业归属与历史记录**：2026-10-12 已移除企业名称兜底，增加账号核验、提交账号归属与审计。历史账号默认未核验、历史提交者不自动回填，需人工依据恢复授权；见 [企业隔离](11-enterprise-isolation.md) 和 [核验管理](12-enterprise-verification.md)。
- ~~权限模型中 `apply:approve`、`repair:process`、`feedback:reply` 已定义但未挂到任何后端端点。~~ **已修复（2026-08-14）**：`repair:process` / `feedback:reply` 以逗号组合方式挂到 `PUT /api/repairs/{id}` / `PUT /api/feedbacks/{id}`（顺带修复物业角色处理工单/回复反馈被 403 的真实 bug——该角色有 `repair:process`/`feedback:reply` 但无 `*:update`）；`apply:approve` 与前端冗余的 `apply:reject` 已删除（角色集合与 `apply:update`/`apply:delete` 完全相同），前端按钮判断同步改为 `apply:update`/`apply:delete`，并在 `usePermission` 配置中补上了缺失的这两个键（此前配置无此键会导致按钮恒隐藏）。

## 前端

### 权限绕过风险

- ~~路由守卫只做登录校验，**不消费 `meta.roles`**：`property` 角色手动输入 `/park/enterprise` 的 URL 仍可进入页面（操作按钮被 `usePermission` 隐藏，数据接口由后端 403 兜底）。~~ **已修复（2026-08-11）**：`router/index.ts` 守卫增加角色校验，无权限访问时重定向回 `/park/dashboard`；同时在 `routes.ts` 补充了 vue-router 的 `RouteMeta` 模块增强，使 `to.meta.roles` 获得类型推导。注意：角色信息存于 localStorage，可被篡改绕过前端校验，接口层仍需后端 403 兜底。

### 硬编码 / Mock 数据

> ~~**产品决策（2026-08-11）**：以下数据为演示用途有意保留，项目定位为准交付产品，暂不接真实接口，后续维护请勿当作 bug 清理。~~ **该决策已于 2026-08-14 变更**：以下条目已全部接入真实接口，前端不再保留演示数据。

- ~~`park/contract` 的合同金额月度趋势图为前端硬编码数组；~~ **已接入真实接口（2026-08-14）**：新增 `GET /api/contracts/amount-trend`（按签订月份 GROUP BY 汇总近 12 个月合同金额，无数据月份补零），图表 X 轴月份与金额均来自接口，前端按元→万元换算展示；
- ~~`park/repair` 的处理时效值（响应 25 分钟、完成 4.5 小时）为硬编码；~~ **已接入真实接口（2026-08-14）**：`mv_repair_order` 无完成时间字段，无法计算真实完成时效，故该卡片改为「工单处理统计」——新增 `GET /api/repairs/stats`，展示处理中平均进度、工单完成率及各状态工单数量柱状图，均为真实聚合数据；
- ~~`park/feedback` 处理时效柱状图数据为硬编码；~~ **已接入真实接口（2026-08-14）**：新增 `GET /api/feedbacks/stats/process-time`（基于 `mv_feedback.process_time` 按类型分组求平均处理时长），柱状图改为按反馈类型展示真实平均处理时长；
- ~~企业端 `settlement/portal` 工作台的申请状态统计与公告列表为静态数据，未接接口；~~ **已接入真实接口（2026-08-11）**：申请状态统计改为按本企业申请列表聚合，最新公告调 `/api/settlement/notices/list`；
- ~~`ParkHeader.vue` 通知下拉内容为硬编码 mock。~~ **已接入真实接口（2026-08-14）**：改为调 `GET /api/notices?range=week`（近一周已发布公告），为空时回退取最新 5 条已发布公告；未读标记为前端本地状态（后端无已读记录），「全部已读」仅影响当前会话。

### 已封装未使用的组件

- ~~`components/common/DataTable.vue`、`components/layout/PageContainer.vue` 已封装但各页面均手写 `<table>` / 容器，未实际使用。~~ **已清理（2026-08-11）**：两个组件文件及 `components/common/index.ts` 中的导出已删除。
- ~~`usePermission.ts` 的 `hasAnyPermission` 已定义但视图中未调用。~~ **已清理（2026-08-11）**：已随上述清理一并删除。

### 其他

- ~~企业端接口未走统一请求封装的 token 注入与 401 处理：`http.ts` 的 401 跳转写死 `/park/login`，企业端 token 失效后会被错误地导向管理端登录页。~~ **已修复（2026-08-11）**：`http.ts` 的 401 处理改为按当前路径前缀区分所属系统——企业端清除 `settlement-*` 会话并跳 `/settlement/login`，管理端清除 `park-*` 会话并跳 `/park/login`；同时 `http.ts` 新增 `tokenKey` 请求选项，`services/settlement.ts` 已全部改为通过该选项注入企业端 token，不再手动拼 `Authorization` 头。
- ~~`ChatWidget.vue`：SSE error 事件在已有部分内容时 pop 气泡，已生成内容丢失。~~ **已修复（2026-10-12）**：已有部分内容时不再 pop 气泡，保留内容并追加 system 错误消息。
- ~~`services/knowledge.ts` 的 `IndexStatus.state` 联合类型缺少 `'disabled'`。~~ **已修复（2026-10-12）**：已补齐，与后端 mock/AI 关闭时的索引停用状态一致。
- 企业端登录态未纳入 Pinia，散落在 `settlement-*` localStorage 键中直接操作，与管理端风格不统一。
- ~~前端「有界面没实现」项（两轮审计共 29+15 处，含 8 个导出死按钮、4 个假详情、顶栏搜索/记住我/联系管理员、合同快捷统计写死值等）。~~ **已修复（2026-10-13）**：导出统一接 `utils/exportCsv`（带 BOM CSV + 按筛选拉全量）；报修/公告/反馈/管理员「查看」接 `components/common/DetailDialog`；顶栏搜索新增 `/park/search` 结果页（⌘K 聚焦）；「记住我」持久化账号回填；「忘记密码/联系系统管理员」跳 `/help`；合同快捷统计接真实接口（本月签订/全部合同/平均金额/租赁占比）；notice/admin 列表头计数改用服务端 `total`；dashboard 图表月份标签按当前月生成、运营提醒初始改空态；「批量分配」「个人中心/账号设置」「数据报表」假按钮移除；审批拒绝补原因输入；公告浏览量只读；企业端报修类型删除字典外 `other` 选项。剩余未修：通知已读持久化与车位批量分配（均需后端接口）、空间楼栋与停车区域写死（待确认是否物理固定）、help 页联系方式占位值（待提供真实值）、企业端登录态 Pinia 收口。

## 文档与配置

- ~~`sql/mysql_bootstrap.sql` 种子管理员密码与列默认值为明文 `'123456'`。~~ **已修复（2026-10-12）**：改为预计算 PBKDF2 哈希（`pbkdf2$120000$...`，由项目 `PasswordHasher` 生成并验证 `matches`/`needsUpgrade` 行为正确）；`PasswordHasher` 的明文兼容分支保留，仅用于存量库升级。
- ~~根目录 `README.md` 称使用「JWT Token 认证」，实际为 UUID 随机 Token + 内存会话，无 JWT 依赖。~~ **已修复（2026-08-11）**：README 技术栈描述已改为「Token 会话认证（UUID 随机 Token + 服务端会话，PBKDF2 密码加密）」。
- ~~`README.md` 中的初始化脚本路径 `scripts/init.sql` 已过时，实际位于 `sql/` 目录。~~ **已修复（2026-08-11）**：README 启动步骤已改为 `sql/` 目录下四个脚本的完整初始化命令。
- ~~`application-mysql.example.yml` 配置了 `mapper-locations: classpath:/mapper/**/*.xml`，但项目无 XML Mapper 目录，该配置不生效。~~ **已修复（2026-08-14）**：示例文件删除 `mapper-locations`（及未被使用的 `type-aliases-package`），改为与 `application.yml` 一致的 `mybatis.configuration.map-underscore-to-camel-case: true`；项目 SQL 全部走注解，无 XML Mapper。
- ~~前端 `npm run lint` 存在 9 个历史错误（未使用变量、`any` 类型）。~~ **已修复（2026-08-11）**：已全部清理，lint 与 `vue-tsc` 类型检查均通过。

## 分页与统计修复（2026-10-13）

此前部分页面仅读取前 500 条并在前端筛选或计算统计，已修复管理端 8 个业务页面、企业端 5 个列表与工作台。全量统计与当前页数据分别读取；远程搜索、过期响应、末页删除与统计失败状态同步处理。完整后端 80 项、前端 6 项回归通过；范围和口径见 [分页与统计](14-server-pagination.md)。目标园区浏览器业务验收、就绪检查与完整交付部署包仍待完成。

## 评审修复（2026-10-13，第二轮评审 4 高 6 中）

- ~~密码重置完成后，竞态窗口内用旧密码验证过的登录仍能签发有效会话。~~ **已修复（2026-10-13）**：管理端/企业端登录与两侧改密共用账号行锁（`FOR UPDATE`），密码校验、会话签发、改密撤销串行；`AuthService.login` 补事务边界。`PasswordChangeSessionTest` 扩至 9 例。
- ~~企业端改密原文哈希、登录却 trim，可保存一个无法登录的新密码。~~ **已修复（2026-10-13）**：注册/登录/改密全端保留密码原文，首尾空白密码在设置时被拒绝；前端注册与改密表单同步提示。
- ~~车位编辑表单不传 `enterpriseId`，后端把缺省解释为解除关联，编辑即丢企业关联。~~ **已修复（2026-10-13）**：车位响应新增 `enterpriseId`（`ParkingSpaceItem` 与列表/详情 SQL），前端编辑表单回填并回传；`enterpriseId=null` 保留“明确解除关联”语义。`ServerPaginationIntegrationTest` 新增回环回归。
- ~~企业端退出登录只清本地键，不撤销服务器会话（且残留 `settlement-user`）。~~ **已修复（2026-10-13）**：`handleLogout` 先调 `POST /api/settlement/auth/logout` 撤销服务端会话，finally 中清理全部四个 `settlement-*` 键再跳转；注销请求失败不阻塞本地退出。
- ~~管理端公告列表固定 `status='published'`，草稿/已下线公告无法再找回编辑。~~ **已修复（2026-10-13）**：`listNotices`/`countNoticesByFilter` 新增 `status` 参数（缺省仍仅已发布，兼容顶栏通知铃铛；`all` 返回全部状态），公告页新增状态筛选下拉；`ListSummaryMapper` 公告汇总同步放开全状态。集成测试补 all/draft/缺省三组断言。
- ~~企业管理页无请求序号保护，旧筛选响应可覆盖新结果。~~ **已修复（2026-10-13）**：迁移至 `useServerList`（自带代际保护与末页回退），保留回车搜索语义（`appliedKeyword`），导出口径与列表筛选一致。
- ~~申请拒绝原因已保存但企业端不可见。~~ **已修复（2026-10-13）**：`SettlementApplyItem` 与查询补 `reason` 字段，企业端申请列表新增「审核备注」列展示驳回原因；`SettlementIsolationTest` 补贯通断言。
- ~~仪表盘「场地使用趋势」实为按窗口最大值归一化的合同数量，任何非空窗口都出现 100% 峰值。~~ **已修复（2026-10-13）**：改为「合同签订趋势」——`DashboardChartDataResponse.spaceTrendData` 更名 `contractTrendData` 并返回原始月度签订数（不归一化），前端图表标题/副标题/Y 轴（去掉 50–100% 区间与 % 单位）同步更正。
- ~~前后端权限矩阵漂移（park 删除权、property 车位增改、repair 处理权双向不一致）。~~ **已修复（2026-10-13）**：以前端对齐后端 `AuthUser` 与本文档矩阵（删除类放开给 park，车位增改/分配放开给 property，`repair:update` 不含 property、`repair:process` 含全部角色；报修编辑按钮按后端端点规则 `repair:update || repair:process` 显隐；`space:assign` 更名 `space:allocate`，移除无后端对应的 `parking:checkin`）。后端新增 `AuthUserPermissionsTest` 快照、前端新增 `tests/permission-config.test.mjs` 双向锁定矩阵。
- ~~管理端新建报修默认时间用 `toISOString()`（UTC），上海时区偏差 8 小时。~~ **已修复（2026-10-13）**：默认提交时间改本地时区格式化；公告发布日期、企业入驻日期、入驻申请日期、合同签订/到期日期、管理端反馈提交时间五处同模式默认值一并修复（0–8 点会差一天）。

验证：后端 `./mvnw test` 109 项通过（29 项库隔离用例按既有门禁跳过，未连接业务库）；前端 `npm test` 15 项、`npm run build`（含 vue-tsc）、`oxlint`/`eslint` 全部通过。公告状态筛选、车位关联回环等库级断言已随 `ServerPaginationIntegrationTest`/`SettlementIsolationTest` 更新，待下一次隔离库演练时执行确认。

## 非必须改进落地（2026-10-13）

- **最后可用超级管理员保护**：`AdminService.updateAdmin` / `deleteAdmin` 拒绝删除、禁用或降级最后一个 enabled 的 super 账号（`countEnabledSuperAdmins()` 为 FOR UPDATE 锁定读）。新增 `AdminServiceTest`（7 例）。
- **操作日志补全上下文**：新增 `RequestIdFilter`（每请求短 UUID 写入 MDC `requestId`），`OperationLogAspect` 日志在原有方法/类型/耗时之外携带操作者（管理端 姓名(角色)#ID、企业端 账号#ID）、资源 ID（首个 Long 参数）与请求关联 ID。新增 `OperationLogAspectTest`（3 例）。
- **前后端契约检查**：新增 `tests/dict-contract.test.mjs`（前端引用的字典 type/code 必须与 `mysql_bootstrap.sql` 种子数据一致）与 `tests/api-contract.test.mjs`（前端消费的响应字段必须存在于后端 record）。后者落地即抓到两处真实漂移并已修复：`ContractItem`/`SpaceItem` 后端补返回 `enterpriseId`，前端合同与场地编辑表单不再按企业名称反查兜底（与车位问题 3 同类）。
- ~~企业端前端状态/类型标签全部硬编码，与管理端字典源不一致（改字典文案企业端不跟随）；工作台加载失败静默。~~ **已修复（2026-10-13）**：企业端 repair/feedback/apply/contract/notice/portal 六页状态与类型文案改走 `getDictLabel`/`getDictOptions`（与管理端同源，字典由 `main.ts` 启动时加载），颜色/图标等展示属性保留在前端；portal 加载失败补 `ElMessage` 错误提示。剩余差异仅企业端登录态未收口 Pinia（收益低，继续挂账）。
