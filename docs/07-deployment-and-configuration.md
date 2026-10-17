# 07 部署与配置

## 环境要求

- JDK 21+
- Node.js `^20.19.0 || >=22.12.0`
- MySQL 9.7 LTS（Compose / CI 计划验证目标，尚未完成回归；部署目标待确认）

## 后端启动（medical-valley-server）

```bash
cd medical-valley-server

# 安全边界：bootstrap 会 DROP 重建业务表；只用于已核实的隔离 MySQL 和新建空 schema。
# 当前工作区禁止连接 127.0.0.1:3306/medical_valley；不要使用默认连接。
# 将主机、端口和 schema 替换为已核实的隔离目标；未设置密码时脚本会交互读取。
DB_HOST="$TARGET_DB_HOST" DB_PORT="$TARGET_DB_PORT" DB_USER="$TARGET_DB_USER" DB_NAME=medical_valley_dev ./sql/init.sh

# 启动服务时也显式指向同一隔离实例
DB_URL="jdbc:mysql://${TARGET_DB_HOST}:${TARGET_DB_PORT}/medical_valley_dev?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai" DB_USERNAME="$TARGET_DB_USER" DB_PASSWORD="$TARGET_DB_PASSWORD" ./mvnw spring-boot:run
```

后端默认运行在 `http://localhost:8080`，健康检查：`GET /api/health`。

> 手动备选：仅在已核实的新隔离 schema 中执行。创建 schema 和导入脚本时都要显式指定已核实的主机、端口、账号和新 schema；不可省略连接目标而落到本机默认端口。全部表结构、索引、字典与种子数据已合并到这一个脚本（原 `dict_data.sql` / `optimization_v2.sql` / `settlement_enterprise_user.sql` 已并入并删除）。
>
> 注意：`mysql_bootstrap.sql` 会 DROP 重建业务表，仅用于全新安装；`init.sh` 检测到目标库已有业务表时会提示确认，防止误覆盖存量数据。

### 使用 docker-compose 启动 MySQL（可选）

仓库根目录提供 `docker-compose.yml`，仅用于本地开发：绑定 `127.0.0.1:13397`，初始化 `medical_valley_dev` schema，并使用独立数据卷，不占用本机常见的 `3306` 端口或 `medical_valley` schema。首次使用时复制 `.env.example` 为 `.env`，在启动前填入自己的本地密码；密码未设置时 Compose 会拒绝启动。`.env` 已被 Git 忽略。后端必须显式配置 JDBC 地址 `jdbc:mysql://127.0.0.1:13397/medical_valley_dev`、用户名 `root` 和 `.env` 中的同一密码。首次启动仅在空数据卷执行 `mysql_bootstrap.sql`，其中会 DROP 重建业务表。停止服务使用 `docker compose down` 并保留数据；`docker compose down -v` 会删除该 Compose 专用数据卷中的全部本地开发数据。该文件不用于部署或数据库回归。

项目 CI 与本地 Compose 暂以 MySQL 9.7 LTS 作为计划验证目标，正式部署版本尚未核实，9.7 回归也尚未完成。该 Compose 只供本地开发使用。

前端生产构建 `npm run build` 产出 `dist/` 静态文件，由静态服务器托管。若将 `/api` 反向代理到后端，需要在构建时设置 `VITE_API_BASE_URL` 为对应站点根地址（代码自行追加 `/api` 路径），并为 SSE 关闭代理缓冲、配置足够的读取超时。默认构建仍直连 localhost:8080，部署时需替换。

### 存量数据库升级

仓库没有自动维护的迁移版本表，存量库的迁移状态必须依据目标库现有表/列逐项核对，不能从脚本文件或历史验收记录推断。先确认目标环境与 schema，取得可恢复备份，在隔离副本演练，再按缺项和依赖执行；不要对存量库执行 `mysql_bootstrap.sql`。

迁移脚本清单、依赖、固定 schema 与本次状态核对记录见 [SQL 使用说明](../medical-valley-server/sql/README.md)。早期脚本 `migration_repair_enterprise_name.sql`、`migration_id_generator.sql`、`migration_session.sql`、`migration_enterprise_isolation.sql`、`migration_ai.sql` 含固定 `USE medical_valley`；执行前确认脚本实际目标。企业归属结构补丁 `migration_enterprise_isolation_schema.sql` 使用当前选中的 schema 且不回填数据；旧脚本 `migration_enterprise_isolation.sql` 按名称回填，保留供历史追溯，不用于当前升级。新装 bootstrap 当前包含 24 张表。聊天限流无需迁移。

2026-10-15 的仓库核对没有连接业务数据库；现有交接记录对申请材料/办理任务迁移是否执行存在冲突，因此当前目标库迁移状态仍未确认。反馈回复等新版字段/表必须先在已核实目标环境完成缺项迁移，再部署读取它们的服务版本。

## 前端启动（medical-valley-web）

```bash
cd medical-valley-web
npm install
npm run dev      # 开发模式，默认 http://localhost:5173
npm run build    # 生产构建（先 vue-tsc 类型检查）
```

只读检查：`npm test`、`npm run lint`（或分别运行 `npx --no-install oxlint .`、`npx --no-install eslint .`）。`npm run lint:fix` 和 `npm run format` 会写入文件。

## 配置项

### 数据库（`medical-valley-server/src/main/resources/application.yml`）

下列为仓库默认值，不能直接用于当前工作区的启动或测试。先核实隔离目标，再显式覆盖全部连接变量；本机业务库不得连接，包括只读查询。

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

演练结论（2026-10-12 验证）：`mysqldump` 默认输出 `@@GLOBAL.GTID_PURGED`，恢复到新实例或异机时会报 ERROR 3546 失败，备份命令必须加 `--set-gtid-purged=OFF`。下方变量应从本地安全配置读取并核实；恢复示例使用新建空 schema，不要在测试中使用业务备份。

备份命令（已验证）：

```bash
mysqldump --host="$TARGET_DB_HOST" --port="$TARGET_DB_PORT" --user="$TARGET_DB_USER" --password --single-transaction --routines --triggers --set-gtid-purged=OFF --default-character-set=utf8mb4 "$TARGET_DB_NAME" > backup.sql
```

恢复步骤：

1. 创建一个全新的隔离 schema，并通过显式指定的主机、端口和账号连接；不要在恢复命令中删除现有 schema。
2. 导入：`mysql --host="$TARGET_DB_HOST" --port="$TARGET_DB_PORT" --user="$TARGET_DB_USER" --password --default-character-set=utf8mb4 --database="$RESTORE_DB_NAME" < backup.sql`
3. 校验表数量与关键表行数。2026-10-12 的历史演练针对当时 18 张表的 schema；当前 bootstrap 为 24 张表，正式目标恢复后按当前 schema 清单校验。

历史演练记录：2026-10-12 在独立临时实例（127.0.0.1:13316）完成删库→恢复→校验；当时 18 张表及抽查行数（`mv_enterprise` + `mv_repair_order` + `mv_admin_user` 共 178 行）恢复前后一致。该演练不是当前 24 张表版本的恢复验证。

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
APP_AI_ENABLED=false ./medical-valley-server/mvnw -f medical-valley-server/pom.xml -Dtest='AiAdmissionLimiterTest,AiChatAdmissionTest' test
```

完整 `test` / `package` 包含数据库集成测试，应先配置并核实隔离测试库，通过 `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` 指向它，并检查测试类的数据写入范围；禁止对业务库运行。对应门禁变量为 `ISOLATION_DB_TEST`、`PAGINATION_DB_TEST`、`REPAIR_DB_TEST` 和 `APPLY_TASK_DB_TEST`；未启用的门禁测试会跳过，不代表验证通过。Spring 上下文测试仍可能连接数据库，启动任务会改写合同/工单状态。以下 2026-10-12 的 71 项为历史阶段记录，不能当作当前全量基线：当时使用独立临时库 `medical_valley_isolation_test@127.0.0.1:13316`，用后已销毁；前端 vue-tsc 构建与 oxlint/eslint 也通过。

前端 `npm run build` 含类型检查；只读代码检查使用 `npm run lint`，也可分别运行 `npx --no-install oxlint .` 与 `npx --no-install eslint .`。`npm run lint:fix` 与 `npm run format` 会写文件。

正式交付还需在目标环境完成迁移状态确认、当前 schema 的备份恢复复核、实际数据核验、权限验收与真实模型质量评测；较早临时实例的备份恢复演练仅覆盖 18 张表。2026-10-15 本机 MySQL 9.6 隔离实例初始化崩溃，未运行数据库集成回归或启动后端；仓库的计划验证目标 MySQL 9.7 尚未回归，正式部署版本与目标浏览器业务链路仍待核实。当前状态见 [双端业务验收](16-business-acceptance.md)。

### 后台工作超时排障（2026-10-13）

`app.ai.hard-request-timeout-ms` 保留原配置名，现为后台工作告警阈值，默认 900000ms 且必须大于 SSE 截止时间。连接关闭后仍在运行的请求会保留并发名额；阈值到期记录告警，不强制回收。若出现告警及持续繁忙，应排查模型请求、工具和数据库阻塞。当前未提供可确认的模型取消机制，因此不能承诺挂起工作自动恢复。具体语义见 [流量控制](13-ai-traffic-control.md)。

## 模型目录与自定义中转

助手设置支持统一服务商下拉和自定义 OpenAI 兼容基础地址，模型选项来自服务目录，不固定具体模型版本。新增 `POST /api/ai/config/models` 只读取目录，但仍会把提供的密钥发送到指定服务；开发验证只能使用本地 stub/mock，不能填写真实密钥测试。目录自动发现仅访问公网 HTTPS，不支持本机或内网目录、URL 中的查询凭证、自动跳转；不支持目录的服务可手动填写模型名称。

常用地址参考 [DeepSeek 官方文档](https://api-docs.deepseek.com/api/list-models/)、[硅基流动官方文档](https://docs.siliconflow.cn/docs/userguide/capabilities/stream-mode)、[百炼区域与接口文档](https://www.alibabacloud.com/help/en/model-studio/regions)。预填地址仍可编辑，中转模型以该中转的目录为准。配置存储与单组聊天/向量地址策略不变，无数据库迁移。
