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

后端与前端仍以本地方式启动（`./mvnw spring-boot:run` / `npm run dev`），默认连接参数与 compose 服务匹配。前端生产构建 `npm run build` 产出 `dist/` 静态文件，由静态服务器托管。若将 `/api` 反向代理到后端，需要在构建时设置 `VITE_API_BASE_URL` 为对应站点根地址（代码自行追加 `/api` 路径），并为 SSE 关闭代理缓冲、配置足够的读取超时。默认构建仍直连 localhost:8080，部署时需替换。

### 存量数据库升级

先备份目标数据库并核对已有字段、表与历史迁移。很早版本可能缺少 `migration_repair_enterprise_name.sql`、`migration_id_generator.sql`、`migration_session.sql`、`migration_enterprise_isolation.sql` 或 `migration_ai.sql`，按实际缺项补齐；旧脚本可能包含固定库名或企业名回填逻辑，执行前检查脚本目标，不能将历史名称匹配当作身份验证。

已完成早期迁移的存量库，本轮依次执行以下脚本（命令在后端目录执行，示例库名须换成实际目标库）：

```bash
mysql -u root -p medical_valley < sql/migration_knowledge.sql
mysql -u root -p medical_valley < sql/migration_settlement_ownership.sql
mysql -u root -p medical_valley < sql/migration_enterprise_verification.sql
```

三个新增脚本可重复执行，不删除业务数据；历史账号默认未核验，历史提交者不自动回填。迁移后部署新版前后端，旧管理端会话重新登录，再通过企业账号核验页依据实际材料恢复授权。完整字段说明见 [数据库设计](04-database-design.md)。新装 bootstrap 包含当前结构，共 18 张表；不要对存量库执行 bootstrap。聊天限流无需迁移。

## 前端启动（medical-valley-web）

```bash
cd medical-valley-web
npm install
npm run dev      # 开发模式，默认 http://localhost:5173
npm run build    # 生产构建（先 vue-tsc 类型检查）
npm run lint     # oxlint + eslint，包含 --fix，会修改代码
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

## AI 配置与部署边界

模型在 super 的「AI 设置」页面维护；默认 `app.ai.enabled=true`、`app.ai.mock=false`。未配置启用模型时聊天返回错误提示。当前项目安排暂缓真实模型联调；开发时可设置 `APP_AI_MOCK=true` 演示 SSE 和报修确认，不代表真实 RAG 已验收。连通性测试会发模型请求，应由有调用额度的部署环境执行。

```yaml
app:
  ai:
    enabled: true
    mock: false
    store-file: data/ai-embedding-store.ser
    emitter-timeout-ms: 300000
    hard-request-timeout-ms: 900000
    traffic:
      requests-per-window: 10
      window-seconds: 60
      per-account-concurrency: 1
      global-concurrency: 8
      max-tracked-accounts: 10000
```

`emitter-timeout-ms` 与 `hard-request-timeout-ms` 的默认值来自配置类，其余上述默认值也已写入主配置。`hard-request-timeout-ms` 保留原名称，现为后台工作告警阈值：工作未结束时到期记录告警并关闭连接，保留名额到实际工作结束；正常结束取消定时任务。语义与区别详见 [流量控制](13-ai-traffic-control.md)。准入策略为进程内存储，重启重置、多实例分别计数；共享数据库会话不等于共享 AI 限流。需要多副本时应先补共享准入与索引协调，见 [流量控制](13-ai-traffic-control.md)。

文档原件与片段存于数据库，需纳入数据库备份；向量序列化文件是可重建缓存，所在目录需可写。PDF/DOCX/MD/TXT 单文件上限 5 MiB，请求上限 6 MB，不支持 OCR。知识发布与模型变更触发后台全量重建；状态与权限见 [知识库](10-knowledge-base.md)。

## 数据备份与恢复

演练结论（2026-10-12 验证）：`mysqldump` 默认输出 `@@GLOBAL.GTID_PURGED`，恢复到新实例或异机时会报 ERROR 3546 失败，备份命令必须加 `--set-gtid-purged=OFF`。

备份命令（已验证）：

```bash
mysqldump -h<host> -uroot -p --single-transaction --routines --triggers --set-gtid-purged=OFF --default-character-set=utf8mb4 medical_valley > backup.sql
```

恢复步骤：

1. 重建空库（或换一个新库名）：`DROP DATABASE medical_valley; CREATE DATABASE medical_valley DEFAULT CHARACTER SET utf8mb4 DEFAULT COLLATE utf8mb4_unicode_ci;`
2. 导入：`mysql --default-character-set=utf8mb4 medical_valley < backup.sql`
3. 校验表数量（18 张）与关键表行数。

演练记录：2026-10-12 在独立临时实例（127.0.0.1:13316）完成 删库→恢复→校验，18 张表、抽查行数（`mv_enterprise` + `mv_repair_order` + `mv_admin_user` 共 178 行）恢复前后一致。

注意：向量缓存文件 `data/ai-embedding-store.ser` 不在数据库备份内，属可重建缓存，无需随库备份。正式环境的备份恢复仍应在目标环境复核。

## 单实例运行边界（实测）

2026-10-12 在本机 macOS 单机实测（临时 MySQL 9.6 @13316 + mock 模式后端；以下为单机参考数据，非正式性能基准）：

- **每账号窗口限流**：同一账号 12 连发聊天请求，前 10 个 200 接受、第 11/12 个 429 + `Retry-After`，与设计值（10 次/60 秒）一致；窗口到期后恢复。
- **全局并发**：12 个不同账号同时发起，恰好 8 个 200、4 个 429，与设计值（`global-concurrency=8`）一致。
- **列表性能**：向工单表注入 3 万行后，`GET /api/repairs` 第 1 页（500 条）16~47ms、深页（第 40 页）约 18ms、带状态筛选约 11ms；20 并发打列表 p95≈43ms、最大 46ms。
- **断开回收**：mock 逐字流式在客户端断开（curl 中止）后秒内释放账号并发名额。

结论：列表与会话在数万行规模下单机毫秒级；聊天吞吐受 `global-concurrency=8` 限制属有意保护，瓶颈首先出现在 AI 聊天并发而非业务接口。真实模型延迟未测，mock 不代表真实延迟。

### 健康检查

`GET /api/health`（无需认证）返回聚合状态：`status`（up/degraded）、`db`（up/down，`SELECT 1` 探测）、`ai`（enabled/mock/disabled）、`knowledgeIndex`（state/message）。任何组件异常整体降级为 `degraded` 而非 500，不泄露敏感信息。

## 验证命令

无需数据库的 AI 准入测试，可在仓库根目录运行：

```bash
./medical-valley-server/mvnw -f medical-valley-server/pom.xml -Dtest='AiAdmissionLimiterTest,AiChatAdmissionTest' test
```

完整 `test` / `package` 包含数据库集成测试，应先配置独立测试库，通过 `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` 指向独立库，并检查测试类的数据写入范围，禁止对现有业务库直接运行。企业隔离与核验集成测试需要 `ISOLATION_DB_TEST=true` 才启用，否则会跳过；启动上下文测试还会触发应用启动任务。2026-10-12 阶段完整构建为 71 项测试通过、0 失败 0 跳过（2026-10-12，独立临时库 `medical_valley_isolation_test@127.0.0.1:13316`，用后已销毁，未调用真实模型）；前端 vue-tsc 构建与 oxlint/eslint 通过。

前端 `npm run build` 含类型检查；只读代码检查可用 `npx oxlint .` 与 `npx eslint .`。`npm run lint` 包含自动修复，`npm run format` 也会写文件。

正式交付还需在目标环境完成备份恢复复核、实际数据核验、权限验收与真实模型质量评测；临时实例上的备份恢复演练已通过（见上文「数据备份与恢复」），当前构建通过不能代替这些验收。

### 后台工作超时排障（2026-10-13）

`app.ai.hard-request-timeout-ms` 保留原配置名，现为后台工作告警阈值，默认 900000ms 且必须大于 SSE 截止时间。连接关闭后仍在运行的请求会保留并发名额；阈值到期记录告警，不强制回收。若出现告警及持续繁忙，应排查模型请求、工具和数据库阻塞。当前未提供可确认的模型取消机制，因此不能承诺挂起工作自动恢复。具体语义见 [流量控制](13-ai-traffic-control.md)。
