# 医疗智谷产业园综合管理平台

面向医疗产业园区的企业入驻与运营服务一体化管理系统。

## 项目简介

医疗智谷产业园综合管理平台是面向园区数字化管理的应用项目，包含两个核心系统：

- **企业入驻服务平台** — 面向入驻企业，提供在线申请、进度查询、合同查看、报修服务等功能
- **园区运营管理平台** — 面向园区管理人员，提供企业、合同、场地、停车、报修、公告等综合管理能力

## 当前状态（2026-10-23）

[PR #6](https://github.com/WRQ0632/medical-valley/pull/6)已按用户明确授权合并main，合并提交`e179dad51085d001c40a1cc247f1de8b4a4fd4f9`；该提交的[真实push CI](https://github.com/WRQ0632/medical-valley/actions/runs/39773948360)前后端两项均Success，后端使用隔离MySQL9.7并包含备份恢复及恢复后HTTP验收。合并后检查新提交的两项push任务，不沿用PR的四项检查。

此前PR #2的报修轨迹/真实时效随PR #1进入main，PR #3修复统计参数绑定并同步注释文档，PR #4补齐助手报修时效输出；PR #5加入事务外认证计算准入及报修超时扫描锁序修复。范围与证据见[报修流程](docs/15-repair-workflow.md)、[安全说明](docs/05-security-and-permissions.md)及[PR #5交付记录](docs/reviews/20261021-p0-baseline/06-pr-ci.md)。各阶段测试数字和制品只绑定各自提交，不重标为最新main的实测数量。

认证失败窗口及新密码统一策略已随PR #6进入main；本地main已确认无独有提交并安全快进到上述e179dad，从该提交建立`codex/post-pr6-local-development`；六份整理文档已提交971d4d0并保留在当前开发分支。须改密生命周期与管理端自助改密已提交，并创建指向main的[PR #7](https://github.com/WRQ0632/medical-valley/pull/7)；本PR暂不合并。可信代理、须改密目标落地、旧输入上限、完整覆盖率与部署/真实模型验收仍有独立边界，见[剩余缺口](docs/30-post-merge-development.md)。尚未部署或执行实际迁移；[目标环境表](docs/28-target-environment-checklist.md)仍待核实，不放行发布。业务库、业务备份和真实模型API继续禁止访问。

开发入口：[后端](medical-valley-server/README.md)、[前端](medical-valley-web/README.md)、[文档索引](docs/README.md)。源码注释解释权限、事务和异步状态约束；当前状态以入口说明为准，带日期的验收文档保留当时范围，不将旧结果沿用到新提交。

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
| 入驻申请 | 保存申请草稿和材料，确认后提交并查看审批状态 |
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
- 本机 MySQL，或 Docker Compose（可选，用于启动隔离的本地开发数据库）
- MySQL 9.7 LTS（CI实际9.7.2隔离回归通过；部署目标待确认）

### 启动本地开发数据库

已有本机 MySQL 时无需 Docker。IDEA 选择 `dev` 有效配置文件，可从 `medical-valley-server/config/application.local.yml` 读取本地数据源；该文件由开发者自行配置，已被 Git 忽略且不随 JAR 打包。支持从项目根目录或后端目录启动，环境变量仍可覆盖文件中的 `DB_*` 占位符。当前工作区的 agent 仍禁止连接本机业务库；此限制不因恢复本地配置而取消。

下面的 Compose 方式仅供需要独立开发库时选择：

在项目根目录复制本地配置模板，然后编辑 `.env`，填入你自己的本地密码。`.env` 已加入 Git 忽略规则：

```bash
if [ ! -f .env ]; then cp .env.example .env; fi
```

设置好 `.env` 后再启动数据库：

```bash
docker compose up -d mysql
```

Compose 只在 `127.0.0.1:13397` 提供 MySQL，初始化独立的 `medical_valley_dev` schema，并使用独立数据卷。它不会占用常见的本机 MySQL `3306` 端口，也不会连接 `medical_valley`。首次启动时 bootstrap 会在空数据卷中建表并写入种子数据。

### 启动后端

在项目根目录打开的终端运行。若使用新终端，先从项目根目录加载 `.env`：

```bash
set -a
source .env
set +a

cd medical-valley-server
DB_URL="jdbc:mysql://127.0.0.1:13397/medical_valley_dev?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true" \
DB_USERNAME=root DB_PASSWORD="${MEDICAL_VALLEY_DEV_DB_PASSWORD:?请先配置本地数据库密码}" \
SPRING_PROFILES_ACTIVE=dev APP_AI_ENABLED=false APP_JOBS_ENABLED=false APP_JOBS_RUN_ON_STARTUP=false ./mvnw spring-boot:run
```

服务默认运行在 `http://localhost:8080`。数据库 URL、用户名与密码必须显式配置；缺少配置会在创建连接池前拒绝启动。AI、定时状态作业和启动状态收敛默认关闭，环境差异与启用方式见 [部署与配置](docs/07-deployment-and-configuration.md#环境配置与开关)。

停止数据库但保留本地开发数据：

```bash
docker compose down
```

彻底重置本地开发数据库（会删除该 Compose 专用数据卷中的全部数据）：

```bash
docker compose down -v
```

该 Compose 配置只供本地开发，不用于部署或数据库回归；CI已通过MySQL 9.7.2隔离回归；该结果不代替本机Compose验收，部署数据库版本尚未确认。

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

存量数据库先核对目标 schema，仅在缺少知识库表时执行 `medical-valley-server/sql/migration_knowledge.sql`；全新安装已包含新表。升级后管理端旧登录会话需要重新登录。真实 RAG 需要在 AI 设置中启用对话模型及向量模型，mock 模式不执行真实检索。详细说明见 [知识库使用与验收](docs/10-knowledge-base.md) 与 [SQL 迁移清单](medical-valley-server/sql/README.md)。

### 企业核验与 AI 流量控制

管理端「企业账号核验」支持核验、撤销和审计查询；super / park 可操作，property 只读。注册账号不按企业名称自动获授权；历史账号需人工核验，见 [核验管理](docs/12-enterprise-verification.md)。

聊天默认每账号 60 秒最多接受 10 次请求、同时 1 个请求，整个后端进程同时最多 8 个请求；两端共享全局并发。超限返回 HTTP 429 与 `Retry-After`，不排队。真实模型断开客户端后保留名额直到模型结束。配置与多实例限制见 [流量控制](docs/13-ai-traffic-control.md)。

存量库升级前，先在明确的目标 schema 上只读核对已有结构与迁移依赖；仓库没有自动维护的迁移版本表，不能从脚本清单推断目标库状态。确认备份可恢复后，只补执行缺项，再部署匹配版本。详见 [SQL 迁移清单](medical-valley-server/sql/README.md) 与 [部署与配置](docs/07-deployment-and-configuration.md)；不要用新装 bootstrap 覆盖存量库。限流本身无需数据库迁移。

### 数据库配置

共享配置不再提供默认数据库地址、账号或密码。运行前从本地安全配置读取并核实目标，再通过环境变量、等价的 `spring.datasource.*` 属性或 `dev` 导入的外置本地文件提供。URL 和用户名不能为空；密码须提供，隔离临时库可使用显式空密码。校验发生在连接池和业务单例创建前，错误消息不回显配置值。

```yaml
spring:
  datasource:
    url: ${DB_URL:}
    username: ${DB_USERNAME:}
    password: ${DB_PASSWORD}
```

```bash
# 已核实的隔离目标；不要在命令中硬编码凭据。
DB_URL="jdbc:mysql://${TARGET_DB_HOST:?请配置目标主机}:${TARGET_DB_PORT:?请配置目标端口}/medical_valley_dev?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai" \
DB_USERNAME="${TARGET_DB_USER:?请配置目标用户名}" DB_PASSWORD="${TARGET_DB_PASSWORD?请配置目标密码，可为空}" \
SPRING_PROFILES_ACTIVE=dev APP_AI_ENABLED=false APP_JOBS_ENABLED=false APP_JOBS_RUN_ON_STARTUP=false ./mvnw spring-boot:run
```

本工作区仍禁止连接 `127.0.0.1:3306/medical_valley`。显式配置检查不校验目标库迁移状态，也不代表获准连接任意数据库。完整数据库回归使用 `test` 配置与已核实隔离库；真实 AI 联调需另行安排。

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

## 分页与统计修复阶段记录（2026-10-13）

管理端 8 个业务页面与企业端 5 个记录页面改用服务端分页，统计从全量聚合获取，不再受默认前 500 条限制。该阶段的实现与验证记录见 [分页与统计](docs/14-server-pagination.md)；这些历史结果不替代当前目标环境验收。真实模型 API 联调仍暂缓，当前收尾状态见上文与 [双端业务验收](docs/16-business-acceptance.md)。

### PR #6 合并进度（2026-10-22）

认证失败窗口及15～128个code point新密码策略已随[PR #6](https://github.com/WRQ0632/medical-valley/pull/6)合并，保留旧密码登录和原并发/会话语义。PR最终head与合并后新main的证据分开记录，见[交付记录](docs/reviews/20261021-p0-baseline/09-auth-window-password-pr-ci.md)。未部署，真实代理及须改密等边界见[本地验收](docs/reviews/20261021-p0-baseline/08-auth-window-password-validation.md)。

本地开发进展（2026-10-23）：双域须改密生命周期与管理端自助改密已提交推送，见[PR #7](https://github.com/WRQ0632/medical-valley/pull/7)及[CI交付记录](docs/reviews/20261021-p0-baseline/12-password-lifecycle-pr-ci.md)；不合并、不部署。存量库需先核对新增迁移，未操作业务库；详情与本机验证范围见[验收记录](docs/reviews/20261021-p0-baseline/11-password-lifecycle-validation.md)。
