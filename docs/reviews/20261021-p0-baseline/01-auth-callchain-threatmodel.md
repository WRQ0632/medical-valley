# 产物一：认证调用链与威胁模型

基线：`67d10a2`（见同目录 README）。所有行号绑定该 SHA。本文件只记录现状与缺口，不含修复方案。
静态追踪为主，未经动态复现的条目已标注；主线程抽样复核了 `AuthService.login:41-60`、`PasswordHasher.matches/needsUpgrade:51-80`、`AuthInterceptor.preHandle:51-99`，与追踪结论一致。

## 1. 哈希/校验调用点穷举

grep 模式 `\.hash(|\.matches(|needsUpgrade`（范围 `src/main/java`）仅命中 5 个服务类：`AuthService`、`SettlementAuthService`、`AdminService`、`EnterpriseAccountPasswordService`、`PasswordHasher` 自身；`SettlementService` 仅委托。无遗漏入口的残余风险主要来自新增端点未走上述服务，未发现此类路径。

## 2. 入口调用链（六要素）

| # | 入口 | 事务 | 行锁（先于哈希） | 哈希调用 | 会话行为 | 错误响应（账号不存在/密码错误/禁用） |
|---|---|---|---|---|---|---|
| 1 | `POST /api/auth/login`（AuthController.java:39）→ `AuthService.login` | 方法级 `@Transactional`（AuthService.java:41） | `lockAdminAuthByAccount` FOR UPDATE（AdminQueries.java:31-46，:45 取得） | `matches`×1（:49）；`needsUpgrade`×1（:52）；条件 `hash`×1（:53）。**全在事务与锁内**；账号不存在/禁用 :46-47 直接抛，**不执行哈希** | 签发 `park-`+UUID（:56），写 `mv_session`；**不撤旧会话** | 三者统一 `"账号或密码错误，或当前账号已被禁用"` 400（:46-47,:50） |
| 2 | `GET /api/auth/me`、`POST /api/auth/logout`（AuthController.java:51,:66） | 无 | 不适用 | 不适用 | me：回库复核 enabled，停用即删当前 token（AuthService.java:87-97）；logout：删当前 token（:105-109） | 见各文案，均 400 |
| 3 | `POST /api/settlement/auth/register`（SettlementAuthController.java:32）→ `SettlementAuthService.register` | `@Transactional`（:35） | **无行锁**；唯一键 `uk_mv_enterprise_user_account` 兜底（mysql_bootstrap.sql:712；DuplicateKeyException→:61-64） | `hash`×1（:53，事务内） | 注册即签发 `settlement-`+UUID（:66） | 账号重复 → 400 `"账号已存在"`（预检 :44 / 兜底 :63；逃逸全局 409） |
| 4 | `POST /api/settlement/auth/login`（SettlementAuthController.java:45）→ `SettlementAuthService.login` | `@Transactional`（:84） | `lockEnterpriseUserByAccount` FOR UPDATE（SettlementQueries.java:30-49，:89 取得） | `matches`×1（:93）；`needsUpgrade`×1（:101）；条件 `hash`×1（:102）。**全在事务与锁内**；账号不存在 :90-91 直接抛，**不执行哈希** | 签发 token（:105）；**不撤旧会话** | 不存在/密码错统一 `"账号或密码错误"` 400（:91,:94）；**禁用单独文案** `"账号已被禁用"` 400（:96-98） |
| 5 | `GET /api/settlement/auth/me`、`POST .../logout`（SettlementAuthController.java:72,:58） | 无 | 不适用 | 不适用 | me：禁用 → 删会话 + 403 code=`SETTLEMENT_ACCOUNT_DISABLED`（:133-136；GlobalExceptionHandler.java:69-73）；logout：删当前 token | me 未带 token → 400（docs/08 已登记边界） |
| 6 | `PUT /api/settlement/profile/password`（SettlementProfileController.java:67）→ `SettlementAuthService.changePassword` | `@Transactional`（:166） | `lockEnterpriseUser` FOR UPDATE（SettlementQueries.java:377-385，:169） | `matches` 旧密码×1（:170）+ `hash` 新密码×1（:173），锁内 | 不签发；**删其他会话保留当前 token**（:174；SessionMapper.java:71-77） | 账号异常/旧密码不符统一 `"原密码错误"` 400（:170-171） |
| 7 | `POST /api/admins`（AdminController.java:92，`admin:create`）→ `AdminService.createAdmin` | `@Transactional`（AdminService.java:80） | `lockAdminMutations`：锁 `mv_id_generator` 'admin' 行作**全局互斥**（AdminQueries.java:21-23，:82） | `hash`×1（:87，**持全局互斥锁期间**） | 不签发 | 重复 → 400 `"管理员账号已存在"`（:155-157）；密码空/首尾空白 400（:177-184） |
| 8 | `PUT /api/admins/{id}`（AdminController.java:106，`admin:update`）→ `AdminService.updateAdmin` | `@Transactional`（:105） | `lockAdminMutations`（:109）→ `lockAdminById` FOR UPDATE（:110；AdminQueries.java:200-215）；超管计数同为 FOR UPDATE（AdminQueries.java:278-280） | 仅当 password 非空：`hash`×1（:124，持锁期间） | 改密时**删该管理员全部会话**（:125，keepToken=null） | 管理员不存在 → 400 无哈希（:111-112）；最后超管保护 400（:114-117） |
| 9 | `POST /api/enterprise-accounts/{id}/password`（EnterpriseVerificationController.java:78-82，`apply:update`）→ `EnterpriseAccountPasswordService` | `@Transactional`（EnterpriseAccountPasswordService.java:33） | `accounts.lock` FOR UPDATE（EnterpriseVerificationMapper.java:50，:45 取得） | `hash`×1（:52，锁内）；账号不存在/状态非法先抛，无哈希（:46-51） | 不签发；**删该账号全部会话**（:53） | 无权限 → 403 `"没有重置企业账号密码的权限"`（:56-61） |
| 10 | 企业核验 verify/revoke（EnterpriseVerificationController.java:64,:71） | `@Transactional` | 账号/企业行锁（EnterpriseVerificationMapper.java:50,:58,:66 FOR SHARE） | **不适用**（不读写 login_password，不触碰会话） | 不适用 | — |

补充事实：`AuthInterceptor` 排除 `/api/health`、`/api/auth/login`、`/api/dicts/**`，且 `/api/settlement/auth/` 前缀整段放行（AuthInterceptor.java:63-67，me/logout 由服务层自校验）；`OPTIONS` 一律放行（:53-56）；SSE 双端点在拦截范围内，preHandle 验身份，异步转交与完成均清 `UserContext`（:110-119）。会话 TTL 8 小时（SessionMapper.java:25-33），过期行惰性清理，无定时任务。

## 3. PasswordHasher 与密码策略事实

- PBKDF2WithHmacSHA256，120,000 迭代，256 位，16 字节随机盐，格式 `pbkdf2$iter$salt$hash`（PasswordHasher.java:19-42）。
- 非 `pbkdf2$` 前缀存储值走**明文等值比较**（:56-58，存量升级兼容分支，docs/08 已登记）。
- `needsUpgrade` **只判前缀、不判迭代次数**（:78-80）：低迭代的 pbkdf2 哈希不会触发升级重哈希。
- 密码策略不一致：企业注册/改密 `@Size(min=6)` **无上限**（SettlementRegisterRequest.java:19-20；SettlementPasswordUpdateRequest.java:13-14）；管理员建号/更新的 password **无 Bean Validation、无最小长度**（AdminUpsertRequest.java:18；AdminService.normalizePassword :175-186 仅查非空与首尾空白）；管理员重置企业密码 6-64（EnterpriseVerificationController.java:40）。

## 4. 威胁模型

六类最低检查项 + 本轮新增两类（重置授权、双域混用）。动态复现均未做，结论性质为静态证据。

### T1 在线撞库（缺口，证据充分）

登录/注册/改密/重置全路径**无失败计数、无锁定、无验证码、无限流**。已搜模式（`src/main/java`，大小写不敏感）：`attempt`、`failCount`、`failedLogin`、`lockout`、`captcha`、`verifyCode`、`rate.?limit`、`too.?many`、`限流`、`验证码`、`失败次数`、`账户锁`、`登录失败` 等，唯一命中为 AI 准入 `AiAdmissionLimiter`（仅服务聊天）。无登录失败落库。注意边界：本结论只覆盖应用代码，运行环境是否有网关保护未知。

### T2 账号枚举·内容通道

- 管理端登录：不存在/错误/禁用统一文案 ✓。
- 企业端登录：不存在与错误统一，但**禁用账号有独立文案** `"账号已被禁用"`（SettlementAuthService.java:96-98），但仅在 :93 密码校验成功后返回；错误密码仍返回通用错误，不能作为仅凭账号的内容枚举证据。
- 注册：`"账号已存在"` 显式可枚举（docs/08 记录为修复时的取舍）。
- 管理员建号重复文案仅暴露给已认证的管理端，风险低。

### T3 账号枚举·时间通道（缺口）

不存在账号在锁后、哈希前直接抛（AuthService.java:46-47 vs :49；SettlementAuthService.java:90-91 vs :93）→ 存在性可通过一次 PBKDF2 的耗时差探测。行锁等待本身也产生时间差。未做动态测量；是否消除与准入方案联动决定。

### T4 CPU 耗尽（缺口）

PBKDF2 120k 迭代具有计算成本（本轮未测耗时）；登录、注册为**匿名端点**，无任何准入与并发上限；所有哈希均在事务内执行。单次请求成本固定且高，适合放大攻击。

### T5 锁放大（缺口）

- 登录/改密：先取账号行锁再哈希 → 对单账号灌水会序列化该账号全部登录并占用连接，且压垮该行锁等待队列。
- 管理员建号/更新：`mv_id_generator` 'admin' 行是**全局互斥锁**，哈希在持锁期间执行（AdminService.java:82→:87、:109→:124）→ 管理端全部写操作全局串行且每次携带一次 PBKDF2。管理端流量低，风险次于登录，但机制同上。

### T6 会话撤销

三种既有语义（改密保留当前 / 管理员改密全踢 / 重置企业密码全踢）均有证据，本表作为"须改密"流程选择的核查基线。登录不撤旧会话 = 多端并存，是否有意待确认。拦截器每次请求回查账号 enabled（AuthService.java:91-97）✓，禁用即时生效。

### T7 重置授权（新增检查项）

管理员重置企业账号密码挂 `@RequirePermission("apply:update")`（EnterpriseVerificationController.java:78）→ super/park 可用、property 不可，与 docs/12 核验管理口径一致。登记事实，未见越权。

### T8 双域混用（新增检查项）

token 按域加前缀（`park-`/`settlement-`），拦截器按路径前缀分流到各自校验服务，会话表带 `user_type` 列、双域分别走 `getAdminUser`/`getSettlementUser`（SessionService 接口分列，SessionMapper.java）。静态层面未发现跨域复用路径；**未做跨域重放动态验证**，证据强度标注为静态。

## 5. 缺口汇总（输入到处置矩阵）

| 编号 | 缺口 | 关键证据 |
|---|---|---|
| GAP-1 | 认证路径无计算保护（无准入/限流/失败计数） | 本节 T1；T4；T5 |
| GAP-2 | 时间侧信道（不存在账号不哈希） | T3 |
| GAP-3 | 企业端正确密码后可区分禁用状态（非仅凭账号枚举） | T2 |
| GAP-4 | 密码策略不一致（管理员无最小长度、注册无上限） | 第 3 节 |
| GAP-5 | 默认密码无强制改密生命周期 | 第 3 节 + 种子共用哈希（mysql_bootstrap.sql:210） |
| GAP-6 | `needsUpgrade` 不判迭代次数 | PasswordHasher.java:78-80 |
| GAP-7 | 登录不撤旧会话（多端并存，意图待确认） | AuthService.java:56-60；SettlementAuthService.java:105-108 |
| GAP-8 | 来源可信/转发头信任规则未定义（部署契约缺口） | 拦截器未取客户端 IP；docs/28 E06/E07 未覆盖此项 |
