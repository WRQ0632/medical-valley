# 01 项目概述

## 项目定位

医疗智谷产业园综合管理平台是一套面向医疗产业园区的数字化管理解决方案，覆盖企业入驻全生命周期（注册 → 申请 → 审批 → 签约 → 入驻）与园区日常运营（场地、合同、停车、报修、公告、反馈）。

## 功能模块

### 企业入驻服务平台（企业端）

| 模块 | 功能 |
|------|------|
| 注册登录 | 企业用户自助注册（注册即登录）、登录、登出、企业资料维护、修改密码 |
| 工作台 | 持续办理任务、申请状态统计、公告浏览与快捷入口 |
| 入驻申请 | 保存申请草稿和材料、确认后提交、查看本企业申请记录与审批状态 |
| 我的合同 | 查看本企业与园区签订的合同 |
| 报修服务 | 提交报修请求（水/电空调/消防/门禁/其他）、查看处理进度 |
| 意见反馈 | 提交意见与建议，查看园区处理状态 |
| 通知公告 | 浏览园区已发布的公告 |
| AI 助手 | 流式问答、公开知识检索、本人业务查询、申请与报修草稿确认（真实模型联调暂缓） |

### 园区运营管理平台（管理端）

| 模块 | 功能 | 可见角色 |
|------|------|----------|
| 仪表盘 | 运营指标总览（企业数、场地/车位使用率、待办事项）与统计图表 | super / park / property |
| 企业管理 | 入驻企业增删改查、行业/规模分布统计 | super / park |
| 场地管理 | 办公空间按楼栋/楼层可视化管理、企业分配 | super / park |
| 入驻申请 | 看板式审批（待审核/审核中/已通过/已拒绝） | super / park |
| 合同管理 | 合同签订、续签、到期预警、金额统计 | super / park |
| 车位管理 | 停车位按区域网格展示、分配与车辆登记 | super / park / property |
| 报修管理 | 工单处理、派单、进度跟踪、类型与时效统计 | super / park / property |
| 公告通知 | 公告发布、编辑、删除、按时间范围筛选 | super / park / property |
| 建议与意见 | 用户反馈处理与回复、处理时长统计 | super / park / property |
| 管理员管理 | 系统用户与角色管理 | super |
| 企业账号核验 | 人工核验、撤销、审计查询 | super / park 可操作，property 只读 |
| AI 设置与知识库 | 模型配置、文档上传与发布、索引状态 | super |
| AI 助手 | 流式问答、知识参考资料预览、限流与并发控制 | super / park / property |

## 技术栈

### 后端（medical-valley-server）

- Java 21 + Spring Boot 3.4.5（`spring-boot-starter-web` / `aop` / `validation`）
- MyBatis Spring Boot Starter 3.0.4（纯注解 SQL，无 XML Mapper）
- MySQL 9.7 LTS（Compose / CI 计划验证目标，尚未完成回归；部署目标待确认，`mysql-connector-j`）
- spring-boot-devtools（runtime / optional，开发期热重载）
- 认证：UUID 随机 Token + MySQL 持久化会话（`mv_session` 表，**未使用 JWT**，详见 [05-安全与权限](./05-security-and-permissions.md)）
- 密码加密：PBKDF2WithHmacSHA256

### 前端（medical-valley-web）

- Vue 3.5 + TypeScript 5.9（Composition API）
- Vue Router 5 + Pinia 3
- Element Plus 2.11 + @element-plus/icons-vue
- ECharts 6 + vue-echarts（按需注册）
- Vite 7 构建；ESLint + oxlint + Prettier
- HTTP 请求：原生 `fetch` 封装（**未使用 axios**）

## 整体架构

```
┌────────────────────────┐        HTTP/JSON         ┌────────────────────────┐
│  medical-valley-web    │  ──────────────────────► │  medical-valley-server │
│  Vue 3 + Element Plus  │   Authorization: Bearer  │  Spring Boot (8080)    │
│  ├─ /settlement 企业端 │                          │  Controller            │
│  └─ /park       管理端 │                          │    ↓                   │
└────────────────────────┘                          │  Service (@Transactional)
                                                    │    ↓                   │
                                                    │  ParkQueryMapper(注解SQL)│
                                                    └──────────┬─────────────┘
                                                               ▼
                                                    ┌────────────────────────┐
                                                    │  MySQL medical_valley  │
                                                    │  mv_* 前缀共 24 张表    │
                                                    └────────────────────────┘
```

- 前后端分离，前端通过 `VITE_API_BASE_URL` 直连后端（默认 `http://localhost:8080`），跨域由后端 CORS 配置放行。
- 两套前端系统使用完全隔离的 Token（`park-token` / `settlement-token`），互不影响。
- 后端分层：Controller → Service → 业务与 AI 专用 Mapper，接口 DTO 主要使用 Java `record`。
