# 医疗智谷产业园综合管理平台 — 技术文档

本目录为项目的技术文档，基于对现有代码的实际分析整理而成。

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

## 当前状态（2026-10-17）

功能实现与交付验收闭环是两件事。历史记录对申请材料/办理任务迁移是否执行存在冲突，目标库实际 schema 未核实；仓库 Compose 与 CI 暂将 MySQL 9.7 LTS 作为计划验证目标，但正式部署数据库版本尚未确认，9.7 后端回归和修复后的双端业务浏览器流程仍未完成。本机安装的是 MySQL 9.6；临时数据目录可初始化，但 mysqld 启动时发生 SIGSEGV，因此本地未运行后端全量回归。2026-10-17 前端 `npm test` 77 项通过，类型检查/构建和 lint 通过；ECharts 与 zrender vendor 分块后构建不再出现 500 KB 单块警告，但这只隔离缓存，图表路由 gzip 首访总量约增加 17.4 KB。仓库 GitHub Actions 后端已配置一次性 MySQL 9.7 schema，首次运行结果尚未确认；按当前决策不再将 MySQL 8.4 作为验证目标。完整边界与证据见 [双端业务验收](16-business-acceptance.md)、[已知问题](08-known-issues.md) 和 [SQL 使用说明](../medical-valley-server/sql/README.md)。

## 历史阶段记录（2026-10-12 至 2026-10-13）

已实现双端 AI 流式聊天、模型配置、报修草稿确认、知识文档上传与发布、检索参考资料预览、企业身份核验与审计、聊天限流和并发控制，以及管理端 AI 助手预定义只读运营统计工具（真实模型工具调用质量待联调）。真实模型联调按当前项目安排暂缓，mock 不执行真实 RAG，不能据此认定模型回答质量已达标。

2026-10-12 阶段完整后端构建与 71 项测试通过（0 失败、0 跳过，2026-10-12，独立临时库 `medical_valley_isolation_test@127.0.0.1:13316`，用后已销毁）；前端 vue-tsc 构建与 oxlint/eslint 通过；限流另经 HTTP 层验证。本轮另完成注册参数校验、分页边界、核验撤销联动、改密会话管理、种子密码预哈希、AI 配置写权限、AI 后台超时告警（原硬兜底行为已于 2026-10-13 修正）与知识索引状态等修复，管理端 AI 助手只读运营统计工具底座（`ParkStatsToolsTest` 13 例 + `ContractStatsIsolationTest` 4 例，见 [AI 规划](09-ai-agent-plan.md) 步骤 3），AI 工具异常文案统一（不向模型回传内部错误细节）与 `/api/health` 聚合健康检查，并完成单实例负载实测（见 [部署与配置](07-deployment-and-configuration.md)，非正式基准）；修复明细见 [已知问题](08-known-issues.md)。测试使用独立临时数据库与本地模拟模型，没有调用付费模型或修改现有业务库。各阶段验证记录见 [知识库](10-knowledge-base.md)、[企业隔离](11-enterprise-isolation.md)、[核验审计](12-enterprise-verification.md)、[聊天流量控制](13-ai-traffic-control.md)。实现与测试通过不等同于正式交付验收；当前待办见 [已知问题](08-known-issues.md)。

2026-10-13 阶段验证：完整后端 92 项测试通过（0 失败、0 跳过，启用 `ISOLATION_DB_TEST`/`PAGINATION_DB_TEST`/`REPAIR_DB_TEST`，独立临时库 `medical_valley_isolation_test@127.0.0.1:13316`，用后已销毁）；前端 8 项 node:test 回归、类型检查、构建与 lint 通过。双端列表分页与统计修复见 [分页与统计](14-server-pagination.md)；报修提交幂等与乐观锁（`requestId`/`expectedRevision`/409）经并发集成测试与 HTTP 冒烟验证。上述 71 项记录为此前阶段结果。
