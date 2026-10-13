# 医疗智谷产业园综合管理平台

面向医疗产业园区的企业入驻与运营服务一体化管理系统。

## 项目简介

医疗智谷产业园综合管理平台是面向园区数字化管理的应用项目，包含两个核心系统：

- **企业入驻服务平台** — 面向入驻企业，提供在线申请、进度查询、合同查看、报修服务等功能
- **园区运营管理平台** — 面向园区管理人员，提供企业、合同、场地、停车、报修、公告等综合管理能力

## 当前状态（2026-10-12）

已实现双端 AI 流式聊天、模型配置、报修草稿确认、知识文档上传与发布、检索参考资料预览、企业身份核验与审计，以及聊天限流和并发控制。真实模型联调按当前项目安排暂缓，mock 不执行真实 RAG，不能据此认定模型回答质量已达标。

2026-10-12 阶段完整后端构建与 71 项测试通过（0 失败、0 跳过，2026-10-12，独立临时库，用后已销毁）；前端 vue-tsc 构建与 oxlint/eslint 通过；限流另经 HTTP 层验证并完成单实例负载实测（非正式基准）；AI 工具异常文案统一与 `/api/health` 聚合健康检查已完善。测试使用独立临时数据库与本地模拟模型，没有调用付费模型或修改现有业务库。各阶段验证记录见 [知识库](docs/10-knowledge-base.md)、[企业隔离](docs/11-enterprise-isolation.md)、[核验审计](docs/12-enterprise-verification.md)、[聊天流量控制](docs/13-ai-traffic-control.md)。实现与测试通过不等同于正式交付验收；当前待办见 [已知问题](docs/08-known-issues.md)。

## 技术栈

### 后端

- **Java 21** + **Spring Boot 3.4.5**
- **MyBatis 3.0.4** (MyBatis Spring Boot Starter)
- **MySQL** 数据库
- **Token 会话认证**（UUID 随机 Token + 服务端会话，PBKDF2 密码加密）

### 前端

- **Vue 3.5** + **TypeScript**
- **Vue Router 5** + **Pinia 3** 状态管理
- **Element Plus 2.11** UI 组件库
- **ECharts 6** + **vue-echarts** 数据可视化
- **Vite 7** 构建工具

## 功能模块

### 企业入驻服务平台

| 模块 | 功能 |
|------|------|
| 入驻申请 | 在线提交入驻资料，查看审批状态 |
| 合同管理 | 查看与园区的合同信息 |
| 报修服务 | 提交报修请求，查看处理进度 |
| 通知公告 | 查看园区发布的各类公告 |

### 园区运营管理平台

| 模块 | 功能 |
|------|------|
| 仪表盘 | 园区运营数据总览与统计图表 |
| 企业管理 | 入驻企业管理与信息维护 |
| 场地管理 | 办公空间分配与状态管理 |
| 合同管理 | 合同签订、续签与到期预警 |
| 车位管理 | 停车位分配与车辆管理 |
| 报修管理 | 报修工单处理与进度跟踪 |
| 公告管理 | 园区通知发布与查看统计 |
| 意见反馈 | 用户意见收集与处理回复 |
| 管理员管理 | 系统用户与权限管理 |

## 项目结构

```
medical-valley/
├── medical-valley-server/     # Spring Boot 后端
│   ├── src/main/java/
│   │   └── com.medicalvalley.server/
│   │       ├── config/       # 配置类
│   │       ├── controller/    # REST 控制器
│   │       ├── service/       # 业务逻辑
│   │       ├── mapper/        # MyBatis Mapper
│   │       ├── security/      # 安全认证
│   │       └── modules/        # 数据模型
│   └── src/main/resources/
│       └── application.yml    # 应用配置
│
└── medical-valley-web/        # Vue.js 前端
    └── src/
        ├── api/              # API 请求封装
        ├── components/        # 公共组件
        ├── layouts/          # 布局组件
        ├── router/           # 路由配置
        ├── services/         # 业务服务层
        ├── stores/           # Pinia 状态管理
        ├── types/            # TypeScript 类型定义
        └── views/            # 页面组件
```

## 快速开始

### 环境要求

- JDK 21+
- Node.js 20.19+（20.x）或 22.12+
- MySQL 8.0+

### 后端启动

```bash
cd medical-valley-server

# 仅全新安装：bootstrap 会删除重建业务表，存量升级见部署文档
# 默认 127.0.0.1:3306 root，交互输入密码
./sql/init.sh
# 或用环境变量指定连接信息：
# DB_HOST=127.0.0.1 DB_PORT=3306 DB_USER=root DB_PASSWORD=123456 DB_NAME=medical_valley ./sql/init.sh

# 启动服务
./mvnw spring-boot:run
# 或
mvn spring-boot:run
```

> 手动备选：先 `CREATE DATABASE medical_valley DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;`，再执行 `mysql -u root -p medical_valley < sql/mysql_bootstrap.sql`（全部表结构与数据已合并到这一个脚本；`dict_data.sql` / `optimization_v2.sql` / `settlement_enterprise_user.sql` 已并入并删除）。有 Docker 的话也可以直接用根目录 `docker compose up -d` 起一个已初始化的 MySQL 8.0。

后端服务默认运行在 `http://localhost:8080`

### 前端启动

```bash
cd medical-valley-web

# 安装依赖
npm install

# 开发模式启动
npm run dev

# 生产构建
npm run build
```

前端服务默认运行在 `http://localhost:5173`

### 默认账号

| 系统 | 账号 | 密码 |
|------|------|------|
| 园区管理平台 | admin006 | 123456 |
| 企业入驻平台 | 注册后使用 | — |

> 种子数据内置 admin001~admin018（初始密码均 123456，数据库中已以 PBKDF2 预哈希存储，角色轮转），其中 admin006 / admin012 / admin018 为 super 角色。**首次部署后应立即修改默认密码。**

## 配置说明

### AI 知识库管理

超级管理员进入「系统管理 → 知识库管理」，上传 PDF、DOCX、Markdown 或 TXT 文件，核对解析内容后发布。支持企业可见/仅管理端范围、版本、停用、原文件下载以及聊天中的检索参考资料预览。

存量数据库先执行 `medical-valley-server/sql/migration_knowledge.sql`；全新安装已包含新表。升级后管理端旧登录会话需要重新登录。真实 RAG 需要在 AI 设置中启用对话模型及向量模型，mock 模式不执行真实检索。详细说明见 [知识库使用与验收](docs/10-knowledge-base.md)。

### 企业核验与 AI 流量控制

管理端「企业账号核验」支持核验、撤销和审计查询；super / park 可操作，property 只读。注册账号不按企业名称自动获授权；历史账号需人工核验，见 [核验管理](docs/12-enterprise-verification.md)。

聊天默认每账号 60 秒最多接受 10 次请求、同时 1 个请求，整个后端进程同时最多 8 个请求；两端共享全局并发。超限返回 HTTP 429 与 `Retry-After`，不排队。真实模型断开客户端后保留名额直到模型结束。配置与多实例限制见 [流量控制](docs/13-ai-traffic-control.md)。

存量库升级应先核对已执行迁移，再依次补齐 `migration_knowledge.sql`、`migration_settlement_ownership.sql`、`migration_enterprise_verification.sql`，完成后部署新版并让旧管理端会话重新登录。详细步骤见 [部署与配置](docs/07-deployment-and-configuration.md)；不要用新装 bootstrap 覆盖存量库。限流本身无需数据库迁移。

### 数据库配置

修改 `medical-valley-server/src/main/resources/application.yml`，或用环境变量覆盖（默认值不变，无需改文件）：

```yaml
spring:
  datasource:
    url: ${DB_URL:jdbc:mysql://127.0.0.1:3306/medical_valley?...}
    username: ${DB_USERNAME:root}
    password: ${DB_PASSWORD:123456}
```

```bash
DB_URL='jdbc:mysql://host:3306/medical_valley?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai' DB_USERNAME=app DB_PASSWORD=secret ./mvnw spring-boot:run
```

### CORS 配置

如需修改前端访问地址，修改 `application.yml` 中的 CORS 配置：

```yaml
app:
  cors:
    allowed-origins:
      - http://localhost:5173
```

## 开发说明

### 代码规范

- 后端：遵循 Spring Boot 最佳实践
- 前端：Vue 3 Composition API + TypeScript
- Git：提交前请确保代码可正常编译运行

### 权限说明

系统采用 RBAC 权限模型：

| 角色 | 说明 |
|------|------|
| super | 超级管理员，拥有所有权限 |
| park | 园区运营人员，管理企业、合同、场地等 |
| property | 物业人员，处理报修、车位等事务 |

## 许可证

本项目由Ryan Wang编写

## 联系方式

如有部署问题，邮箱ryanwg06@gmail.com

## 最新分页与统计修复（2026-10-13）

管理端 8 个业务页面与企业端 5 个记录页面改用服务端分页，统计从全量聚合获取，不再受默认前 500 条限制。企业统计复用已核验企业与本人记录隔离；详情见 [分页与统计](docs/14-server-pagination.md)。完整后端 80 项与前端 6 项回归通过，无失败或跳过；此前 71 项为历史阶段记录。真实模型 API 联调仍暂缓。
