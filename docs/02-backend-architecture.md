# 02 后端架构

模块路径：`medical-valley-server/`，GAV：`com.medicalvalley:medical-valley-server:0.0.1-SNAPSHOT`。

## 依赖与配置

### Maven 依赖（`pom.xml`）

- 父工程 `spring-boot-starter-parent:3.4.5`，Java 21
- `spring-boot-starter-web` — REST MVC
- `spring-boot-starter-aop` — 权限切面与操作日志切面
- `spring-boot-starter-validation` — `@Valid` 参数校验
- `mybatis-spring-boot-starter:3.0.4` + `mysql-connector-j`（runtime）
- `langchain4j:1.0.1` + `langchain4j-open-ai:1.0.1` — AI Agent 底座（AiServices 流式 + 工具调用 + RAG）；
  仅用核心库手动构建模型，**不使用其 spring-boot starter**（starter 强制 yml 静态配置 api-key，与「模型配置入库、运行时动态构建」冲突）
- `lombok`（optional）、`spring-boot-devtools`（runtime/optional）
- `spring-boot-starter-test`（test）

### 应用配置（`src/main/resources/application.yml`）

| 配置项 | 值 / 说明 |
|--------|-----------|
| `server.port` | `8080` |
| `spring.datasource.url` | `jdbc:mysql://127.0.0.1:3306/medical_valley?...serverTimezone=Asia/Shanghai&useSSL=false`，可用 `DB_URL` 环境变量覆盖 |
| `spring.datasource.username/password` | `root` / `123456`（可被环境变量覆盖） |
| `mybatis.configuration.map-underscore-to-camel-case` | `true`，下划线列名自动转驼峰 |
| `spring.jackson.default-property-inclusion` | `non_null`，null 字段不参与序列化 |
| `app.cors.allowed-origins` | `http://localhost:5173`、`http://127.0.0.1:5173`（Vite 前端） |
| `app.jobs.contract-expiring-days` / `app.jobs.repair-timeout-hours` | 定时任务阈值（合同临期 30 天 / 工单超时 48 小时） |
| `app.ai.enabled` / `app.ai.mock` / `app.ai.store-file` | AI 总开关 / mock 流式回复（无 Key 环境联调用，可 `APP_AI_MOCK=true` 覆盖）/ 向量库序列化文件路径 |

另有 `application-mysql.example.yml` 作为参考示例（其中配置了 `mapper-locations`，但项目实际无 XML Mapper 目录）。

## 包结构（`com.medicalvalley.server`）

```
├── MedicalValleyServerApplication.java   # 启动类（@SpringBootApplication + @EnableScheduling）
├── ai/            # AI Agent 模块（可拔插，app.ai.enabled 总开关；删除本包 + 配置即还原为纯后台系统）
│   ├── config/    #   AiProperties（app.ai.*）、AiChatModelFactory（按 mv_model_config 启用行动态构建/缓存模型）
│   ├── controller/#   AiChatController（管理端 SSE）、SettlementAiChatController（企业端 SSE）、
│   │              #   AiConfigController（模型配置 CRUD + 连通性测试，仅 super）
│   ├── mapper/    #   AiModelConfigMapper、AiChatRecordMapper、AiKnowledgeMapper（纯注解 SQL）
│   ├── modules/   #   record DTO（ChatRequest、ModelConfig*、ChatRecordRow 等）
│   ├── service/   #   AiChatService（SSE 流式编排）、KnowledgeService（RAG）、
│   │              #   ModelConfigService、ChatRecordService、AiChatMemoryStore、Park/SettlementAssistant
│   └── tool/      #   SettlementTools（@Tool：查本企业申请/合同/工单）
├── common/        # ApiResponse、PageResponse、GlobalExceptionHandler、OperationLogAspect
├── config/        # WebConfig（CORS + 拦截器注册）、AppCorsProperties、AppJobsProperties
├── controller/    # 20 个 REST 控制器（公共 3 + 管理端 10 + 企业端 7）
├── job/           # StatusScheduler（合同到期 / 工单超时状态自动流转定时任务）
├── mapper/        # ParkQueryMapper（业务查询，约 1700 行纯注解 SQL）、SessionMapper（会话持久化）、
│                  #   StatusJobMapper（定时任务状态流转）
├── modules/       # 按领域分子包的 record DTO：
│                  #   admin / apply / auth / contract / dashboard / dict /
│                  #   enterprise / feedback / notice / parking / repair / settlement / space
├── security/      # AuthInterceptor、PasswordHasher、PermissionAspect、
│                  # RequirePermission、UserContext
└── service/       # 13 个 Service + session/（SessionService、
                   #   DbSessionService（@Primary，MySQL 持久化）、InMemorySessionService（内存回退））
```

分层调用链：**Controller → Service → ParkQueryMapper / SessionMapper → MySQL**，DTO 全部使用 Java `record`。

## 通用机制（common/）

- **`ApiResponse<T>`**：统一响应体 `{ success, message, data }`。
- **`PageResponse<T>`**：分页响应 `{ total, page, pageSize, totalPages, records }`。所有列表接口均为真正的服务端分页（SQL `LIMIT/OFFSET` + 独立 `COUNT` 查询，筛选条件下推到 `WHERE`）。管理端各列表 `page` 默认 1、`pageSize` 默认 500（对齐前端无分页 UI、全量展示的现状；显式传 `page`/`pageSize` 即按页取数），企业列表除外（`pageSize` 默认 10）；企业端各 list 同样支持 `page`/`pageSize`（默认 1/500）。
- **`GlobalExceptionHandler`**（`@RestControllerAdvice`）：
  - `IllegalArgumentException` → 400
  - `SecurityException` → 403
  - `MethodArgumentNotValidException` → 400（取首个字段错误信息）
  - 兜底 `Exception` → 500
- **`OperationLogAspect`**（`@Around`）：拦截所有 `@Transactional` 方法，按方法名前缀推断操作类型，记录开始 / 成功 / 失败及耗时日志。

## 数据访问（mapper/）

唯一的业务 Mapper 是 `mapper/ParkQueryMapper.java`（`@Mapper` 接口），另有 `SessionMapper`（会话持久化），特点：

- 全部使用注解 SQL（`@Select` / `@Insert` / `@Update` / `@Delete`），配合 Java 21 text block 书写，**无 XML 文件**。
- 列表查询用 `@Select({"<script>", ...})` 内嵌 `<script>` + `<where>` + `<if>` 实现动态筛选（关键字 `LIKE CONCAT('%',#{kw},'%')`、状态/类型过滤，`'all'` 视为不过滤）。
- 企业端数据隔离：企业端各列表（申请/合同/报修/反馈）按 `enterprise_id` 关联过滤，SQL 形如 `WHERE (#{enterpriseId} IS NOT NULL AND enterprise_id = #{enterpriseId}) OR enterprise_name = #{enterpriseName}`——`enterprise_id` 为主、企业名字符串匹配兜底（覆盖未回填 `enterprise_id` 的历史数据）；当前企业用户的 `enterpriseId` 每次请求实时查库（`requireEnterpriseUser`），不依赖会话快照，审批建档/企业改名后无需重新登录。全库无联表业务查询。
- **ID 生成**：不使用自增主键，通过 `mv_id_generator` 发号器表取号（`INSERT ... ON DUPLICATE KEY UPDATE value = LAST_INSERT_ID(value + 1)` + `SELECT LAST_INSERT_ID()`），行锁 + 连接级 `LAST_INSERT_ID()` 保证并发安全；业务编号（`SQ`/`BX`/`FB` 等）在 Service 层基于取到的 ID 拼接。
- 查询中用 `DATE_FORMAT(...,'%Y-%m-%d')` 直接输出字符串日期，与 record 的 String 字段对应；大量使用 `IFNULL(...,'-')` 做空值兜底。
- 仪表盘统计：十余条 COUNT 聚合 + 2 条 `GROUP BY DATE_FORMAT(date,'%Y-%m')` 的月度趋势查询；另有领域统计查询——合同金额月度汇总（`listContractAmountByMonth`）、反馈分类型平均处理时长（`listAvgProcessTimeByType` / `avgFeedbackProcessTime`）、报修状态计数与处理中平均进度（`countRepairsByStatus` / `avgProcessingRepairProgress`）、企业行业/规模分布（`countEnterprisesByIndustry` / `countEnterprisesByScale`）、管理员角色/部门分布（`countAdminsByRole` / `countAdminsByDepartment`）。

## 核心业务流（service/）

### 管理员登录（`AuthService.login`）

1. 按账号查 `mv_admin_user`，校验账号启用状态；
2. `PasswordHasher.matches` 验密；若库中仍是明文/旧格式（`needsUpgrade`），**登录成功时自动重哈希升级**；
3. 生成 `park-{UUID}` Token，写入 MySQL 会话表 `mv_session`（TTL 8 小时）；
4. 更新 `last_login`。

### 入驻申请审批流

1. 企业端 `SettlementService.submitApply` 提交：创建 `mv_apply_record`（status=`pending`，编号 `SQ+yyyyMMdd+4位序号`，申请日期取服务端当天；企业已建档时同步写入 `enterprise_id`），回写 `mv_enterprise_user.status='pending'` 与 `apply_id`；
2. 管理端无独立审批端点，通过 `PUT /api/applies/{id}` 更新 `status`（`approved` / `rejected` + `reason`）完成审批；
3. **审批通过自动建档**（`ApplyService.linkEnterpriseOnApproval`）：`status` 变为 `approved` 时按企业名查 `mv_enterprise`，不存在则以申请单字段（行业/规模/联系人/电话/申请日期）自动创建企业档案；随后回写 `mv_apply_record.enterprise_id`，并按 `apply_id` 回写 `mv_enterprise_user.enterprise_id`、将其状态激活为 `active`（否则审批后企业用户无法登录）。企业端后续提交报修/反馈时一并写入 `enterprise_id`；
4. 细粒度权限：`repair:process` / `feedback:reply` 与 `*:update` 以逗号组合挂在更新端点上（满足其一即放行），物业角色据此获得工单处理与反馈回复能力。

### 报修工单流转

企业端提交（初始 `status=pending`、`progress=0`）→ 管理端 `PUT /api/repairs/{id}` 更新状态（`pending → processing → completed`，另有 `timeout`）、处理人 `handler_name` 与进度 `progress`。

### 仪表盘统计（`DashboardService`）

- 概览 7 项聚合指标：企业总数、场地使用率（`reserved + in-use` / 总数）、车位使用率（`occupied` / 总数）、待处理报修（`pending + processing + timeout`）、待审批申请、临期合同（`status='expiring'`）、未读反馈。
- 图表数据：近 6 月场地使用趋势（基于合同签约数折算）、近 6 月企业增长、5 类报修类型分布、车位使用率。

### 数据保护规则

- **企业删除保护**（`EnterpriseService.deleteEnterprise`）：存在关联合同 / 场地 / 车位时抛出 `IllegalArgumentException` 拒绝删除。
- **唯一性校验**：企业名、场地 `code`、车位 `spaceNo`、合同 `contractNo`、管理员 `account` 均在 Service 层做 count 校验（更新时排除自身 ID）。
- **场地关联校验**：创建场地时若状态为 `reserved` / `in-use`，必须关联企业。

## 横切关注

- **事务**：所有写操作 Service 方法标注 `@Transactional`。
- **CORS**：`WebConfig` 对 `/api/**` 配置跨域，允许凭证，`maxAge=3600`，来源从 `AppCorsProperties`（`app.cors` 前缀，支持精确匹配与模式匹配）读取。
- **拦截器**：`AuthInterceptor` 注册到 `/api/**`，排除 `/api/health`、`/api/auth/login`、`/api/dicts/**`；详见 [05-安全与权限](./05-security-and-permissions.md)。
- **文件上传 / 静态资源**：无相关实现（全库无 `MultipartFile` / `ResourceHandler`）。
- **定时任务**：`job/StatusScheduler`（启动类已加 `@EnableScheduling`）。合同每天 01:17 流转：`expire_date` 已过置 `expired`，未来 30 天内到期的 `active` 合同置 `expiring`（阈值 `app.jobs.contract-expiring-days`）；工单每小时第 23 分钟流转：`pending` / `processing` 且提交超 48 小时置 `timeout`（阈值 `app.jobs.repair-timeout-hours`），`completed` 不动。启动后经 `ApplicationRunner` 立即执行一遍，让存量数据状态收敛。管理端手工 PUT 改状态能力保留。
- **测试**：仅有脚手架 `MedicalValleyServerApplicationTests`（`contextLoads`）。
