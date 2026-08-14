# 05 安全与权限

相关代码：`medical-valley-server/src/main/java/com/medicalvalley/server/security/`

## 认证机制（Token 会话，非 JWT）

> 注意：本项目**不使用 JWT**。认证方案为 UUID 随机 Token + 服务端会话。

- 登录成功后生成 `UUID` 随机串作为 Token，管理端前缀 `park-`，企业端前缀 `settlement-`。
- 会话存储于 MySQL `mv_session` 表（`DbSessionService`，`service/session/`），TTL 8 小时，用户信息以 JSON 存于 `payload` 列，读写时顺带清理过期行；**服务重启后登录态不丢失**。
- `SessionService` 是接口，`InMemorySessionService`（内存实现）保留作回退/测试，`DbSessionService` 以 `@Primary` 生效。

### 拦截器（`AuthInterceptor`）

- 由 `WebConfig` 注册到 `/api/**`，排除：`/api/health`、`/api/auth/login`、`/api/dicts/**`。
- 处理逻辑（`preHandle`）：
  1. 放行 `OPTIONS` 预检请求；
  2. `/api/settlement/auth/**` 直接放行（注册/登录）；
  3. `/api/settlement/**` 走 `SettlementService.getCurrentUser` 校验企业端会话；
  4. 其余路径走 `AuthService.requireCurrentUser` 校验管理端会话。
- 认证失败直接写出 `401` + JSON 响应；成功后用户放入 `UserContext`（`ThreadLocal<Object>`），`afterCompletion` 中清除。

## 密码加密（`PasswordHasher`）

- 算法：`PBKDF2WithHmacSHA256`，迭代 120000 次，密钥 256 位，盐 16 字节（`SecureRandom`）。
- 存储格式：`pbkdf2$iterations$base64(salt)$base64(hash)`。
- 验密使用常数时间比较，防时序攻击。
- **平滑迁移**：兼容明文密码（不以 `pbkdf2$` 开头时直接比对），配合登录时的 `needsUpgrade` 检查自动重哈希升级——种子数据中的明文 `123456` 会在管理员首次登录后自动升级为哈希。

## 角色权限模型（RBAC）

角色定义于 `AuthUser.permissions()`（硬编码于 record 内），权限粒度为 `{资源}:{操作}`：

| 角色 | 说明 | 权限范围 |
|------|------|----------|
| `super` | 超级管理员 | 全部 38 项权限（含 `admin:*`） |
| `park` | 园区运营人员 | 与 super 相同但**无 `admin:*`** |
| `property` | 物业人员 | 只读场地/申请/企业/合同/公告；车位增改（无删）；报修创建与处理（无删）；反馈创建与回复（无删） |

细粒度权限的挂载方式：`repair:process`、`feedback:reply` 与对应 `*:update` 以逗号组合挂在更新端点上（满足其一即放行）——物业角色无 `repair:update` / `feedback:update`，通过 `repair:process` / `feedback:reply` 获得工单处理与反馈回复能力。申请审批统一走 `apply:update`（审批与编辑共用 `PUT /api/applies/{id}`，角色集合相同，不单设 `apply:approve`）。

## 方法级鉴权（`@RequirePermission` + `PermissionAspect`）

- 注解：`@RequirePermission("enterprise:create")`，支持逗号分隔多个权限（满足其一即放行）。
- 切面：`PermissionAspect` 以 `@Before` 拦截，从 `UserContext` 取当前用户权限集校验；无权限抛 `SecurityException`，由 `GlobalExceptionHandler` 转为 `403`。
- 企业端接口不使用该注解，数据隔离通过「按当前企业用户的 `enterprise_id` 过滤数据」实现（`enterprise_name` 字符串匹配兜底，覆盖未回填的历史数据）；企业用户的 `enterpriseId` 每次请求实时查库，不依赖会话快照。

## 前端权限控制（三层）

前端代码：`medical-valley-web/src/router/`、`src/layouts/components/`（`ParkSidebar.vue`）、`src/composables/usePermission.ts`。

1. **路由层**（`router/index.ts` 守卫）：先校验登录态——`/park/**` 要求 `park-token`，`/settlement/**` 要求 `settlement-token`，分别跳各自登录页；再对声明了 `meta.roles` 的路由做角色校验，无权限重定向回 `/park/dashboard`。角色信息存于 localStorage，可被篡改绕过前端校验，接口层由后端 403 兜底。
2. **菜单层**（`ParkSidebar.vue`）：菜单项带 `roles` 数组，按当前用户角色过滤渲染——`super` 见全部 10 项，`park` 不见「管理员管理」，`property` 只见仪表盘 + 运营服务 4 项。
3. **操作层**（`usePermission.ts`）：`permissionConfig` 以 `"资源:操作"` 为键映射允许角色，暴露 `hasPermission` 等方法，页面用 `v-if="hasPermission('xxx:yyy')"` 控制按钮显隐。

## 双系统会话隔离

| | 园区管理端 | 企业入驻端 |
|---|---|---|
| Token 键 | `park-token` | `settlement-token` |
| 用户信息键 | `park-user-name` / `park-user-role` | `settlement-user-name` / `settlement-user-company` |
| 登录页 | `/park/login` | `/settlement/login` |
| 后端会话 | `park-` 前缀 Token | `settlement-` 前缀 Token |

两套 Token 完全独立，互不影响；企业用户无角色概念。
