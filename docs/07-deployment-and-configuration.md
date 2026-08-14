# 07 部署与配置

## 环境要求

- JDK 21+
- Node.js `^20.19.0 || >=22.12.0`
- MySQL 8.0+

## 后端启动（medical-valley-server）

```bash
cd medical-valley-server

# 初始化数据库（建库建表 + 种子数据）
mysql -u root -p < sql/mysql_bootstrap.sql
mysql -u root -p medical_valley < sql/dict_data.sql
mysql -u root -p medical_valley < sql/optimization_v2.sql
mysql -u root -p medical_valley < sql/settlement_enterprise_user.sql

# 启动服务
./mvnw spring-boot:run
```

后端默认运行在 `http://localhost:8080`，健康检查：`GET /api/health`。

> 如果是**已初始化的存量数据库**升级，无需重建，依次执行三个迁移脚本即可（新装库无需执行，`mysql_bootstrap.sql` 已包含其内容）：
>
> ```bash
> mysql -u root -p medical_valley < sql/migration_repair_enterprise_name.sql
> mysql -u root -p medical_valley < sql/migration_id_generator.sql
> mysql -u root -p medical_valley < sql/migration_session.sql
> ```

## 前端启动（medical-valley-web）

```bash
cd medical-valley-web
npm install
npm run dev      # 开发模式，默认 http://localhost:5173
npm run build    # 生产构建（先 vue-tsc 类型检查）
npm run lint     # oxlint + eslint
```

## 配置项

### 数据库（`medical-valley-server/src/main/resources/application.yml`）

```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/medical_valley?...serverTimezone=Asia/Shanghai&useSSL=false
    username: root
    password: 123456
```

`url` 可通过环境变量 `DB_URL` 覆盖。

### CORS（`application.yml`）

```yaml
app:
  cors:
    allowed-origins:
      - http://localhost:5173
      - http://127.0.0.1:5173
```

前端地址变更时需同步修改此处（支持 `allowed-origin-patterns` 模式匹配）。

### 定时任务（`application.yml`）

```yaml
app:
  jobs:
    contract-expiring-days: 30   # 合同到期日前多少天内标记为 expiring
    repair-timeout-hours: 48     # 工单提交超过多少小时未完成标记为 timeout
```

由 `AppJobsProperties`（`app.jobs` 前缀）绑定，供 `job/StatusScheduler` 使用：合同流转每天 01:17 执行，工单超时流转每小时第 23 分钟执行，应用启动后立即执行一遍收敛存量数据。

### 后端地址（前端 `medical-valley-web/.env`）

```bash
VITE_API_BASE_URL=http://localhost:8080
```

参考 `.env.example`。前端未配置 Vite 代理，浏览器直接跨域请求后端。

## 默认账号

| 系统 | 账号 | 密码 |
|------|------|------|
| 园区管理平台 | `admin006` | `123456`（首次登录后自动升级为 PBKDF2 哈希存储） |
| 企业入驻平台 | 自行注册 | 注册即自动登录 |

> 种子数据内置 `admin001`~`admin018`（密码均 `123456`，姓名/部门/角色按序号轮转生成，部分为 disabled），其中 `admin006` / `admin012` / `admin018` 为 super 角色。

## 会话说明

- Token 存于 MySQL `mv_session` 表，TTL 8 小时，过期会话在读写时顺带清理；**后端重启后登录态不失效**。
- 前端 Token 存于 localStorage，管理端 `park-token`、企业端 `settlement-token`，相互隔离。
