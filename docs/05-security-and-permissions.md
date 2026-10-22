# 05 安全与权限

相关代码：`medical-valley-server/src/main/java/com/medicalvalley/server/security/`

## 认证机制（Token 会话，非 JWT）

> 注意：本项目**不使用 JWT**。认证方案为 UUID 随机 Token + 服务端会话。

- 登录成功后生成 `UUID` 随机串作为 Token，管理端前缀 `park-`，企业端前缀 `settlement-`。
- 会话存储于 MySQL `mv_session` 表（`DbSessionService`，`service/session/`），TTL 8 小时，用户信息以 JSON 存于 `payload` 列，读写时顺带清理过期行；**服务重启后登录态不丢失**。
- `SessionService` 是接口，当前唯一实现为 `DbSessionService`，会话持久化到 MySQL。
- **改密后其他会话失效（2026-10-12）**：`SessionMapper.deleteUserSessions(userId, userType, keepToken)` 按用户删除会话。企业端 `changePassword` 保留当前 Token、踢出其余会话；管理端 `updateAdmin` 改密后全量下线该管理员会话（接口拿不到当前 Token，若操作人改自己的密码需重新登录）。
- **登录与改密串行化（2026-10-13）**：管理端登录（`AuthService.login`）、企业端登录（`SettlementService.login`）、管理端改密（`AdminService.updateAdmin`）、企业端改密（`SettlementService.changePassword`）都在事务内对账号行 `SELECT ... FOR UPDATE`（`lockAdminAuthByAccount` / `lockAdminById` / `lockEnterpriseUserByAccount` / `lockEnterpriseUser`），密码校验、会话签发与改密撤销共用同一把行锁，消除“已验证旧密码的登录在改密后仍签发有效会话”的竞态窗口。
- **密码原文策略（2026-10-13）**：注册、登录、改密全流程保留密码原文（不做 trim），首尾含空白字符的密码在注册/改密时被明确拒绝，避免“能设置成功但任何输入都登不上”的口令。

### 拦截器（`AuthInterceptor`）

- 由 `WebConfig` 注册到 `/api/**`，排除：`/api/health`、`/api/auth/login`、`/api/dicts/**`。
- 处理逻辑（`preHandle`）：
  1. 放行 `OPTIONS` 预检请求；
  2. `/api/settlement/auth/**` 直接放行（注册/登录）；
  3. `/api/settlement/**` 走 `SettlementService.getCurrentUser` 校验企业端会话；
  4. 其余路径走 `AuthService.requireCurrentUser` 校验管理端会话。
- 会话无效返回 `401`；企业账号禁用返回 `403` 和稳定错误码 `SETTLEMENT_ACCOUNT_DISABLED`，普通权限拒绝的 `403` 不带该码。认证拦截器与 `GlobalExceptionHandler` 共用错误码常量，前端通用请求仅对匹配当前 Token 的该类响应清理企业端会话，迟到响应不能注销新会话或园区会话。
- 用户身份放入 `UserContext`（`ThreadLocal<Object>`）。`preHandle` 先清理线程残留；同步完成和最终异步分派由 `afterCompletion` 清理；SSE 初始分派转入异步时，由 `AsyncHandlerInterceptor.afterConcurrentHandlingStarted` 立即清理原请求线程，不能等另一线程完成 SSE 后再清理。模型工具需要的身份仍在请求线程显式捕获并传递，不向后台线程隐式传播 ThreadLocal。
- 2026-10-19 回归使用双端真实聊天 Controller 与模拟模型服务，在 SSE 未完成时复用请求线程处理公开请求，再由另一线程完成 SSE；验证初始/最终分派身份清理和同步请求清理。该回归不启动 Spring 应用、不连接数据库、不调用真实模型。

## 密码加密（`PasswordHasher`）

- 算法：`PBKDF2WithHmacSHA256`，迭代 120000 次，密钥 256 位，盐 16 字节（`SecureRandom`）。
- 存储格式：`pbkdf2$iterations$base64(salt)$base64(hash)`。
- 哈希验密使用常数时间比较，防时序攻击；明文兼容分支为非常数时间比较，仅在存量库升级期触发。
- **种子密码已预哈希（2026-10-12）**：`sql/mysql_bootstrap.sql` 的种子管理员密码与列默认值由明文 `123456` 改为预计算 PBKDF2 哈希（`pbkdf2$120000$...`，由项目 `PasswordHasher` 生成，`matches`/`needsUpgrade` 行为已验证）。首次部署后应立即修改默认密码。
- **存量升级**：仍兼容明文密码（不以 `pbkdf2$` 开头时直接比对），配合登录时的 `needsUpgrade` 检查自动重哈希升级；该兼容分支仅服务存量库。

## 角色权限模型（RBAC）

角色定义于 `AuthUser.permissions()`（硬编码于 record 内），权限粒度为 `{资源}:{操作}`：

| 角色 | 说明 | 权限范围 |
|------|------|----------|
| `super` | 超级管理员 | 全部管理权限（含 `admin:*`） |
| `park` | 园区运营人员 | 常规园区管理权限，无 `admin:*`；AI 设置与知识库管理仅 super |
| `property` | 物业人员 | 只读场地/申请/企业/合同/公告；车位增改（无删）；报修创建与处理（无删）；反馈创建与回复（无删） |

**最后超管保护（2026-10-13）**：`AdminService.updateAdmin` / `deleteAdmin` 拒绝删除、禁用或降级最后一个 `enabled` 状态的 `super` 账号（所有管理员创建、更新、删除事务先锁定 `mv_id_generator` 的 `admin` 行，再锁定读取目标账号，最后以 `countEnabledSuperAdmins()` 锁定读检查；避免旧快照和并发角色变化绕过保护），避免出现无人可管理管理员的状态。

细粒度权限的挂载方式：`repair:process`、`feedback:reply` 与对应 `*:update` 以逗号组合挂在更新端点上（满足其一即放行）——物业角色无 `repair:update` / `feedback:update`，通过 `repair:process` / `feedback:reply` 获得工单处理与反馈回复能力。申请审批统一走 `apply:update`（审批与编辑共用 `PUT /api/applies/{id}`，角色集合相同，不单设 `apply:approve`）。

## 方法级鉴权（`@RequirePermission` + `PermissionAspect`）

- 注解：`@RequirePermission("enterprise:create")`，支持逗号分隔多个权限（满足其一即放行）。
- 切面：`PermissionAspect` 以 `@Before` 拦截，从 `UserContext` 取当前用户权限集校验；无权限抛 `SecurityException`，由 `GlobalExceptionHandler` 转为 `403`。
- 企业端接口不使用该注解；只按已核验 `enterprise_id` 与本人 `owner_user_id` 隔离业务数据，无企业名称兜底。具体访问规则见 [企业隔离](11-enterprise-isolation.md)。账号被禁用或删除后旧 Token 也无法继续使用。

## 前端权限控制（三层）

前端代码：`medical-valley-web/src/router/`、`src/components/layout/`（`ParkSidebar.vue`）、`src/composables/usePermission.ts`。

1. **路由层**（`router/index.ts` 守卫）：先校验登录态——`/park/**` 要求 `park-token`，`/settlement/**` 要求 `settlement-token`，分别跳各自登录页；再对声明了 `meta.roles` 的路由做角色校验，无权限重定向回 `/park/dashboard`。角色信息存于 localStorage，可被篡改绕过前端校验，接口层由后端 403 兜底。
2. **菜单层**（`ParkSidebar.vue`）：菜单项带 `roles` 数组，按当前用户角色过滤渲染——AI 设置、知识库与管理员管理仅 super 可见；企业账号核验三种角色均可见，property 只读；常规业务菜单按路由角色过滤。
3. **操作层**（`usePermission.ts`）：`permissionConfig` 以 `"资源:操作"` 为键映射允许角色，暴露 `hasPermission` 等方法，页面用 `v-if="hasPermission('xxx:yyy')"` 控制按钮显隐。该表与后端 `AuthUser.permissions()` 为同一份矩阵（2026-10-13 对齐：park 拥有各资源删除权，property 拥有车位增改/分配与报修处理权，`space:assign` 更正为后端键 `space:allocate`，移除后端不存在的 `parking:checkin`）；后端 `AuthUserPermissionsTest` 快照与前端 `tests/permission-config.test.mjs` 双向防漂移。

## 双系统会话隔离

| | 园区管理端 | 企业入驻端 |
|---|---|---|
| Token 键 | `park-token` | `settlement-token` |
| 用户信息键 | `park-user-name` / `park-user-role` | `settlement-user-name` / `settlement-user-company` / `settlement-user` |
| 登录页 | `/park/login` | `/settlement/login` |
| 后端会话 | `park-` 前缀 Token | `settlement-` 前缀 Token |

两套 Token 完全独立，互不影响；企业用户无角色概念。

企业端认证 store 监听 `localStorage` 的跨标签变化。已登录页面检测到 Token 被另一标签撤销时跳转登录页；检测到 Token 被另一账号替换时重载当前路由，清除旧账号页面缓存。企业端通用请求、SSE 聊天和材料下载的 `401` 共用会话失效处理，并核对失败请求携带的 Token 仍为当前 Token，避免迟到响应清除新会话。

## 企业核验、知识权限与聊天隔离

- 管理端会话携带稳定 `userId`；每次请求复核数据库账号状态与当前角色。旧版不含 ID 的管理端会话升级后须重新登录。
- 企业账号核验读取要求 `apply:view`，授予与撤销要求 `apply:update`，服务端从认证上下文确定操作人。状态更新与审计插入同一事务，修订号不一致时拒绝覆盖。
- 企业账号密码人工重置同样要求 `apply:update`（仅 super/park）；服务端锁定账号行、以 PBKDF2 更新密码并在同一事务撤销该账号全部企业端会话。密码不写入操作日志；重置后由管理员通过安全渠道通知账号本人。
- 公告已读状态以认证用户 ID 隔离，管理端不能代替其他用户写已读状态；用户或公告删除时由外键级联清理。
- 知识文档管理仅 super；已发布公开文档可供企业端检索，内部文档向已登录管理员开放。来源预览再次核对当前发布状态与访问范围。
- 聊天历史使用身份域＋账号 ID＋对话 UUID 派生键，不能仅凭他人的 UUID 读取历史；旧未绑定账号历史不回放。
- 聊天请求限流不覆盖登录、上传和模型连通性测试，也不是费用预算。实现边界见 [流量控制](13-ai-traffic-control.md)。

2026-10-20 累计改动复核：管理端申请材料的列表与下载均要求 `apply:view`，因此property按当前矩阵可只读查看/下载；这不授予审批、删除或企业端补传权限。下载Token只在Authorization头传递，不通过URL传递；企业Token不能用于管理端下载，匿名请求拒绝。默认test/prod profile的安全启动限制同样生效，见[收口记录](20-release-review.md)。

## 认证计算准入（2026-10-22）

双端登录、自助改密、企业注册、管理员建号/代改密、管理员重置企业密码共用单实例计算名额（8个入口）。
`app.auth.computation.max-concurrency`（环境变量 `APP_AUTH_COMPUTATION_MAX_CONCURRENCY`）默认 2，允许 1–64；非法值拒绝创建组件。
满额立即返回 HTTP 429、`Retry-After: 1` 和通用繁忙文案，不进入认证事务、获取连接、账号锁或执行密码哈希；没有准入等待队列或账号状态缓存。
该响应表示可以稍后重试，不保证一秒后一定取得名额。客户端不应无界自动重试。

`AuthenticationComputationAspect` 的顺序先于默认事务 advisor；名额覆盖原有事务全部生命周期，包含密码验证、旧格式升级、会话签发/撤销及提交/回滚，异常同样释放。
原有账号行锁、管理员互斥锁及锁序保持不变，未将密码验证移出行锁，也未改变企业改密保留当前会话、管理员改密/重置全量撤销的语义。
管理员纯资料更新（密码 null/空白）不占计算名额，保留既有事务行为。
密码计算入口不得从已开启的事务调用；切面检测到既有事务会拒绝，避免取得连接后才做准入。新增入口必须经 Spring 代理调用并标记 `@AuthenticationComputation`，禁止内部自调用绕过代理。

这是计算资源保护，不是登录失败次数限制或防撞库方案：同账号锁等待中的事务也占名额，因此热点账号可能暂时耗尽单实例容量。
请求级认证拦截器可能在此前查询既有会话；“不取连接”指被拒绝的认证服务事务，不表示已登录请求的全部 HTTP 处理都没有数据库读取。
2026-10-22 后续已增加下节失败窗口及新密码规则；可信代理证据及多实例共享准入仍独立待决；须改密本地实施见文末，不改变已有账号枚举响应。

并发回归另修正会话惰性清理锁序：账号事务内不执行全表过期会话删除，避免“先会话范围锁后账号锁”与登录的反向顺序。有效期校验及按用户撤销不变；非事务会话读写仍清理，只有持续登录而没有正常会话读取时，过期行可能暂留数据库，但不能用于认证。

## 认证失败窗口与新密码规则（2026-10-22）

`AuthenticationAttemptAspect` 在计算名额内、事务之前原子预留窗口预算（名额先于改密身份读取），凭据失败由内部异常类型结算；原账号行锁、旧格式升级、提交/回滚及会话签发/撤销顺序不变。管理员纯资料更新（密码null/blank）保持原事务语义，不消耗密码配额。新密码由Service强制校验，注册、自助改密与重置DTO另使用按code point计数的`@NewPassword`，不能用UTF16的`@Size`代替。

| 入口 | 单实例滚动窗口 |
|---|---|
| 双端登录 | 认证域＋来源＋账号5次失败/5分钟，来源跨域总计30次失败/5分钟 |
| 管理端自助改密 | 已验证管理员用户ID＋来源5次旧密码失败/5分钟；独立命名空间，仍计来源总失败窗，无需admin:update |
| 企业自助改密 | 已验证企业用户ID＋来源5次旧密码失败/5分钟，计入上述来源总失败窗 |
| 企业注册 | 来源10次提交/10分钟（成功、重复账号等均计入） |
| 管理员建号/设置管理员密码/重置企业密码 | 已授权操作者ID共享30次密码写入提交/分钟；权限先校验 |

失败预算包含在途请求，系统异常、计算繁忙及提交失败释放预留、不计密码失败；成功不清除他人失败记录。提交配额获准后不退款。拒绝为429、`AUTH_ATTEMPT_LIMITED`及`Retry-After`，在途/容量满提示1秒并不保证届时一定放行；不sleep、不排队、不做账号全局锁定。每类键至多10000项，每次新增最多轮转清理32项，不淘汰有效或在途记录；键以摘要保存，无新增凭据日志。

新密码统一15～128个Unicode code point，保留原文，拒绝首尾空白/控制字符、项目内整串弱口令清单和与账号忽略大小写相等的密码。不强制字符混搭，不自动规范化、不截断、不周期过期。清单是项目维护的`new-password-v1`小型样例，依据常见重复/序列/默认模式及[NIST密码验证指导](https://pages.nist.gov/800-63-4/sp800-63b/authenticators/#passwordver)，不是泄露库全集或完整合规认证。前端四处密码设置表单同步长度提示，管理员不再trim密码；429即使配置retry也不自动重试。

旧密码登录/校验和登录成功的重哈希不套新规则；已存6位、首尾空白或超128字符的密码仍按原文验证。企业自助改密保留当前会话，管理员改密/重置全撤销。新密码格式在密码事务前检查；重置时“与目标账号相同”的判断须在锁定目标账号后再检查，因此不能宣称所有密码错误都零DB访问。

**来源与残余边界**：只取容器remoteAddr、解析IP字面量，不读Forwarded/X-Forwarded-For/X-Real-IP，不做DNS查询；无HTTP上下文的内部调用共享internal来源。代理是否提前改写remoteAddr、谁能直连和头重写策略须在docs/28 E06单独核实。键只作保守归并（大小写、宽度、组合重音等），不改变认证查询；MySQL全部collation等价未覆盖，例如unicode_ci下straße/strasse仍可能落入不同账号窗，来源总窗继续兜底。NAT误伤、分布式低频猜测、重启清零、多实例不共享、旧输入请求体上限仍待G3处置；须改密的目标库迁移与存量名单证据仍待核实。本次无数据库结构变更，无迁移脚本。

详细实现与实际验证范围见[本轮验收](reviews/20261021-p0-baseline/08-auth-window-password-validation.md)；这些限制没有由开发代用户接受风险。


## 须改密与管理端自助改密（2026-10-22，本地实现）

双域账号各有password_change_required持久字段；登录/me返回passwordChangeRequired，服务端读取账号状态，旧会话payload不得绕过。管理员建号、代改管理员密码及重置企业密码原子置true；自助注册false；登录旧格式重哈希及纯资料更新不改状态。演示种子显式true，存量账号不按用户名/哈希自动标记。

受限身份仅可GET本域auth/me、POST本域auth/logout，以及PUT管理端/api/auth/password或企业端/api/settlement/profile/password；其余受保护业务在Controller前403/PASSWORD_CHANGE_REQUIRED，super无豁免。公开登录/注册、health/dicts和OPTIONS保留原契约。服务及助手入口补受限检查；前端跳转不构成安全边界。

管理端自助只改会话自己的账号，所有启用角色均可用，无需admin:update；改密后全部退出。企业端自助保留当前有效Token、撤销其他会话，不重签或续TTL。两域自助均要求正确原密码、符合新策略且新旧不同；旧密码按原文兼容验证，格式/同值错误不计原密码失败。计算名额→身份/失败窗口→事务→管理员互斥行（管理端）→账号→会话当前读→写入/撤销，锁后重新校验被撤销/过期Token，不在事务内做全局过期清理。

双端独立改密页不预取业务；导航先me确认，403须改密保留本域Token；迟到响应不清理替换账号。重置不承诺中断已通过校验的在途业务/SSE。旧版本不识别标记，不得激活后混跑；回退旧版须关闭外部入口或保留等效门禁，清会话不能替代。

[已批准的设计基线](reviews/20261021-p0-baseline/10-password-change-lifecycle-proposal.md)；[本地验收与未验证范围](reviews/20261021-p0-baseline/11-password-lifecycle-validation.md)。存量结构先用新增迁移核实，未执行任何业务库迁移，不等于目标环境G3已关闭。
