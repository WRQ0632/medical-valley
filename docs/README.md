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
| [09-AI Agent 功能规划](./09-ai-agent-plan.md) | AI Agent 功能讨论稿：技术方案、功能清单、实施节奏、商业结论（未实现） |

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
