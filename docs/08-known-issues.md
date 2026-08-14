# 08 已知问题与遗留代码

以下为代码分析中发现的现存问题、不一致与待改进点，供后续维护参考。

## 后端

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
- ~~**弱关联**：企业端数据隔离依赖 `enterprise_name` 字符串匹配，企业改名会导致数据断联。~~ **已修复（2026-08-14）**：`mv_enterprise_user` / `mv_apply_record` / `mv_repair_order` / `mv_feedback` 增加 `enterprise_id` 列（索引，非外键），存量数据按企业名回填（存量库执行 `sql/migration_enterprise_isolation.sql`）；审批通过时自动创建 `mv_enterprise` 档案并回写申请单与企业用户的 `enterprise_id`，企业端提交报修/反馈时写入 `enterprise_id`；企业端各列表以 `enterprise_id` 过滤为主、企业名匹配兜底，企业改名后数据不断联。**已知边界**：回填时企业名匹配不上 `mv_enterprise` 的历史数据（如种子用户 test1 的「康泰医疗器械有限公司」报修/反馈）`enterprise_id` 保持 NULL，仅靠名称兜底匹配可见——此类数据在企业改名后仍按旧名匹配，若企业用户表中的 `enterprise_name` 与数据行上的名称同时被改则断联；另管理端改企业名不会同步 `mv_enterprise_user.enterprise_name`（展示名以企业用户表为准）。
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
- 企业端登录态未纳入 Pinia，散落在 `settlement-*` localStorage 键中直接操作，与管理端风格不统一。

## 文档与配置

- ~~根目录 `README.md` 称使用「JWT Token 认证」，实际为 UUID 随机 Token + 内存会话，无 JWT 依赖。~~ **已修复（2026-08-11）**：README 技术栈描述已改为「Token 会话认证（UUID 随机 Token + 服务端会话，PBKDF2 密码加密）」。
- ~~`README.md` 中的初始化脚本路径 `scripts/init.sql` 已过时，实际位于 `sql/` 目录。~~ **已修复（2026-08-11）**：README 启动步骤已改为 `sql/` 目录下四个脚本的完整初始化命令。
- ~~`application-mysql.example.yml` 配置了 `mapper-locations: classpath:/mapper/**/*.xml`，但项目无 XML Mapper 目录，该配置不生效。~~ **已修复（2026-08-14）**：示例文件删除 `mapper-locations`（及未被使用的 `type-aliases-package`），改为与 `application.yml` 一致的 `mybatis.configuration.map-underscore-to-camel-case: true`；项目 SQL 全部走注解，无 XML Mapper。
- ~~前端 `npm run lint` 存在 9 个历史错误（未使用变量、`any` 类型）。~~ **已修复（2026-08-11）**：已全部清理，lint 与 `vue-tsc` 类型检查均通过。
