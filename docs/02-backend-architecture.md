# 02 后端架构

模块路径：`medical-valley-server/`，GAV：`com.medicalvalley:medical-valley-server:0.0.1-SNAPSHOT`。

## 依赖与配置

### Maven 依赖（`pom.xml`）

- 父工程 `spring-boot-starter-parent:3.4.5`，Java 21；当前POM显式保留编译参数名（`parameters=true`）。MVC隐式绑定依赖该元数据，统计路径另显式命名`resource`；IDEA需重新导入并构建，不能只运行旧class
- `spring-boot-starter-web` — REST MVC
- `spring-boot-starter-aop` — 权限切面与操作日志切面
- `spring-boot-starter-validation` — `@Valid` 参数校验
- `mybatis-spring-boot-starter:3.0.4` + `mysql-connector-j`（runtime）
- `langchain4j:1.0.1` + `langchain4j-open-ai:1.0.1` — AI Agent 底座（AiServices 流式 + 工具调用 + RAG）；
  仅用核心库手动构建模型，**不使用其 spring-boot starter**（starter 强制 yml 静态配置 api-key，与「模型配置入库、运行时动态构建」冲突）
- `spring-boot-devtools`（runtime/optional，开发期热重载）
- `spring-boot-starter-test`（test）

### 应用配置（`src/main/resources/application.yml`）

| 配置项 | 值 / 说明 |
|--------|-----------|
| `server.port` | `8080` |
| `spring.datasource.url` | 必须显式提供 MySQL JDBC 地址（`DB_URL` 或等价属性），无默认库；缺失时在创建连接池前失败 |
| `spring.datasource.username/password` | 必须显式提供 `DB_USERNAME` / `DB_PASSWORD` 或等价属性；用户名非空，密码可显式为空 |
| `mybatis.configuration.map-underscore-to-camel-case` | `true`，下划线列名自动转驼峰 |
| `spring.jackson.default-property-inclusion` | `non_null`，null 字段不参与序列化 |
| `app.cors.allowed-origins` | `http://localhost:5173`、`http://127.0.0.1:5173`（Vite 前端） |
| `app.jobs.contract-expiring-days` / `app.jobs.repair-timeout-hours` | 定时任务阈值（合同临期 30 天 / 工单超时 48 小时） |
| `app.jobs.enabled` / `app.jobs.run-on-startup` | 默认均 false；分别控制注册定时作业与启动立即收敛 |
| `app.ai.enabled` / `app.ai.mock` / `app.ai.store-file` | AI 总开关默认 false；mock 不访问外部模型；向量缓存文件路径 |

`META-INF/spring.factories` 注册 `StartupSafetyEnvironmentPostProcessor`，在配置文件加载后、创建单例前验证数据源和环境开关。`dev` 显式启用 AI 后默认 mock，`test` 拒绝真实 AI 与状态作业，`prod` 拒绝 mock。检查不连接数据库、不回显配置值；当前工作区仍不得连接 `127.0.0.1:3306/medical_valley`。

另有 `application-mysql.example.yml` 作为参考示例；当前使用注解 Mapper，无 XML Mapper 配置。

## 包结构（`com.medicalvalley.server`）

```
├── MedicalValleyServerApplication.java   # 启动类（@SpringBootApplication + @EnableScheduling）
├── ai/            # AI 模块（可拔插，app.ai.enabled 总开关；与公告等业务服务存在索引失效通知关联）
│   ├── config/    #   AiProperties（app.ai.*）、AiChatModelFactory（按 mv_model_config 启用行动态构建/缓存模型）
│   ├── controller/#   双端 SSE、模型配置/目录、知识管理/来源、企业端持久会话
│   ├── mapper/    #   模型、聊天、会话、知识文档与知识片段（纯注解 SQL）
│   ├── modules/   #   record DTO（ChatRequest、ModelConfig*、Conversation* 等）
│   ├── service/   #   AiChatService 编排模型流；AiSseSender 管理 SSE 生命周期；AiMockChatService 提供本地演示回复；
│   │              #   另含会话、模型目录、知识解析/索引与聊天记录服务
│   └── tool/      #   RepairTools、ApplyTools/ApplyTaskTools、SettlementTools、ParkStatsTools
├── common/        # ApiResponse、PageResponse、GlobalExceptionHandler、ResourceConflictException、日志/请求 ID
├── config/        # WebConfig（CORS + 拦截器注册）、AppCorsProperties、AppJobsProperties
├── controller/    # 公共、管理端、企业端、通知、申请材料/办理任务及企业核验 REST 控制器
├── job/           # StatusScheduler（合同到期 / 工单超时状态自动流转定时任务）
├── mapper/        # ParkQueryMapper（兼容聚合入口）；业务注解 SQL 按管理员、企业、合同、申请、
│                  #   仪表盘、场地、车位、报修、公告、反馈、企业端与发号器拆分到领域 Queries 接口；
│                  #   SessionMapper（会话持久化）、StatusJobMapper（定时任务状态流转）、EnterpriseVerificationMapper（核验审计）
├── modules/       # 按领域分子包的 record DTO：
│                  #   admin / apply / auth / contract / dashboard / dict /
│                  #   enterprise / feedback / notice / parking / repair / settlement / space
├── security/      # AuthInterceptor、PasswordHasher、PermissionAspect、
│                  # RequirePermission、UserContext
└── service/       # 领域 Service（SettlementService 组织企业端业务；SettlementAuthService 处理注册、登录、
                   # 企业端会话与改密；另含申请材料/办理任务、通知、停车分配与账号密码）+ session/（SessionService、
                   #   DbSessionService（MySQL 持久化））
```

分层调用链：**Controller → Service → 领域 Mapper → MySQL**，接口 DTO 主要使用 Java `record`。

## 通用机制（common/）

- **`ApiResponse<T>`**：统一响应体 `{ success, message, data }`。
- **`PageResponse<T>`**：分页响应 `{ total, page, pageSize, totalPages, records }`。所有列表接口均为真正的服务端分页（SQL `LIMIT/OFFSET` + 独立 `COUNT` 查询，筛选条件下推到 `WHERE`）。多数业务列表默认 `page=1,pageSize=500`；企业目录默认 10；企业账号核验/审计与知识文档列表默认 20。显式传 `page`/`pageSize` 即按页取数。
- **`GlobalExceptionHandler`**（`@RestControllerAdvice`）：
  - `IllegalArgumentException` → 400
  - `SecurityException` → 403
  - `MethodArgumentNotValidException` → 400（取首个字段错误信息）
  - `AiTrafficRejectedException` → 429 JSON + `Retry-After`（SSE 建立前拒绝）
  - 兜底 `Exception` → 500
- **`OperationLogAspect`**（`@Around`）：拦截所有 `@Transactional` 方法，按方法名前缀推断操作类型，记录开始 / 成功 / 失败及耗时日志；日志同时携带操作者（`UserContext` 中的姓名(角色)#ID 或企业账号#ID）、资源 ID（首个 `Long` 参数）与请求关联 ID（`RequestIdFilter` 写入 MDC 的 `requestId`，每请求一个短 UUID，贯穿拦截器与切面）。

## 数据访问（mapper/）

主要业务 Mapper 入口为 `mapper/ParkQueryMapper.java`，其继承管理员、企业、合同、申请、仪表盘、场地、车位、报修、公告、反馈、企业端、字典、健康检查和发号器等领域 Queries 接口；SQL 注解按领域分布，原有 `ParkQueryMapper` 注入类型保持兼容。另有企业核验、会话、定时任务及 AI 专用 Mapper，特点：

- 全部使用注解 SQL（`@Select` / `@Insert` / `@Update` / `@Delete`），配合 Java 21 text block 书写，**无 XML 文件**。
- 列表查询用 `@Select({"<script>", ...})` 内嵌 `<script>` + `<where>` + `<if>` 实现动态筛选（关键字 `LIKE CONCAT('%',#{kw},'%')`、状态/类型过滤，`'all'` 视为不过滤）。
- 企业端数据隔离：只使用已核验的 `enterprise_id` 访问企业共享业务数据；未核验账号按 `owner_user_id` 查看本人申请、未关联企业的报修与反馈，合同要求已核验企业身份。不按企业名称兜底。账号启用状态、角色与核验信息每次请求查库；详细规则见 [企业隔离](11-enterprise-isolation.md)。
- **ID 生成**：主要业务记录通过 `mv_id_generator` 发号器表取号（`INSERT ... ON DUPLICATE KEY UPDATE value = LAST_INSERT_ID(value + 1)` + `SELECT LAST_INSERT_ID()`），行锁 + 连接级 `LAST_INSERT_ID()` 保证并发安全；该规则不涵盖报修事件等自增辅助表。业务编号（`SQ`/`BX`/`FB` 等）在 Service 层基于取到的 ID 拼接。
- 查询中用 `DATE_FORMAT(...,'%Y-%m-%d')` 直接输出字符串日期，与 record 的 String 字段对应；大量使用 `IFNULL(...,'-')` 做空值兜底。
- 仪表盘统计：十余条 COUNT 聚合 + 2 条 `GROUP BY DATE_FORMAT(date,'%Y-%m')` 的月度趋势查询；另有领域统计查询——合同金额月度汇总（`listContractAmountByMonth`）、反馈分类型平均处理时长（`listAvgProcessTimeByType` / `avgFeedbackProcessTime`）、报修状态计数与处理中平均进度（`countRepairsByStatus` / `avgProcessingRepairProgress`）、企业行业/规模分布（`countEnterprisesByIndustry` / `countEnterprisesByScale`）、管理员角色/部门分布（`countAdminsByRole` / `countAdminsByDepartment`）。

## 核心业务流（service/）

### 管理员登录（`AuthService.login`）

1. 在事务内按账号锁定`mv_admin_user`，校验启用状态；与改密共用账号锁，避免验证旧密码后又签发新会话的竞态；
2. `PasswordHasher.matches` 验密；若库中仍是明文/旧格式（`needsUpgrade`），**登录成功时自动重哈希升级**；
3. 生成 `park-{UUID}` Token，写入 MySQL 会话表 `mv_session`（TTL 8 小时）；
4. 更新 `last_login`。

### 入驻申请审批流

1. 企业自助注册为 pending，不按申报名称关联现有企业。申请提交记录 `owner_user_id`；账号行加锁后检查最新申请，防止重复提交。
2. 管理端通过 `PUT /api/applies/{id}` 审批，审批通过须填写核验依据。审批按账号 → 申请顺序加锁；已关联企业的申请不能改名重用关联。
3. 审批通过建档或关联企业，由 `EnterpriseVerificationService` 统一授予最新本人申请对应的企业身份，并在同一事务写审计；撤回审批会撤销对应授权。禁用账号不会被审批重新启用，历史无提交者申请不自动授权。
4. 管理端可通过企业账号核验页处理历史账号，权限、修订号检查与审计规则见 [核验管理](12-enterprise-verification.md)。

### 报修工单流转

企业端提交初始`pending/0`；创建以认证域、账号和requestId保存幂等凭证。管理端更新先锁工单、检查expectedRevision，再校验流转：允许直接完成，completed不能退回；timeout由状态作业产生。工单更新、修订号和事件同事务。received_at、first_processed_at、completed_at按实际动作记录，历史未知时间不回填；全量耗时统计与列表筛选独立，见[报修工作流](15-repair-workflow.md)。

### 仪表盘统计（`DashboardService`）

- 概览 7 项聚合指标：企业总数、场地使用率（`reserved + in-use` / 总数）、车位使用率（`occupied` / 总数）、待处理报修（`pending + processing + timeout`）、待审批申请、临期合同（`status='expiring'`）、未读反馈。
- 图表数据：近6月合同签订数量趋势（contractTrendData，不是场地使用率趋势）、近 6 月企业增长、5 类报修类型分布、车位使用率。

### 数据保护规则

- **企业删除保护**（`EnterpriseService.deleteEnterprise`）：存在关联合同 / 场地 / 车位时抛出 `IllegalArgumentException` 拒绝删除。
- **唯一性校验**：企业名、场地 `code`、车位 `spaceNo`、合同 `contractNo`、管理员 `account` 均在 Service 层做 count 校验（更新时排除自身 ID）。
- **场地关联校验**：创建场地时若状态为 `reserved` / `in-use`，必须关联企业。

## 横切关注

- **事务**：主要业务写入事务放在Service，锁序及并发不变量见各域说明；不能仅凭方法名或注解推定跨自调用的独立事务。报修创建的内部调用复用外层事务。
- **CORS**：`WebConfig` 对 `/api/**` 配置跨域，允许凭证，`maxAge=3600`，来源从 `AppCorsProperties`（`app.cors` 前缀，支持精确匹配与模式匹配）读取。
- **拦截器**：`AuthInterceptor` 注册到 `/api/**`，排除 `/api/health`、`/api/auth/login`、`/api/dicts/**`；详见 [05-安全与权限](./05-security-and-permissions.md)。
- **文件上传**：知识库管理支持 multipart 文档上传（单文件 5 MiB、请求 6 MB），原文件与解析片段持久化到数据库；无需开放静态资源目录。
- **定时任务**：启动类保留 `@EnableScheduling` 设施，但默认不注册 `job/StatusScheduler`。只有 `app.jobs.enabled=true` 才执行原有每日 01:17 的合同状态流转和每小时第 23 分钟的工单超时处理；另有 `app.jobs.run-on-startup=true` 才经 `ApplicationRunner` 启动立即收敛。状态条件和阈值（合同临期 30 天、工单超时 48 小时）不变，`completed` 不回退；管理端手工 PUT 能力保留。部署要使用自动流转时须显式开启。
- **测试**：当前测试用Spring Framework的`@MockitoSpyBean`替代Boot弃用的`@SpyBean`；数据库门禁未启用时不算数据库验收。新增知识解析与权限、企业隔离与核验事务、AI 准入与生命周期回归、管理端统计工具（`ParkStatsToolsTest` 13 例 + `ContractStatsIsolationTest` 4 例真实 MySQL 隔离回归）与聚合健康检查（`HealthControllerTest` 3 例）；2026-10-12 阶段完整后端构建通过 71 项测试（0 失败、0 跳过，2026-10-12），部分测试需要独立 MySQL。详见专题文档 10～13。

## AI 编排与知识索引

`KnowledgeDocumentService` 负责解析、草稿、发布与原文件；`KnowledgeService` 负责内存向量索引、序列化缓存、按可见范围检索与来源预览。发布文档、更新公告或修改模型配置后，事务提交再使索引失效，后台单线程合并重建任务。当前仍为全量重建，检索前核对语料摘要，规模增长后的优化见 [已知问题](08-known-issues.md)。PDF 解析使用 PDFBox 3.0.8。

`AiAdmissionLimiter` 在重型工作前按认证账号限流，控制账号、进程与单对话并发。`AiChatService` 管理 SSE、截止定时器与名额释放；mock 使用固定线程池。聊天记忆键包含身份域、稳定账号 ID 与客户端 UUID，内存最多缓存 500 个会话。截止时间只结束连接，真实模型名额保留到实际工作结束。见 [流量控制](13-ai-traffic-control.md)。
