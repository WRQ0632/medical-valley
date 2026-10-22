# 医疗智谷产业园综合管理平台 — 技术文档

本目录为项目的技术文档，基于对现有代码的实际分析整理而成。

阅读顺序：当前状态见本页与[根README](../README.md)，实现契约见01～15，带日期的验收/候选/审批文档保留历史证据；具体开发入口见[后端README](../medical-valley-server/README.md)和[前端README](../medical-valley-web/README.md)。文档描述与代码不符时先核实，不从脚本存在、CI成功或合并状态推导目标部署已完成。

## 文档索引

| 文档 | 内容 |
|------|------|
| [01-项目概述](./01-project-overview.md) | 项目定位、功能模块、技术栈、整体架构 |
| [02-后端架构](./02-backend-architecture.md) | Spring Boot 后端的包结构、依赖、配置、分层设计、业务流程 |
| [03-API接口文档](./03-api-reference.md) | 全部 REST 接口清单（公共 / 园区管理端 / 企业入驻端） |
| [04-数据库设计](./04-database-design.md) | 数据表结构、字段说明、表关系、字典定义、种子数据 |
| [05-安全与权限](./05-security-and-permissions.md) | Token 会话认证、PBKDF2 密码加密、RBAC 角色权限模型 |
| [06-前端架构](./06-frontend-architecture.md) | Vue 3 前端的路由、布局、状态管理、API 封装、权限控制、图表 |
| [07-部署与配置](./07-deployment-and-configuration.md) | 环境要求、启动步骤、配置项说明 |
| [08-已知问题与遗留代码](./08-known-issues.md) | 代码中现存的不一致、遗留模块与待改进点 |
| [09-AI Agent 功能规划](./09-ai-agent-plan.md) | AI Agent 功能讨论稿：技术方案、功能清单、实施节奏、实施状态与后续规划（部分已实现，真实模型联调暂缓） |
| [10-知识库使用与验收](./10-knowledge-base.md) | 文档上传、发布、权限、RAG 引用、数据库迁移与交付边界 |
| [11-企业身份与数据隔离](./11-enterprise-isolation.md) | 企业归属核验、记录提交者隔离、历史数据升级与回归测试 |
| [12-企业账号核验管理](./12-enterprise-verification.md) | 后台授权、撤销、申请审批统一核验、审计与升级 |
| [13-AI 聊天流量控制](./13-ai-traffic-control.md) | 滑动窗口限流、账号与全局并发、配置和验收边界 |
| [14-服务端分页与统计](./14-server-pagination.md) | 双端列表分页、全量统计、竞态与超过 500 条数据验收 |
| [15-报修工作流](./15-repair-workflow.md) | 报修提交幂等（requestId 凭证）、工单乐观锁与终态、迁移与验证 |
| [16-双端业务验收](./16-business-acceptance.md) | 2026-10-14 代表性业务验收及 2026-10-15 收尾复核、未完成项 |
| [17-界面文案约定](./17-interface-copy.md) | 双端菜单、操作、字段与技术说明；旧字典显示兼容及帮助页边界 |
| [18-弹窗样式约定](./18-dialog-theme.md) | 双端弹窗清单、共享样式、文件控件与主题/滚动规则 |
| [19-完整布局与 mock 交互验收](./19-ui-acceptance.md) | 隔离页面验收入口、代表性布局/交互证据、修复与验证边界 |
| [20-交付前累计改动与迁移复核](./20-release-review.md) | 审查范围、可复现问题与修复、旧表升级/重放、回归与边界 |
| [21-发布回滚与备份恢复](./21-release-and-rollback.md) | 发布前置条件、24表恢复演练、会话与数据回退、CI门禁与边界 |
| [22-候选版本与真实CI](./22-candidate-ci.md) | 候选分支/提交、构建摘要、真实Actions结果与边界 |
| [23-草稿PR完整审查与恢复HTTP](./23-draft-pr-review.md) | 完整差异范围、两项复现修复、CI恢复后HTTP与边界 |
| [24-定向浏览器复验与合并结论](./24-merge-readiness.md) | 两项修复的8场景mock浏览器证据、工具回归、合并与发布边界 |
| [25-PR复审与候选交付物](./25-candidate-delivery.md) | 风险复核、交付检查修复、实际JAR/静态归档及SHA契约 |
| [26-全新上下文独立PR复核](./26-independent-pr-review.md) | 权限/归属/并发/迁移复核、源码身份修复及最终合并结论 |
| [27-最终合并审批单](./27-merge-approval.md) | 固定8e10f6a、四项检查、审查边界及待人工决定事项 |
| [28-目标环境静态核对表](./28-target-environment-checklist.md) | 配置、迁移、备份回滚与发布前置的待确认记录 |
| [29-报修开发PR与CI](./29-repair-pr-ci.md) | PR #2、源码身份、真实Actions与合并边界 |
| [30-合并后本地开发](./30-post-merge-development.md) | main同步、开发分支、剩余功能缺口与建议顺序 |

## 系统组成

```
medical-valley/
├── medical-valley-server/   # Spring Boot 后端（Java 21）
│   ├── src/main/java/com/medicalvalley/server/
│   ├── src/main/resources/application.yml
│   └── sql/                 # 数据库脚本
├── medical-valley-web/      # Vue 3 前端（TypeScript）
│   └── src/
└── docs/                    # 本文档目录
```

平台包含两套业务系统：

- **企业入驻服务平台**（`/settlement/**`）：面向入驻企业，提供注册登录、入驻申请、合同查看、报修提交、公告浏览。
- **园区运营管理平台**（`/park/**`）：面向园区管理与物业人员，提供仪表盘、企业、场地、合同、车位、报修、公告、反馈、管理员等综合管理。

## 当前状态（2026-10-22）

[PR #6](https://github.com/WRQ0632/medical-valley/pull/6)已合并main `e179dad51085d001c40a1cc247f1de8b4a4fd4f9`；[合并后真实push CI](https://github.com/WRQ0632/medical-valley/actions/runs/39773948360)前后端两项均Success，包含隔离MySQL9.7与恢复后HTTP验收。此前PR #3/#4/#5均已合并；PR #2随PR #1进入main，不再把这些已完成变更列为待办。各提交与CI证据分开记录，见[PR #6记录](reviews/20261021-p0-baseline/09-auth-window-password-pr-ci.md)。

本地main已确认无独有提交并同步e179dad，新开发分支为`codex/post-pr6-local-development`，六份整理文档已单独提交971d4d0，未删除旧分支。[剩余缺口](30-post-merge-development.md)保留须改密、可信代理、旧输入上限、离线AI评审与隔离部署演练等边界。[目标环境表](28-target-environment-checklist.md)尚未通过，不放行部署；未连接业务库、读取业务备份或调用真实模型。

### 既有验收历史（保留原数字与范围）

全新上下文审查agent已独立核对累计411文件差异与高风险路径，发现交付冻结遗漏未跟踪源码的P2；已修复并通过41项工具回归，见[独立复核与最新结论](26-independent-pr-review.md)。历史固定候选839de80与新修复提交分别记录，不混用CI或归档身份。

独立MySQL9.6.0上已完成代表性双端浏览器业务与材料/草稿验收，本轮又通过合成旧表升级与重放83项断言；迁移后的schema完整后端232项、前端99项、构建与lint通过。累计改动复核及修复见[交付前收口](20-release-review.md)，具体证据见[业务验收](16-business-acceptance.md)。另已补齐两个独立9.6实例的24表备份恢复81项和恢复后API27项、工具16项；[发布回滚清单](21-release-and-rollback.md)及CI防跳过门禁已准备。后续候选已推送独立分支，真实Actions在MySQL9.7.2通过后端232项、前端99项、工具20项与备份恢复81项，见[候选与CI记录](22-candidate-ci.md)。

草稿PR完整审查复现并修复两项前端异步/会话问题，前端105项与工具28项通过，CI已补恢复HTTP32项，见[审查记录](23-draft-pr-review.md)。随后两项修复的8场景定向mock浏览器复验通过，前端112项通过，见[合并结论](24-merge-readiness.md)。正式部署版本、业务库实际迁移状态和真实模型质量仍未知或未验收；MySQL9.7.2/Actions隔离回归已通过，目标环境浏览器链路仍待核实。早期本机临时MySQL初始化/启动崩溃是历史阶段证据，不再代表当前隔离9.6回归状态。未读取业务库或备份。迁移只在自造样本库执行；详细依赖见[SQL说明](../medical-valley-server/sql/README.md)。

## 历史阶段记录（2026-10-12 至 2026-10-13）

已实现双端 AI 流式聊天、模型配置、报修草稿确认、知识文档上传与发布、检索参考资料预览、企业身份核验与审计、聊天限流和并发控制，以及管理端 AI 助手预定义只读运营统计工具（真实模型工具调用质量待联调）。真实模型联调按当前项目安排暂缓，mock 不执行真实 RAG，不能据此认定模型回答质量已达标。

2026-10-12 阶段完整后端构建与 71 项测试通过（0 失败、0 跳过，2026-10-12，独立临时库 `medical_valley_isolation_test@127.0.0.1:13316`，用后已销毁）；前端 vue-tsc 构建与 oxlint/eslint 通过；限流另经 HTTP 层验证。本轮另完成注册参数校验、分页边界、核验撤销联动、改密会话管理、种子密码预哈希、AI 配置写权限、AI 后台超时告警（原硬兜底行为已于 2026-10-13 修正）与知识索引状态等修复，管理端 AI 助手只读运营统计工具底座（`ParkStatsToolsTest` 13 例 + `ContractStatsIsolationTest` 4 例，见 [AI 规划](09-ai-agent-plan.md) 步骤 3），AI 工具异常文案统一（不向模型回传内部错误细节）与 `/api/health` 聚合健康检查，并完成单实例负载实测（见 [部署与配置](07-deployment-and-configuration.md)，非正式基准）；修复明细见 [已知问题](08-known-issues.md)。测试使用独立临时数据库与本地模拟模型，没有调用付费模型或修改现有业务库。各阶段验证记录见 [知识库](10-knowledge-base.md)、[企业隔离](11-enterprise-isolation.md)、[核验审计](12-enterprise-verification.md)、[聊天流量控制](13-ai-traffic-control.md)。实现与测试通过不等同于正式交付验收；当前待办见 [已知问题](08-known-issues.md)。

2026-10-13 阶段验证：完整后端 92 项测试通过（0 失败、0 跳过，启用 `ISOLATION_DB_TEST`/`PAGINATION_DB_TEST`/`REPAIR_DB_TEST`，独立临时库 `medical_valley_isolation_test@127.0.0.1:13316`，用后已销毁）；前端 8 项 node:test 回归、类型检查、构建与 lint 通过。双端列表分页与统计修复见 [分页与统计](14-server-pagination.md)；报修提交幂等与乐观锁（`requestId`/`expectedRevision`/409）经并发集成测试与 HTTP 冒烟验证。上述 71 项记录为此前阶段结果。

开发分支安全增量（2026-10-22）：[已批准的认证窗口/密码方案](reviews/20261021-p0-baseline/07-auth-window-password-proposal.md)、[实现验收与未覆盖范围](reviews/20261021-p0-baseline/08-auth-window-password-validation.md)。已随PR #6合并main；PR与合并后CI身份分开，见[09交付记录](reviews/20261021-p0-baseline/09-auth-window-password-pr-ci.md)，不部署。

本地开发新增须改密生命周期与管理端自助改密，已提交推送并创建PR #7，不合并、不部署，迁移与验证范围见[本地验收](reviews/20261021-p0-baseline/11-password-lifecycle-validation.md)。

须改密PR #7的功能提交、首轮恢复HTTP夹具修复及最终head真实CI身份见[12交付记录](reviews/20261021-p0-baseline/12-password-lifecycle-pr-ci.md)。
