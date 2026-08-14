# 医疗智谷产业园综合管理平台

面向医疗产业园区的企业入驻与运营服务一体化管理系统。

## 项目简介

医疗智谷产业园综合管理平台是一套完整的园区数字化管理解决方案，包含两个核心系统：

- **企业入驻服务平台** — 面向入驻企业，提供在线申请、进度查询、合同查看、报修服务等功能
- **园区运营管理平台** — 面向园区管理人员，提供企业、合同、场地、停车、报修、公告等综合管理能力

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
- Node.js 18+
- MySQL 8.0+

### 后端启动

```bash
cd medical-valley-server

# 一键初始化数据库（建库 + 建表 + 种子数据 + 字典，默认 127.0.0.1:3306 root，交互输入密码）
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

> 种子数据内置 admin001~admin018（密码均 123456，角色轮转），其中 admin006 / admin012 / admin018 为 super 角色。

## 配置说明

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
DB_URL=jdbc:mysql://host:3306/medical_valley?... DB_USERNAME=app DB_PASSWORD=secret ./mvnw spring-boot:run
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
