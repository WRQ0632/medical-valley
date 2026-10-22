# 07 部署与配置

## 环境要求

- JDK 21+
- Node.js `^20.19.0 || >=22.12.0`
- MySQL 9.7 LTS（CI实际9.7.2隔离回归通过；部署目标待确认）

## 后端启动（medical-valley-server）

```bash
cd medical-valley-server

# 安全边界：bootstrap 会 DROP 重建业务表；只用于已核实的隔离 MySQL 和新建空 schema。
# 当前工作区禁止连接 127.0.0.1:3306/medical_valley；应用不再提供默认连接。
# 将主机、端口和 schema 替换为已核实的隔离目标；未设置密码时脚本会交互读取。
DB_HOST="${TARGET_DB_HOST:?请配置目标主机}" DB_PORT="${TARGET_DB_PORT:?请配置目标端口}" DB_USER="${TARGET_DB_USER:?请配置目标用户名}" DB_NAME=medical_valley_dev ./sql/init.sh

# 启动服务时也显式指向同一隔离实例
DB_URL="jdbc:mysql://${TARGET_DB_HOST:?请配置目标主机}:${TARGET_DB_PORT:?请配置目标端口}/medical_valley_dev?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai" \
DB_USERNAME="${TARGET_DB_USER:?请配置目标用户名}" DB_PASSWORD="${TARGET_DB_PASSWORD?请配置目标密码，可为空}" \
SPRING_PROFILES_ACTIVE=dev APP_AI_ENABLED=false APP_JOBS_ENABLED=false APP_JOBS_RUN_ON_STARTUP=false ./mvnw spring-boot:run
```

后端默认运行在 `http://localhost:8080`，健康检查：`GET /api/health`。

> 手动备选：仅在已核实的新隔离 schema 中执行。创建 schema 和导入脚本时都要显式指定已核实的主机、端口、账号和新 schema；不可省略连接目标而落到本机默认端口。全部表结构、索引、字典与种子数据已合并到这一个脚本（原 `dict_data.sql` / `optimization_v2.sql` / `settlement_enterprise_user.sql` 已并入并删除）。
>
> 注意：`mysql_bootstrap.sql` 会 DROP 重建业务表，仅用于全新安装；`init.sh` 检测到目标库已有业务表时会提示确认，防止误覆盖存量数据。

### 使用 docker-compose 启动 MySQL（可选）

已有本机 MySQL 时无需 Docker；Compose 是可选方案。仓库根目录提供 `docker-compose.yml`，仅用于本地开发：绑定 `127.0.0.1:13397`，初始化 `medical_valley_dev` schema，并使用独立数据卷，不占用本机常见的 `3306` 端口或 `medical_valley` schema。首次使用时复制 `.env.example` 为 `.env`，在启动前填入自己的本地密码；密码未设置时 Compose 会拒绝启动。`.env` 已被 Git 忽略。后端必须显式配置 JDBC 地址 `jdbc:mysql://127.0.0.1:13397/medical_valley_dev`、用户名 `root` 和 `.env` 中的同一密码。首次启动仅在空数据卷执行 `mysql_bootstrap.sql`，其中会 DROP 重建业务表。停止服务使用 `docker compose down` 并保留数据；`docker compose down -v` 会删除该 Compose 专用数据卷中的全部本地开发数据。该文件不用于部署或数据库回归。

项目 CI 与本地 Compose 使用 MySQL 9.7 LTS；候选已在Actions的9.7.2隔离实例通过完整后端回归和备份恢复，见[候选记录](22-candidate-ci.md)。正式部署版本尚未核实，该 Compose 只供本地开发使用。

前端生产构建 `npm run build` 产出 `dist/` 静态文件，由静态服务器托管。若将 `/api` 反向代理到后端，需要在构建时设置 `VITE_API_BASE_URL` 为对应站点根地址（代码自行追加 `/api` 路径），并为 SSE 关闭代理缓冲、配置足够的读取超时。默认构建仍直连 localhost:8080，部署时需替换。

### 存量数据库升级

仓库没有自动维护的迁移版本表，存量库的迁移状态必须依据目标库现有表/列逐项核对，不能从脚本文件或历史验收记录推断。先确认目标环境与 schema，取得可恢复备份，在隔离副本演练，再按缺项和依赖执行；不要对存量库执行 `mysql_bootstrap.sql`。

迁移脚本清单、依赖、固定 schema 与本次状态核对记录见 [SQL 使用说明](../medical-valley-server/sql/README.md)。当前常规迁移均使用连接选中的 schema；仅历史脚本 `migration_enterprise_isolation.sql` 仍含固定 `USE medical_valley`。2026-10-20 已在隔离合成旧表上验收常规升级及重放，不能据此判定业务库已迁移。企业归属结构补丁 `migration_enterprise_isolation_schema.sql` 使用当前选中的 schema 且不回填数据；旧脚本 `migration_enterprise_isolation.sql` 按名称回填，保留供历史追溯，不用于当前升级。新装 bootstrap 当前包含 24 张表。聊天限流无需迁移。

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

应用没有数据库回退目标或默认凭据；主配置与 `application-mysql.example.yml` 均要求显式配置。`StartupSafetyEnvironmentPostProcessor` 在配置文件加载后、创建连接池与业务单例前检查：

```yaml
spring:
  datasource:
    url: ${DB_URL:}
    username: ${DB_USERNAME:}
    password: ${DB_PASSWORD}
```

| 环境变量 / 等价属性 | 要求 |
|---|---|
| `DB_URL` / `spring.datasource.url` | 显式提供非空 `jdbc:mysql://` 地址，不提供时拒绝启动 |
| `DB_USERNAME` / `spring.datasource.username` | 显式提供非空用户名 |
| `DB_PASSWORD` / `spring.datasource.password` | 必须提供；隔离临时库可显式设为空，没有密码回退值 |

配置错误仅说明需配置的字段，不回显连接串、账号、密码或底层解析异常。检查不连接数据库，不确认 schema/迁移状态，也不授予任何目标库的连接权限。本工作区仍禁止访问 `127.0.0.1:3306/medical_valley`，包括只读查询。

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

### 环境配置与开关

使用 `SPRING_PROFILES_ACTIVE=dev` / `test` / `prod` 选择配置，数据库三项在任何环境都必须提供。安全检查使用Spring的profile判定，`spring.profiles.default=test/prod` 生效时也执行对应限制：test拒绝真实AI/状态作业，prod拒绝mock。

本机 IDEA 开发可将数据源放入 `medical-valley-server/config/application.local.yml`，在“有效配置文件”中填 `dev`，无需重复设置数据库环境变量。dev 可选导入 `./config/application.local.yml` 和 `./medical-valley-server/config/application.local.yml`，兼容工作目录为后端目录或项目根目录；只维护这一份本地文件，不要创建两份冲突配置。文件匹配 Git 忽略规则 `*.local.yml`，位于 resources 之外，不打包进 JAR。缺少本地文件且未提供环境变量或其他数据源属性时，仍在连接池创建前拒绝启动。test/prod 不主动导入该本地文件，AI 与作业默认关闭不变。此方式不授权 agent 连接本机业务库。

IDEA项目JDK应选择本机Java21；`.idea/`已整体取消跟踪并忽略，成员各自保留本地设置。首次检出包含删除记录的旧分支时，曾被跟踪的配置可能消失；需要重新选择项目SDK并重新导入Maven，不应把机器路径或凭据重新加入仓库。后端可跟踪的开发入口见[README](../medical-valley-server/README.md)，被忽略的HELP.md不作为团队依据。

IDEA若出现`Name for argument ... parameter name information not available`，先重新加载Maven项目并重新构建后端，再重启已有开发进程。项目显式配置`maven-compiler-plugin.parameters=true`；若使用IDEA自己的Java编译器，确认附加编译参数包含`-parameters`，并重新构建而不是仅重启旧class。全量统计路径已显式绑定`@PathVariable("resource")`，其回归刻意以不保留参数名的真实Controller验证HTTP绑定。此故障发生在Controller参数解析阶段，不能用更换数据库或调用模型排查；agent仍不得启动连接业务库的进程。


| 配置 | AI 默认行为 | 状态作业默认行为 | 启动检查 |
|---|---|---|---|
| 无 profile | AI 关闭，mock=false | 作业关闭，启动收敛关闭 | 校验显式数据源 |
| `dev` | AI 关闭；显式开启后默认 mock=true | 均关闭 | 可显式选择真实模式，但真实联调需单独授权 |
| `test` | AI 关闭；允许显式开启 mock | 均关闭 | 拒绝启用真实 AI、定时作业或启动收敛，防止继承环境变量后误触发 |
| `prod` | AI 关闭，mock=false | 均关闭 | 拒绝 mock；按部署需要显式开启 AI 或状态作业 |

`test` 仍不是无数据库环境：完整业务上下文和数据库测试需要显式隔离数据源。配置单元回归使用不扫描业务组件、不装配数据源的最小上下文和模拟依赖。项目 CI 使用 `test` profile、关闭 AI/作业，并指定一次性隔离 schema；配置完成不等于 CI 已验收。

### 定时任务（`application.yml`）

```yaml
app:
  jobs:
    enabled: ${APP_JOBS_ENABLED:false}
    run-on-startup: ${APP_JOBS_RUN_ON_STARTUP:false}
    contract-expiring-days: 30
    repair-timeout-hours: 48
```

默认不注册 `StatusScheduler`。只有显式 `APP_JOBS_ENABLED=true` 才注册每日 01:17 的合同流转和每小时第 23 分钟的工单超时处理；启动立即收敛还要求 `APP_JOBS_RUN_ON_STARTUP=true`，否则启动时不执行状态更新。两个开关相互独立，关闭作业并不禁止应用访问数据库。正式部署如需自动状态流转，必须在核实目标库后显式开启作业；启动收敛按维护安排选择，`test` profile 不允许开启。

部署命令准备示例（本轮未执行部署）：

```bash
DB_URL="${DEPLOY_DB_URL:?请先核实部署目标}" DB_USERNAME="${DEPLOY_DB_USERNAME:?请配置用户名}" \
DB_PASSWORD="${DEPLOY_DB_PASSWORD?请显式配置密码}" SPRING_PROFILES_ACTIVE=prod \
APP_AI_ENABLED=false APP_JOBS_ENABLED=true APP_JOBS_RUN_ON_STARTUP=false \
java -jar target/medical-valley-server-0.0.1-SNAPSHOT.jar
```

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

模型配置仍可由 super 在「助手设置」维护，默认 `app.ai.enabled=false`。关闭或 mock 时不构建真实模型、不执行向量检索/索引、模型目录查询及连通性测试；后两者返回明确业务错误。仅开启 AI 且关闭 mock 才允许外部模型访问，AI 关闭不等于数据库离线。

当前仍暂缓真实联调。无真实调用的开发演示使用 `SPRING_PROFILES_ACTIVE=dev APP_AI_ENABLED=true APP_AI_MOCK=true`（同时提供已核实的开发数据库）；这只验证 mock 聊天和草稿流程，不代表 RAG 质量。模型连通性测试与目录查询同样遵守总开关，真实模式下会访问供应商服务，本工作区本轮禁止调用。

```yaml
app:
  ai:
    enabled: ${APP_AI_ENABLED:false}
    mock: ${APP_AI_MOCK:false}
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

2026-10-20 已在两个全新MySQL9.6.0临时实例（13390→13391、不同UUID、GTID均ON）完成当前24表合成数据的跨实例备份恢复：81项结构/行数/全部列内容与3类原件哈希断言通过；恢复后后端27项HTTP验证、完整232项回归和打包通过。此前2026-10-12的18表抽查只是历史记录，当前证据不依赖它，也不使用业务备份。

当前推荐命令包含 `--single-transaction --quick --routines --triggers --hex-blob --set-gtid-purged=OFF --no-tablespaces --skip-add-locks`，只备份明确schema，不用`--databases`避免恢复时切换源schema。GTID启用且存在事务时默认AUTO才可能加入全局GTID/binlog控制；不能笼统说默认必然输出GTID_PURGED或任何恢复都会报3546。逻辑恢复与复制拓扑恢复的GTID策略不同。

完整命令、私有文件权限、停写/T0、全新恢复目标、逐表/原件验证、恢复后强制重登和发布失败时的数据处理见[发布回滚清单](21-release-and-rollback.md)。本轮工具 `scripts/accept_backup_restore.py` 只接受经核实的新临时实例、自己创建合成数据，不接受已有业务备份；具体门禁与运行方式也在该文档。

数据库备份包含材料、知识原件/片段、模型配置、身份核验审计、会话与提交凭证，不应仅导出早期基础表。向量缓存 `data/ai-embedding-store.ser` 不在SQL内，是可重建缓存；本轮AI关闭，不执行真实模型重建。正式目标恢复、实际业务备份、PITR、跨版本与RPO/RTO仍未验收。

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

完整 `test` / 未跳过测试的 `package` 包含数据库测试，应设置 `SPRING_PROFILES_ACTIVE=test`，并先配置和核实隔离测试库，通过 `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` 指向它，并检查测试类的数据写入范围；禁止对业务库运行。对应门禁变量为 `ISOLATION_DB_TEST`、`PAGINATION_DB_TEST`、`REPAIR_DB_TEST` 和 `APPLY_TASK_DB_TEST`；未启用的门禁测试会跳过，不代表验证通过。完整 Spring 上下文测试仍会访问隔离数据库；默认不执行状态作业，显式开启两个作业开关时会启动写入，test profile 会拒绝该配置（包括通过 `spring.profiles.default=test` 生效的情况）。以下 2026-10-12 的 71 项为历史阶段记录，不能当作当前全量基线：当时使用独立临时库 `medical_valley_isolation_test@127.0.0.1:13316`，用后已销毁；前端 vue-tsc 构建与 oxlint/eslint 也通过。

前端 `npm run build` 含类型检查；只读代码检查使用 `npm run lint`，也可分别运行 `npx --no-install oxlint .` 与 `npx --no-install eslint .`。`npm run lint:fix` 与 `npm run format` 会写文件。

正式交付还需在目标环境完成迁移状态确认、当前 schema 的备份恢复复核、实际数据核验、权限验收与真实模型质量评测；2026-10-20已补齐24表合成样本跨实例恢复，但未使用真实业务备份。2026-10-15 本机 MySQL 9.6 隔离实例初始化崩溃，未运行数据库集成回归或启动后端；后续候选已在MySQL9.7.2完成真实Actions隔离回归，见[候选记录](22-candidate-ci.md)；正式部署版本与目标浏览器业务链路仍待核实。当前状态见 [双端业务验收](16-business-acceptance.md)。

### 后台工作超时排障（2026-10-13）

`app.ai.hard-request-timeout-ms` 保留原配置名，现为后台工作告警阈值，默认 900000ms 且必须大于 SSE 截止时间。连接关闭后仍在运行的请求会保留并发名额；阈值到期记录告警，不强制回收。若出现告警及持续繁忙，应排查模型请求、工具和数据库阻塞。当前未提供可确认的模型取消机制，因此不能承诺挂起工作自动恢复。具体语义见 [流量控制](13-ai-traffic-control.md)。

## 模型目录与自定义中转

目录查询要求 `app.ai.enabled=true` 且 `app.ai.mock=false`；关闭或演示模式不会访问供应商目录。

助手设置支持统一服务商下拉和自定义 OpenAI 兼容基础地址，模型选项来自服务目录，不固定具体模型版本。新增 `POST /api/ai/config/models` 只读取目录，但仍会把提供的密钥发送到指定服务；开发验证只能使用本地 stub/mock，不能填写真实密钥测试。目录自动发现仅访问公网 HTTPS，不支持本机或内网目录、URL 中的查询凭证、自动跳转；不支持目录的服务可手动填写模型名称。

常用地址参考 [DeepSeek 官方文档](https://api-docs.deepseek.com/api/list-models/)、[硅基流动官方文档](https://docs.siliconflow.cn/docs/userguide/capabilities/stream-mode)、[百炼区域与接口文档](https://www.alibabacloud.com/help/en/model-studio/regions)。预填地址仍可编辑，中转模型以该中转的目录为准。配置存储与单组聊天/向量地址策略不变，无数据库迁移。

### 认证计算容量

`APP_AUTH_COMPUTATION_MAX_CONCURRENCY` 默认 2（1–64），限制单实例同时执行的密码事务；满额立即429，无等待队列。
应结合CPU、连接池和隔离压力测试调节，不能按数据库连接数直接放大；多实例总容量是各实例容量之和。
认证服务需经Spring代理且从事务外进入，调整事务advisor顺序必须同时运行 `AuthenticationComputationTest`。
该设置不依赖客户端IP，不替代代理来源信任或撞库限流。未开放任何Actuator端点，也未新增真实模型调用。

## 认证窗口的部署边界（2026-10-22）

本次无需数据库迁移或新外部依赖；窗口数值为应用内已确认默认值，见[安全说明](05-security-and-permissions.md#认证失败窗口与新密码规则2026-10-22)。全局计算并发配置`app.auth.computation.max-concurrency`继续生效，不替代失败窗口。窗口内存不跨重启/副本共享；无HTTP请求的内部密码操作共享internal来源，批量脚本不能假定无限调用配额。

限流取容器remoteAddr，不自行解析转发头。容器/框架若按代理配置改写该值，必须与网络隔离、可信代理和头剥离/重写共同核对；不能仅设置forward-headers-strategy就宣称来源可信。对外开放前按docs/28 E06验证伪造头直连及经代理效果；CORS由E07另行核对。旧密码长度兼容不代表请求体无限大小可安全开放，体积上限及超长旧口令恢复途径仍待确定。
