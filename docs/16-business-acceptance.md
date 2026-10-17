# 双端业务验收记录（2026-10-14；2026-10-15 收尾复核）

## 环境与边界

本轮使用本机独立 MySQL 9.6.0 临时实例（端口 `13327`，schema `medical_valley_review_acceptance`）、后端 `18080` 和 Vite 前端 `15173`。数据由 bootstrap 种子和本轮合成企业、合同、报修、反馈、公告及车位构成。`APP_AI_ENABLED=false`，未调用真实模型 API，也未连接 `127.0.0.1:3306/medical_valley`。验收结束后 schema、临时 MySQL 数据目录和服务均已清理。

本轮验证的是代表性浏览器业务链路与 HTTP 权限边界，不是完整回归套件。数据库版本为 MySQL 9.6.0，尚未在仓库计划验证目标 MySQL 9.7 LTS 上重放本轮业务流程；正式部署数据库版本尚未确认。

## 已覆盖并通过

| 流程 | 实测结果 |
|---|---|
| 企业注册、登录与重复申请检查 | 合成账号 A、B 均可注册并登录。A 提交申请 `SQ202610140081` 后进入待审核；再次提交后页面仍仅保留一条申请记录。 |
| 核验与审计 | 超级管理员通过 A 的申请并完成企业归属核验；企业账号页显示已核验及绑定企业，审计记录包含操作者、来源申请、核验证据。物业角色能查看账号记录，但核验目标查询和核验写入分别返回 `403`。 |
| 合同与企业隔离 | 管理端创建合同 `ACCEPT-20261014-A`。A 的合同列表返回 1 条，B 返回 0 条；A、B 注册时填报了相同企业名称，未核验的 B 没有按名称继承 A 的数据。 |
| 报修闭环与终态 | A 创建报修 `BX202610140101`。物业角色将其从待处理更新为处理中，再更新为已完成；A 刷新后看到完成状态。完成后的状态选项不允许重新打开工单。A 的报修列表有 1 条，B 为 0 条。 |
| 入驻申请驳回 | B 的申请 `SQ202610140082` 被管理员附带原因驳回；B 刷新后能看到“已拒绝”和完整原因。 |
| 公告状态与可见性 | 管理端创建公告草稿；企业端未显示草稿。管理员发布后，企业端显示相同标题和正文。 |
| 场地和车位操作 | 管理端新增场地并关联 A，保存后列表显示“使用中”和企业名称。车位新增、分页定位、状态编辑成功，汇总占用数同步变化。 |
| 角色与会话边界 | `GET /api/admins`：super `200`、park/property `403`、未登录 `401`；物业报修列表 `200`、物业核验目标查询/写入 `403`、park 核验目标查询 `200`。管理端令牌访问企业端合同接口、企业端令牌访问管理端管理员接口均为 `401`。管理员注销返回 `200`，随后同令牌查询 `/api/auth/me` 返回 `401`。 |

浏览器截图保存在临时证据目录 `/private/tmp/mv-acceptance-20261014/`，包括 `enterprise-verified.png`、`verification-audit.png`、`enterprise-contract.png`、`enterprise-repair-completed.png`、`enterprise-rejection-result.png`、`enterprise-published-announcement.png`、`feedback-no-reply-field.png` 与 `property-dashboard-actions.png`。临时目录可能随系统清理。

## 首轮验收发现的问题（2026-10-14 修复前现场）

以下两项是在 2026-10-14 首轮验收中实测发现的问题，随后已按本页「验收发现修复」一节更新代码。截图和动态结果记录的是修复前状态；截至 2026-10-15，修复后的业务页面仍未在浏览器复验。

### 中：反馈标成“已回复”后，没有回复内容可填写或查看

- 位置：[`FeedbackUpsertRequest.java`](../medical-valley-server/src/main/java/com/medicalvalley/server/modules/feedback/FeedbackUpsertRequest.java#L16)、[`FeedbackItem.java`](../medical-valley-server/src/main/java/com/medicalvalley/server/modules/feedback/FeedbackItem.java#L13)、[`mysql_bootstrap.sql`](../medical-valley-server/sql/mysql_bootstrap.sql#L184)、[`park/feedback/index.vue`](../medical-valley-web/src/views/park/feedback/index.vue#L368) 与 [`settlement/feedback/index.vue`](../medical-valley-web/src/views/settlement/feedback/index.vue#L133)。
- 根因：反馈 DTO、响应和表结构只有原始 `content`、状态及处理时长；“回复”操作只是预设处理状态，处理表单仍编辑原反馈内容。
- 动态证据：A 提交 `FB202610140101`；物业端打开“回复”并将状态设为已回复后保存。企业端看到的仍是原反馈正文、已回复状态和处理时长，没有处理回复。浏览器证据为 `feedback-no-reply-field.png`、`enterprise-feedback.png`。
- 最小修复：为回复内容增加独立持久化字段，贯通迁移、请求/响应 DTO、Mapper 与企业端展示；不要用处理人员改写原始反馈内容来充当回复。

### 低：物业角色会看到无权使用的仪表盘快捷操作

- 位置：[`dashboard/index.vue`](../medical-valley-web/src/views/park/dashboard/index.vue#L71)、[`dashboard/index.vue`](../medical-valley-web/src/views/park/dashboard/index.vue#L196)、[`dashboard/index.vue`](../medical-valley-web/src/views/park/dashboard/index.vue#L276)。
- 根因：快捷操作数组和“新增企业”按钮没有按角色权限筛选。
- 动态证据：property 登录后的仪表盘显示“新增企业”和“场地分配”；点击“新增企业”后被路由守卫送回仪表盘。直接 HTTP 探针也确认管理员写接口仍返回 `403`，因此这是界面误导，不是后端越权。截图为 `property-dashboard-actions.png`。
- 最小修复：按 `hasPermission` 过滤快捷操作，并对顶部“新增企业”按钮应用同一权限判断。

## 已知遗留复核与未覆盖范围

- **车位企业关联的旧结论已过时**：当前新增/编辑弹窗已有企业选择，另有批量关联操作与权限检查。2026-10-15 浏览器未登录业务页面，不能声称这些修复已通过浏览器验收；`ParkingAssignmentServiceTest` 在本轮后端单元回归中通过。
- 已覆盖但未发现问题：企业核验审计、同名未核验账号的数据隔离、合同列表隔离、报修状态推进和完成态、驳回原因回传、公告草稿/发布可见性、管理端与企业端令牌分域、服务端角色权限强制、登出撤销会话。
- 反馈回复与物业仪表盘修复已在代码中；2026-10-14 的截图和动态证据是修复前现场，修复后的管理端/企业端流程仍未在浏览器实测。
- 未覆盖：计划验证目标 MySQL 9.7 兼容性、正式部署数据库版本、完整浏览器兼容矩阵、压力/多实例验证、真实 AI/RAG 质量、OCR、当前 24 张表 schema 的备份恢复，以及目标环境部署。2026-10-14 代表性业务流程在 MySQL 9.6 临时库验收，不等于目标环境验收。
- 最近一次代码回归记录来自 2026-10-13：后端 128 项通过、前端 22 项通过，构建和两项 lint 通过；这不是本轮验收的重新执行结果。

## 2026-10-15 收尾复核

| 核对项 | 本轮结果 |
|---|---|
| 迁移状态 | 静态核对了 bootstrap、迁移脚本、Mapper 与迁移文档；没有连接业务库。旧交接摘要与 SQL README 对 `migration_apply_material.sql`、`migration_apply_task.sql` 是否已在业务库执行记载冲突，当前目标 schema 状态未知。 |
| 后端单元回归 | 上述 24 个无数据库测试类：120 项通过；另运行 `APP_AI_ENABLED=false ./mvnw -Dtest=AdminServiceTest test`，7 项通过。合计 127 项通过，0 失败、0 错误、0 跳过；这些是无数据库的单元测试，不代表 SQL/事务集成通过。 |
| 后端数据库回归 | 未运行。机器上仅找到 MySQL 9.6；初始化新建隔离数据目录时 `mysqld --initialize-insecure` 崩溃（SIGSEGV），没有启动后端、没有连接业务库，也没有调用真实模型。该时点计划中的 MySQL 8.4 集成验收未完成；仓库配置于 2026-10-17 改为以 MySQL 9.7 LTS 作为计划验证目标，不再将 8.4 作为验证目标，正式部署版本仍待确认。 |
| 浏览器实看 | 在隔离前端 `http://127.0.0.1:15173` 实看 `/park/login` 与 `/settlement/login`。Vite 的 API base 指向未监听的 `127.0.0.1:18081`；未提交登录、未进入业务页、未验证接口联动。原有后端与浏览器服务没有被使用。 |
| 修复后流程 | 反馈独立回复、物业仪表盘权限过滤、车位新增/编辑企业选择和批量关联均未在浏览器登录后复验；申请办理任务的新建/保存材料/提交/重复提交也未做浏览器端到端验收。 |

## 验收发现修复（2026-10-14）

- 反馈增加独立 `reply_content` 字段，园区端回复表单、API 与企业端列表贯通；更新反馈时保留原始反馈正文，新转为 `replied` 状态必须填写回复。历史 `replied` 记录的回复正文保持 NULL，不伪造历史答复。存量库部署前需执行 `medical-valley-server/sql/migration_feedback_reply.sql`。
- 园区仪表盘按 `usePermission()` 隐藏无权快捷操作，并对顶部“新增企业”按钮应用 `enterprise:create` 权限。
- 2026-10-14 修复时未运行自动化测试、构建、lint 或数据库迁移；此前动态验收截图保留修复前问题现场，不代表修复后浏览器结果。2026-10-15 新增的无数据库单元回归与登录页浏览器实看见上表；目标环境和修复后的业务流程仍待实测。

## 当前结论

代表性业务在隔离 MySQL 9.6 上有历史动态验收证据，且此前所选后端单元回归通过；这不足以证明项目除真实 AI 外已全部闭环。迁移状态、计划验证目标 MySQL 9.7 后端回归、正式部署数据库版本、修复后业务浏览器流程均未完成核验。本机业务库 `127.0.0.1:3306/medical_valley` 按项目指令不读取。

### 2026-10-17 后续核对

- 前端最新本地复核：`npm test` 77 项通过，lint 和含 vue-tsc 的生产构建通过。ECharts 与 zrender 已分成独立 vendor chunk，当前构建不再提示超过 500 KB 的单块；该拆分主要用于缓存隔离，图表页三块资源 gzip 合计约 191.16 KB，比原单块约多 17.4 KB，不代表首访负载减少。
- 后端全量套件与 MySQL 9.7 验证未运行。本机 MySQL 9.6 的临时目录初始化完成，但 mysqld 启动时在 `memory::Aligned_atomic<long>::Aligned_atomic()` 收到 SIGSEGV；隔离数据目录已删除，没有连接业务库。CI 已配置 MySQL 9.7，首次运行结果尚未确认。2026-10-17 仓库配置改为以 9.7 LTS 作为计划验证目标，正式部署数据库版本仍待确认；按用户要求不再安排 8.4 验证。
