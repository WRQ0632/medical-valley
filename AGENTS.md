# medical-valley 项目指令

## 工作原则

- 默认中文沟通。先检查错误前提、信息缺失与实际风险；将用户提出的 Bug 原因或方案视为待验证假设，优先用代码、日志、配置或测试验证。
- 围绕当前任务做最小必要修改，保留已有未提交变更。不要顺带重构、清理数据或修复无关遗留。
- 文档描述设计意图，代码与测试用于核实当前实现；发现冲突时说明并核实，不盲从任一方。行为、接口或迁移改变时同步相关文档。
- 按需搜索和读取相关文件，不要求每次任务通读 docs。测试数量和版本以当前配置、实际输出为准，不把历史验收数字当作当前基线。

## 跨 agent 接力

- 收到“接手/继续中断任务”时先读根目录 `HANDOFF.md`，再检查 `git status --short` 和相关 diff；交接记录是待核实的现场快照，当前用户目标优先。已完成或不匹配的任务不能自动重新执行。
- 实现任务开始时、完成一个实质阶段后、验证结束或主动暂停前，更新 `HANDOFF.md`；不必每次工具调用都写。保留目标、完成标准、已做/待做、变更文件、实测命令与结果、未核实假设、运行资源和下一步。格式与接手流程见 `docs/agent-handoff.md`。
- 不等额度耗尽才写交接。接手前确认上一 agent 已停止写入，检查遗留进程/临时库；不盲目重跑非幂等操作，不覆盖未提交代码，也不为交接自动提交、推送或分享会话。

## 项目导航与约束

- `medical-valley-server/`：Java 21、Spring Boot、MyBatis 注解 SQL、MySQL；核心包为 `src/main/java/com/medicalvalley/server/`，按 Controller → Service → Mapper 分层，写入事务放在 Service。
- `medical-valley-web/`：Vue 3、TypeScript、Element Plus、ECharts、Vite；业务页面在 `src/views/`，请求封装在 `src/api/http.ts`，接口在 `src/services/`。
- 管理端 `/park` 与企业端 `/settlement` 使用独立认证域。认证是 UUID Token + `mv_session` 持久化会话，密码为 PBKDF2，不是 JWT。
- 管理端权限以 `AuthUser.permissions()` 为准，由 `@RequirePermission`/切面或显式服务端检查强制；前端按钮和路由不是安全边界，修改权限时同步前后端契约。
- 企业端归属必须以已核验 `enterprise_id` 与规则允许的 `owner_user_id` 判断，禁止按企业名称兜底授权；具体可见性规则见 docs/11、12。
- 列表优先复用 `useServerList`，全量统计复用 `useListSummary`；维持请求序号防竞态，不按当前页计算全量统计。
- 报修保留 `requestId` 幂等、`expectedRevision` 冲突检测和 completed 终态；修改锁序、会话撤销或系统级不变量时补并发回归。

## 安全边界（优先于文档中的启动示例）

- **禁止连接本机 `127.0.0.1:3306` 的业务库 `medical_valley`，包括只读查询。** 应用已移除默认连接回退；启动应用、执行测试或 SQL 前，仍必须显式配置并核实数据源，不能将启动校验通过当成连接授权。
- 动态数据库验证使用独立临时实例/端口或隔离 schema（建议 `medical_valley_review_*`），只导入测试种子数据，用后销毁。不要读取、复制或使用 `backups/` 中的业务备份作为测试数据。
- **禁止调用真实模型 API。** 普通后端测试设置 `APP_AI_ENABLED=false`；AI 行为用本地 mock/stub 验证，不调用真实模型连通性测试端点。mock 聊天通过不代表真实 RAG 或回答质量已验收。
- 状态作业默认关闭；`APP_JOBS_ENABLED=true` 才注册定时处理，另有 `APP_JOBS_RUN_ON_STARTUP=true` 才在启动时写合同/工单状态。关闭作业或数据库测试门禁不等于禁止数据库连接，`MedicalValleyServerApplicationTests.contextLoads` 仍需隔离数据库；完整回归使用 `test` profile（拒绝真实 AI 与状态作业）。
- `sql/mysql_bootstrap.sql` 会 DROP 重建表，只用于全新临时库。执行迁移前检查目标库及脚本中的固定 `USE`；生产迁移仅准备脚本和说明，未经明确授权不执行。
- 不把密码、Token、API Key、业务备份或本地敏感配置写入日志、报告或提交。

## 按任务查阅文档

入口是 `docs/README.md`；保留详细 docs，不复制进本文件。

| 任务 | 文档 |
|---|---|
| 整体背景、后端分层 | `docs/01-project-overview.md`、`docs/02-backend-architecture.md` |
| 接口、数据结构或 SQL | `docs/03-api-reference.md`、`docs/04-database-design.md`、`medical-valley-server/sql/README.md` |
| 认证、权限、管理员 | `docs/05-security-and-permissions.md` |
| 前端路由、状态、组件 | `docs/06-frontend-architecture.md` |
| 配置、部署、迁移 | `docs/07-deployment-and-configuration.md`、`medical-valley-server/sql/README.md` |
| 评审、已修复项、已知边界 | `docs/08-known-issues.md`；不重复报告已修项，除非有新的回归证据 |
| 企业隔离、核验、审批 | `docs/11-enterprise-isolation.md`、`docs/12-enterprise-verification.md` |
| AI/RAG、SSE、限流 | `docs/10-knowledge-base.md`、`docs/13-ai-traffic-control.md`；功能规划另见 `docs/09-ai-agent-plan.md` |
| 分页、统计、列表竞态 | `docs/14-server-pagination.md` |
| 报修、幂等、乐观锁 | `docs/15-repair-workflow.md` |

## 验证与交付

- 按改动运行相关测试；纯文档修改只检查内容、路径与 diff，无需重跑全套构建。Bug 修复补能捕获问题的回归，避免只复述实现的测试。
- 前端命令在 `medical-valley-web/` 执行：`npm test`、`npm run build`（含 vue-tsc）、`npm run lint`（只读 oxlint + eslint）；需要自动修复时显式运行 `npm run lint:fix`。`npx --no-install oxlint .` / `eslint .` 仍可单独检查。
- 后端命令在 `medical-valley-server/` 执行。没有临时库时只运行无数据库单元测试，或不扫描业务组件、不装配数据源的最小配置上下文回归，如 `APP_AI_ENABLED=false ./mvnw -Dtest=AdminServiceTest test`；不要启动完整业务应用或直接无配置运行完整测试。
- 完整后端回归须先准备并核实隔离库。以下 `REVIEW_DB_*` 变量由临时库配置提供，缺失时命令拒绝执行：

```sh
DB_URL="${REVIEW_DB_URL:?请先配置已核实的隔离库 URL}" \
DB_USERNAME="${REVIEW_DB_USERNAME:?请先配置隔离库用户名}" \
DB_PASSWORD="${REVIEW_DB_PASSWORD?请先设置隔离库密码，可为空}" \
APP_AI_ENABLED=false \
APP_JOBS_ENABLED=false APP_JOBS_RUN_ON_STARTUP=false SPRING_PROFILES_ACTIVE=test \
PAGINATION_DB_TEST=true ISOLATION_DB_TEST=true REPAIR_DB_TEST=true APPLY_TASK_DB_TEST=true \
./mvnw test
```

- 不假定 Docker 可用。数据库门禁跳过的测试不算已验证；数据库版本不同于目标 MySQL 时说明验证范围。
- 评审问题给位置、根因、动态复现证据和最小修复；静态推测标注“未实测”，已知/有意保留边界不当成新增缺陷。
- 交付说明改了什么、实际验证结果与未验证范围；不把代码测试通过等同于浏览器全流程、真实模型或部署验收。
