# 07 部署与配置

## 环境要求

- JDK 21+
- Node.js `^20.19.0 || >=22.12.0`
- MySQL 8.0+

## 后端启动（medical-valley-server）

```bash
cd medical-valley-server

# 一键初始化数据库（建库 + 建表 + 种子数据 + 字典）
# 默认连接 127.0.0.1:3306、用户 root、库名 medical_valley，交互输入密码；
# 也可用环境变量非交互执行：
./sql/init.sh
# DB_HOST=127.0.0.1 DB_PORT=3306 DB_USER=root DB_PASSWORD=123456 DB_NAME=medical_valley ./sql/init.sh

# 启动服务
./mvnw spring-boot:run
```

后端默认运行在 `http://localhost:8080`，健康检查：`GET /api/health`。

> 手动备选：先建库 `CREATE DATABASE medical_valley DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;`，再执行 `mysql -u root -p medical_valley < sql/mysql_bootstrap.sql`。全部表结构、索引、字典与种子数据已合并到这一个脚本（原 `dict_data.sql` / `optimization_v2.sql` / `settlement_enterprise_user.sql` 已并入并删除）。
>
> 注意：`mysql_bootstrap.sql` 会 DROP 重建业务表，仅用于全新安装；`init.sh` 检测到目标库已有业务表时会提示确认，防止误覆盖存量数据。

### 使用 docker-compose 启动 MySQL（可选）

仓库根目录提供 `docker-compose.yml`，只含一个 MySQL 8.0 服务（首次启动自动执行 `mysql_bootstrap.sql` 完成初始化，带健康检查）：

```bash
docker compose up -d        # 启动 MySQL（root 密码默认 123456，可用 DB_PASSWORD 环境变量覆盖）
docker compose down -v      # 停止并删除数据卷（彻底重置）
```

后端与前端仍以本地方式启动（`./mvnw spring-boot:run` / `npm run dev`），默认连接参数与 compose 服务匹配。前端生产构建 `npm run build` 产出 `dist/` 静态文件，由任意静态服务器托管并将 `/api` 反向代理到后端 8080 端口。

> 如果是**已初始化的存量数据库**升级，无需重建，依次执行迁移脚本即可（新装库无需执行，`mysql_bootstrap.sql` 已包含其内容）：
>
> ```bash
> mysql -u root -p medical_valley < sql/migration_repair_enterprise_name.sql
> mysql -u root -p medical_valley < sql/migration_id_generator.sql
> mysql -u root -p medical_valley < sql/migration_session.sql
> mysql -u root -p medical_valley < sql/migration_enterprise_isolation.sql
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
    url: ${DB_URL:jdbc:mysql://127.0.0.1:3306/medical_valley?...serverTimezone=Asia/Shanghai&useSSL=false}
    username: ${DB_USERNAME:root}
    password: ${DB_PASSWORD:123456}
```

三项均支持环境变量覆盖，默认值与本地开发环境一致（向后兼容）：

| 环境变量 | 说明 | 默认值 |
|----------|------|--------|
| `DB_URL` | JDBC 连接串 | `jdbc:mysql://127.0.0.1:3306/medical_valley?...` |
| `DB_USERNAME` | 数据库用户名 | `root` |
| `DB_PASSWORD` | 数据库密码 | `123456` |

另：`sql/init.sh` 使用 `DB_HOST` / `DB_PORT` / `DB_USER` / `DB_PASSWORD` / `DB_NAME`（默认 `127.0.0.1` / `3306` / `root` / 交互输入 / `medical_valley`）。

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
