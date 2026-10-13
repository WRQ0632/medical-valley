# 06 前端架构

模块路径：`medical-valley-web/`。Vue 3.5 + TypeScript + Vite 7，Composition API 风格。

## 工程配置

- **依赖**（`package.json`）：`vue ^3.5.29`、`vue-router ^5.0.3`、`pinia ^3.0.4`、`element-plus ^2.11.4`、`echarts ^6.0.0` + `vue-echarts ^8.0.1`、`markdown-it ^15`（AI 回复 Markdown 渲染，配套 dev 依赖 `@types/markdown-it`）。Node 要求 `^20.19.0 || >=22.12.0`。**无 axios**，HTTP 基于原生 `fetch` 封装。
- **脚本**：`dev`（vite）、`build`（先 `vue-tsc` 类型检查再构建）、`preview`、`lint`（oxlint + eslint）、`format`。
- **`vite.config.ts`**：别名 `@` → `./src`；**未配置 `server.proxy`**，后端地址通过环境变量 `VITE_API_BASE_URL` 注入（默认 `http://localhost:8080`），前端直接跨域请求后端。
- **TS 配置**：`tsconfig.app.json` 继承 `@vue/tsconfig/tsconfig.dom.json`，开启 `noUncheckedIndexedAccess`。

## 入口与布局

- `src/main.ts`：全局注册 Element Plus 图标 → Pinia → Element Plus → Router → 启动时 `loadAllDicts()` 预加载字典 → mount。
- `src/App.vue`：仅 `<RouterView />` 与全局样式（`min-width: 1024px`）。

两套布局（`src/layouts/`），均内置明暗双主题 CSS 变量体系（`data-theme` 切换）：

| 布局 | 用途 | 结构 |
|------|------|------|
| `layouts/park/index.vue` | 园区管理端 | `ParkSidebar`（可折叠、按角色过滤菜单）+ `ParkHeader`（标题/主题/通知/用户下拉 + **「✦ 园区助手」蓝底文字按钮**，位于日期左侧）+ `<router-view>`（page 过渡动画）+ `ChatWidget`（`v-model:open`，`scope="park"`），主题存 `park-theme`；≥1440px 时面板经 `.ai-dock` 列容器作为页面右侧单独一列推挤主内容，<1440px 降级为盖在页面上的抽屉 |
| `layouts/settlement/index.vue` | 企业端 | 内联侧边栏（菜单硬编码：工作台/业务办理/服务支持，**服务支持组含「园区助手」入口**，无 path 条目点击开关面板）+ 顶栏（页面标题 + 「✦ 园区助手」按钮，<768px 按钮只显示 ✦ 图标）+ `ChatWidget`（`v-model:open`，`scope="settlement"`），主题存 `settlement-theme`；推挤列/抽屉规则与园区端一致，<768px 面板全屏 |

## 路由（`src/router/`）

全部路由均为懒加载。路由表（`src/router/routes.ts`）：

### 公共

| 路径 | 组件 | 说明 |
|------|------|------|
| `/` | — | 重定向 → `/portal` |
| `/portal` | `views/portal/index.vue` | 双系统选择门户 |
| `/help` | `views/help/index.vue` | 静态 FAQ 帮助页 |

### 企业入驻端（布局 `layouts/settlement/index.vue`）

| 路径 | name | 说明 |
|------|------|------|
| `/settlement/login` | `settlement-login` | 企业登录（不在布局内） |
| `/settlement/register` | `settlement-register` | 企业注册（注册即登录） |
| `/settlement/portal` | `settlement-portal` | 工作台（快捷入口、申请统计、公告） |
| `/settlement/apply` | `settlement-apply` | 我的入驻申请（列表 + 提交弹窗） |
| `/settlement/contract` | `settlement-contract` | 我的合同（只读） |
| `/settlement/repair` | `settlement-repair` | 报修服务（列表 + 提交弹窗） |
| `/settlement/feedback` | `settlement-feedback` | 意见反馈（列表 + 提交弹窗，可查看园区处理状态） |
| `/settlement/profile` | `settlement-profile` | 企业资料（信息查看、联系资料编辑、修改密码） |
| `/settlement/notice` | `settlement-notice` | 公告通知（卡片式只读） |

### 园区管理端（布局 `layouts/park/index.vue`）

| 路径 | name | meta.roles |
|------|------|-----------|
| `/park/login` | `park-login` | —（不在布局内） |
| `/park/dashboard` | `park-dashboard` | super / park / property |
| `/park/search` | `park-search` | super / park / property |
| `/park/enterprise` | `park-enterprise` | super / park |
| `/park/space` | `park-space` | super / park |
| `/park/apply` | `park-apply` | super / park |
| `/park/contract` | `park-contract` | super / park |
| `/park/parking` | `park-parking` | super / park / property |
| `/park/repair` | `park-repair` | super / park / property |
| `/park/notice` | `park-notice` | super / park / property |
| `/park/feedback` | `park-feedback` | super / park / property |
| `/park/admin` | `park-admin` | super |
| `/park/ai-setting` | `park-ai-setting` | super |
| `/park/knowledge` | `park-knowledge` | super |
| `/park/enterprise-accounts` | `park-enterprise-accounts` | super / park / property（只读） |

### 路由守卫（`router/index.ts` 的 `beforeEach`）

- 每次导航先 `authStore.initAuth()` 从 localStorage 恢复会话；
- `/settlement/**`（除 login/register）要求存在 `settlement-token`，否则跳 `/settlement/login`；
- `/park/**`（除 `/park/login`）要求 `authStore.isLoggedIn`（即 `park-token`），否则跳 `/park/login`；
- 登录校验之外，对声明了 `meta.roles` 的路由再做**角色校验**，无权限时重定向回 `/park/dashboard`。注意：角色信息存于 localStorage，可被篡改绕过前端校验，接口层仍需后端 403 兜底（详见 [05-安全与权限](./05-security-and-permissions.md)）。

## 状态管理（`src/stores/`）

唯一的 store：`stores/auth.ts`（`useAuthStore`，setup 语法），仅服务园区管理端：

- 状态：`token`、`userInfo: UserInfo | null`、计算属性 `isLoggedIn`；
- 方法：`login(username, password)`、`logout()`、`initAuth()`；
- 持久化：**不使用 pinia 持久化插件**，由 `services/auth.ts` 手动读写 localStorage（`park-token` / `park-user-name` / `park-user-role`）；
- 企业端没有 store，登录态直接散落在 `settlement-*` localStorage 键中操作。

## API 层

### 请求封装（`src/api/http.ts`）

- `request<T>(path, options)`：拼接 `baseUrl`（`import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'`）；自动带 `Content-Type: application/json` 与 `Authorization: Bearer <park-token>`；支持 `showLoading`（计数式加载提示）、`retry`/`retryDelay`（递增延迟重试，401 不重试）。
- HTTP 非 2xx 时解析响应体 `message`；401 时按当前路径前缀区分所属系统——企业端清除 `settlement-*` 存储并跳 `/settlement/login`，管理端清除 `park-*` 并跳 `/park/login`。
- `requestData<T>`：解包 `ApiEnvelope<T>`（`{success, message, data}`），`success=false` 时 ElMessage 报错并抛 `ApiError`。
- 企业端接口通过 `tokenKey: 'settlement-token'` 请求选项注入企业端 token（`services/settlement.ts` 已统一改造，不再手动拼 `Authorization` 头）。

### 业务服务层（`src/services/`）

| 模块 | 主要方法 → 接口 |
|------|----------------|
| `auth.ts` | `loginWithPassword` → `POST /api/auth/login`；`logoutSession` → `POST /api/auth/logout`；localStorage 会话管理 |
| `dashboard.ts` | `getDashboardOverview` / `getDashboardChartData` → `/api/dashboard/*` |
| `enterprise.ts` | `getEnterpriseList`（keyword/status/page/pageSize）、`createEnterprise`、`updateEnterprise`、`deleteEnterprise` → `/api/enterprises` |
| `space.ts` | `getSpaceList`、增删改 → `/api/spaces` |
| `apply.ts` | `getApplyList`、增删改 → `/api/applies` |
| `contract.ts` | `getContractList`（keyword/status/type）、增删改 → `/api/contracts` |
| `parking.ts` | `getParkingList`、`getParkingDetail`、增删改 → `/api/parkings` |
| `repair.ts` | `getRepairList`、增删改 → `/api/repairs` |
| `notice.ts` | `getNoticeList(range)`、增删改 → `/api/notices` |
| `feedback.ts` | `getFeedbackList`、增删改（id 为 string） → `/api/feedbacks` |
| `admin.ts` | `getAdminList`、增删改 → `/api/admins` |
| `dict.ts` | `getAllDicts` / `getDictsByType` → `/api/dicts*`；`loadAllDicts`（模块级 `dictCache` 缓存）、`getDictLabel` / `getDictOptions`（同步读缓存） |
| `settlement.ts` | 企业端全部接口：`settlementLogin` / `settlementRegister` / `getSettlementApplyList` / `submitSettlementApply` / `getSettlementContractList` / `getSettlementRepairList` / `submitSettlementRepair` / `getSettlementFeedbackList` / `submitSettlementFeedback` / `getSettlementProfile` / `updateSettlementProfile` / `changeSettlementPassword` / `getSettlementNoticeList` |
| `knowledge.ts` | 知识文档上传、预览、发布、停用、下载、索引状态与来源预览 |
| `enterpriseVerification.ts` | 企业账号分页查询、目标企业检索、核验、撤销与审计查询 |
| `ai.ts` | 模型配置 CRUD + 启停 + 连通性测试 → `/api/ai/config*`（仅 super，enable/disable 为 POST）；`streamChat(message, sessionId, callbacks, scope, signal)` → `POST /api/ai/chat`（park）/ `POST /api/settlement/ai/chat`（settlement），fetch + ReadableStream 自解析 SSE（不用 EventSource，因需 `Authorization` 头），处理 data 粘包/跨 chunk 半行/心跳注释行，回调 `onDelta`/`onDone`/`onError`/`onConfirm`/`onSources`（confirm 事件带 `action` + `payload`，如 `repair:create` 报修起草），支持 `AbortSignal` 中途停止 |

业务实体类型（`EnterpriseItem`、`SpaceItem`、`ContractItem` 等）就近定义在各 service 文件内并导出。

## 类型定义（`src/types/`）

仅 `types/auth.ts`：`UserInfo`、`AuthSession`、`LoginPayload`。其余类型分散在 services 中。

## 公共组件与组合式函数

### `src/components/common/`（统一导出）

- `StatCard.vue`：统计卡片（趋势、渐变配色、loading，数字变化 `requestAnimationFrame` 缓动动画）
- `ChartCard.vue`：图表容器卡片（标题 + 副标题 + actions 插槽 + loading 遮罩）
- `SearchBox.vue`：搜索框；`ActionButton.vue`：通用按钮；`DetailDialog.vue`：通用详情对话框（label/value 列表，报修/公告/反馈/管理员四页「查看」共用）。`utils/exportCsv.ts`：`exportCsv`（带 BOM UTF-8 CSV 下载）+ `fetchAllPages`（按筛选条件循环拉全量，每页 500），管理端 8 个列表页与仪表盘「导出」共用。

### `src/components/layout/`

- `ParkSidebar.vue`：管理端侧边栏，菜单按 `authStore.userInfo.role` 过滤（四组：总览/园区管理/运营服务/系统管理，系统管理组含「管理员管理」「AI 设置」「知识库管理」，均 `roles: ['super']`）
- `ParkHeader.vue`：管理端头部（全局搜索【回车跳 `/park/search` 结果页，⌘K/Ctrl+K 聚焦】、通知下拉【调 `/api/notices?range=week`，为空时回退最新 5 条已发布公告；「查看全部通知」跳 `/park/notice`】、「新建」下拉【带 `create=1` 跳转目标页自动弹新建对话框】、「✦ 园区助手」按钮、用户下拉、主题切换）
- `views/park/search/index.vue`：全局搜索结果页（`/park/search?q=`），并行查企业/合同/报修接口（`keyword` 参数）与公告（接口无 keyword，前端按标题/内容过滤），按模块分组展示前 5 条与总数；单组 403/异常显示"暂不可用"，不影响其他组。

### `src/components/ai/`

- `ChatWidget.vue`：园区助手聊天面板（两套布局各挂一个，`scope` prop 区分 park/settlement，开关由布局通过 `v-model:open` 控制——park 端入口在 `ParkHeader` 顶栏「✦ 园区助手」按钮，settlement 端入口在顶栏按钮与侧边栏「服务支持 → 园区助手」）。标题「✦ 园区助手」，右上角关闭按钮，再点一次入口按钮也能收起。面板宽 480px，两种展开方式由布局按视口宽度（`useMediaQuery('(min-width: 1440px)')`）经 `docked` prop 切换：宽屏作为布局右侧列（静态占位、推挤主内容，宽度动画在布局 `.ai-dock` 容器上），窄屏为右侧滑出抽屉 + 半透明遮罩（点遮罩收起，<768px 全屏）。空状态显示「可以问我园区数据、政策和报修」+ 3 个按 scope 区分的示例问题按钮（点击直接发送）；消息气泡（用户蓝底白字靠右、AI 浅灰底靠左），仅带参考资料时气泡下方小字显示来源（点击可预览原文）；AI 回复用 `markdown-it`（`html: false` 防 XSS）渲染；SSE 流式追加（打字机光标 + 自动滚底）、Enter 发送 / Shift+Enter 换行、发送中可 `AbortController` 停止、`sessionId` 组件内保存实现多轮上下文、「新对话」清空；样式全部走主题 CSS 变量。**报修确认卡片**（仅 settlement 端）：白底卡片（暗色主题回落 `--bg-card`），缺失字段橙色标注「待补充」；收到 `confirm` 事件（`repair:create`）先暂存，流结束（done）后追加卡片展示类型（`getDictLabel('repair_type', code)` 转中文）/内容/位置/联系人/电话；「确认提交」走 `submitSettlementRepair`（成功后卡片显示工单号并追加 system 消息，失败保持可重试），「取消」置灰，两操作均为一次性。

### `src/composables/`

- `useEcharts.ts`：单例式按需注册 ECharts 模块（CanvasRenderer、Line/Bar/Pie/Gauge、Grid/Tooltip/Legend）；用 `MutationObserver` 监听 `data-theme` 返回响应式 `isDark`，图表配色跟随主题。
- `usePermission.ts`：操作级权限控制（`hasPermission` / `isSuperAdmin` 等），详见 [05-安全与权限](./05-security-and-permissions.md)。

## 图表（ECharts）

通过 `vue-echarts` 的 `<v-chart>` + `useEcharts()` 按需注册，共 6 个页面使用（全部在管理端）：

| 页面 | 图表 | 数据来源 |
|------|------|----------|
| `park/dashboard` | 场地使用趋势折线、企业入驻柱状、报修类型环形饼图、车位使用率仪表盘 | `/api/dashboard/chart-data` |
| `park/enterprise` | 行业分布饼图、规模分布柱状图 | `/api/enterprises/stats/distribution` |
| `park/contract` | 合同金额月度趋势折线、类型分布饼图 | 趋势图 `/api/contracts/amount-trend`；类型图 `/api/list-summary/contract` 全量聚合 |
| `park/repair` | 类型分布饼图、各状态工单数量柱状图（附处理中平均进度、完成率指标） | 饼图 `/api/list-summary/repair` 全量聚合；柱状图与指标 `/api/repairs/stats` |
| `park/feedback` | 类型分布饼图、处理时效柱状图（按反馈类型分组的平均处理时长） | 饼图 `/api/list-summary/feedback` 全量聚合；柱状图 `/api/feedbacks/stats/process-time` |
| `park/admin` | 角色分布饼图、部门人员柱状图 | `/api/admins/stats/distribution` |

## 新增页面与聊天反馈

知识库页面仅 super 可见，提供文档管理、解析预览和后台索引状态。聊天参考资料来自后端 `sources` 事件，点击后请求当前授权范围内的原文预览；参考资料代表检索命中，不能视为每个回答结论都已被证实。

企业账号核验页面支持搜索、核验状态筛选、分页、核验/撤销依据填写与只读审计弹窗；property 无授权按钮。企业资料页显示身份核验状态，未核验账号仍可使用公开信息与本人服务。

SSE 建立前的 429 JSON 与流内超时 error 均在聊天页显示；前端不自动重试聊天，避免反复消耗请求额度。

## 列表与统计状态（2026-10-13）

新增 `useServerList`、`useListSummary` 和 `services/listSummary.ts`，双端业务列表统一服务端分页，处理筛选变化、旧响应、末页删除与统计失败。管理端统计为全量口径，企业端为当前账号可见记录口径。前端 `npm test` 已包含 6 项行为回归，详见 [分页与统计](14-server-pagination.md)。
