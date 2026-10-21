# 06 前端架构

模块路径：`medical-valley-web/`。Vue 3.5 + TypeScript + Vite 7，Composition API 风格。

## 工程配置

- **依赖**（`package.json`）：`vue ^3.5.29`、`vue-router ^5.0.3`、`pinia ^3.0.4`、`element-plus ^2.11.4`、`echarts ^6.0.0` + `vue-echarts ^8.0.1`、`markdown-it ^15`（AI 回复 Markdown 渲染，配套 dev 依赖 `@types/markdown-it`）。Node 要求 `^20.19.0 || >=22.12.0`。**无 axios**，HTTP 基于原生 `fetch` 封装。
- **脚本**：`dev`（vite）、`build`（先 `vue-tsc` 类型检查再构建）、`preview`、`lint`/`lint:check`（只读 oxlint + eslint）、`lint:fix`（显式自动修复）、`format`。
- **`vite.config.ts`**：别名 `@` → `./src`；Rollup 将 `echarts` 与 `zrender` 拆到独立 vendor chunk，以隔离缓存；图表路由仍通过 `src/router/routes.ts` 动态导入，非图表路由不会请求这些块。拆分降低单块原始体积，不代表降低图表页首访总传输量；**未配置 `server.proxy`**，后端地址通过环境变量 `VITE_API_BASE_URL` 注入（默认 `http://localhost:8080`），前端直接跨域请求后端。
- **TS 配置**：`tsconfig.app.json` 继承 `@vue/tsconfig/tsconfig.dom.json`，开启 `noUncheckedIndexedAccess`。

## 入口与布局

- `src/main.ts`：全局注册 Element Plus 图标 → Pinia → Element Plus → Router → 启动时 `loadAllDicts()` 预加载字典 → mount；字典请求失败被显式处理，不阻止页面挂载。
- `src/App.vue`：`<RouterView />`、字典加载失败提示及“重新加载”入口、全局样式（`min-width: 1024px`）。重试期间按钮显示加载状态，成功后提示消失。

两套布局（`src/layouts/`），均内置明暗双主题 CSS 变量体系（`data-theme` 切换）：

| 布局 | 用途 | 结构 |
|------|------|------|
| `layouts/park/index.vue` | 园区管理端 | `ParkSidebar`（可折叠、按角色过滤菜单）+ `ParkHeader`（标题/主题/通知/用户下拉 + **「✦ 园区助手」蓝底文字按钮**，位于日期左侧）+ `<router-view>`（page 过渡动画）+ `ChatWidget`（`v-model:open`，`scope="park"`），主题存 `park-theme`；≥1440px 时面板经 `.ai-dock` 列容器作为页面右侧单独一列推挤主内容，<1440px 降级为盖在页面上的抽屉 |
| `layouts/settlement/index.vue` | 企业端 | 内联侧边栏（菜单硬编码三组：常用功能/入驻业务/园区服务，**全为路由项**——原无 path 的「园区助手」开关项已移除，助手入口收口为首页内嵌对话 + 其他页顶栏按钮；Fold/Expand 折叠入口位于顶部品牌区右侧，折叠态图标位于 logo 下，账号区只显示用户信息与退出登录；`isCollapsed` 为手动折叠与窄屏媒体查询（`(max-width: 1100px)`）的或运算——窄屏强制图标栏、手动折叠仅宽屏生效）+ 顶栏（`route.meta.title` 页面标题 + 「✦ 园区助手」按钮，<768px 按钮只显示 ✦ 图标；**首页 `/settlement/portal` 为单头**：标题旁并入问候语、右侧显示日期、隐藏助手按钮——对话已内嵌；两种页面均提供主题切换按钮）+ `ChatWidget`（`v-model:open`，`scope="settlement"`），主题存 `settlement-theme`；推挤列/抽屉规则与园区端一致，<768px 面板全屏。**首页路由下布局不再渲染该 docked 助手面板**（`v-if="!isPortalHome"`，离开首页时若抽屉打开则关闭），内嵌面板与顶栏打开的抽屉/推挤列经 `useAiChat` 共享同一份对话状态，切换不丢失 |

两端通过 `src/composables/useTheme.ts` 共用主题状态和切换逻辑，分别传入 `park-theme`、`settlement-theme`，偏好互不覆盖。浅色/深色主题变量集中定义在 `src/styles/theme-tokens.css`，由 `main.ts` 全局加载；`ThemeToggleButton.vue` 是共享入口：首页与子页面均可在企业端顶栏切换主题。初始化优先读取有效存储值，否则读取一次系统偏好并保存解析结果；用户点击时，支持 View Transition 的浏览器从按钮中心以圆形揭示新主题，回调同步设置 `<html>` 的 `dark` 类和 `data-theme`。不支持该 API 或启用减少动态效果时直接切换；初始化不播放动画。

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
| `/settlement/portal` | `settlement-portal` | 工作台（园区助手闭环）：左主区内嵌园区助手对话（`ChatWidget` inline 模式），右栏待办提醒（申请审核中/申请被驳回含「让助手帮我重新申请」/合同即将到期/反馈新回复，派生自现有 list-summary/apply-list/notices 接口）、快捷操作与最新公告 |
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

- 每次导航由 `useAuthStore.initAuth()` 恢复园区会话，并由 `useSettlementAuthStore.initAuth()` 同步企业端会话；
- `/settlement/**`（除 login/register）要求存在 `settlement-token`，否则跳 `/settlement/login`；
- `/park/**`（除 `/park/login`）要求 `authStore.isLoggedIn`（即 `park-token`），否则跳 `/park/login`；
- 登录校验之外，对声明了 `meta.roles` 的路由再做**角色校验**，无权限时重定向回 `/park/dashboard`。注意：角色信息存于 localStorage，可被篡改绕过前端校验，接口层仍需后端 403 兜底（详见 [05-安全与权限](./05-security-and-permissions.md)）。

## 状态管理（`src/stores/`）

认证状态由两个 Pinia setup store 分别管理，避免两个认证域共享状态：

- `stores/auth.ts`（`useAuthStore`）服务园区管理端，管理 `token`、`userInfo` 和 `login/logout/initAuth`；
- `stores/settlementAuth.ts`（`useSettlementAuthStore`）服务企业端，管理 token、账号和企业名，以及 `login/register/logout/initAuth`；
- 持久化不使用 Pinia 插件。园区会话由 `services/auth.ts` 管理，企业会话由 `utils/settlementAuth.ts` 统一读写 `settlement-*` 键；
- 企业端路由每次导航同步本地会话；store 监听跨标签认证存储变化，撤销时跳转登录，账号切换时重载受保护页面以丢弃旧账号缓存。
- 企业端通用请求、SSE 聊天和材料下载的 401 共用失效处理，核对原请求 Token 后只清理企业会话，不触碰园区认证。

## API 层

### 请求封装（`src/api/http.ts`）

- `request<T>(path, options)`：拼接 `baseUrl`（`import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'`）；自动带 `Content-Type: application/json` 与 `Authorization: Bearer <park-token>`；支持 `showLoading`（计数式加载提示）、`retry`/`retryDelay`（递增延迟重试，401 不重试）。
- HTTP 非 2xx 时解析响应体 `message`；401 时按请求 token 所属系统清理对应存储，并仅在当前认证域跳转到对应登录页。
- `requestData<T>`：解包 `ApiEnvelope<T>`（`{success, message, data}`），`success=false` 时 ElMessage 报错并抛 `ApiError`。
- 企业端登录和注册使用 `skipAuth`，不发送已有 token；匿名认证请求的 401 不会撤销当前持久会话。
- 企业端接口通过 `tokenKey: 'settlement-token'` 注入企业端 token；原件下载和 SSE 流式请求需直接构造 `Authorization` 头，token 从 `utils/settlementAuth.ts` 读取，401 委托同一会话失效处理。

### 业务服务层（`src/services/`）

| 模块 | 主要方法 → 接口 |
|------|----------------|
| `auth.ts` | `loginWithPassword` → `POST /api/auth/login`；`logoutSession` → `POST /api/auth/logout`；localStorage 会话管理 |
| `settlement.ts` | 企业端 `settlementLogin` / `settlementRegister` / `settlementLogout`，以及企业业务接口 |
| `dashboard.ts` | `getDashboardOverview` / `getDashboardChartData` → `/api/dashboard/*` |
| `enterprise.ts` | `getEnterpriseList`（keyword/status/page/pageSize）、`createEnterprise`、`updateEnterprise`、`deleteEnterprise` → `/api/enterprises` |
| `space.ts` | `getSpaceList`、增删改 → `/api/spaces` |
| `apply.ts` | `getApplyList`、增删改 → `/api/applies`；申请材料 `listApplyMaterialsAdmin` / 下载 URL `buildApplyMaterialDownloadUrl` → `/api/applies/{id}/materials*` |
| `contract.ts` | `getContractList`（keyword/status/type）、增删改 → `/api/contracts` |
| `parking.ts` | `getParkingList`、`getParkingDetail`、增删改 → `/api/parkings` |
| `repair.ts` | `getRepairList`、增删改 → `/api/repairs` |
| `notice.ts` | `getNoticeList(range)`、增删改 → `/api/notices` |
| `feedback.ts` | `getFeedbackList`、增删改（id 为 string） → `/api/feedbacks` |
| `admin.ts` | `getAdminList`、增删改 → `/api/admins` |
| `dict.ts` | `getAllDicts` / `getDictsByType` → `/api/dicts*`；`loadAllDicts`（模块级 shallowRef 缓存、并发请求去重，失败后可重试）、`dictLoading` / `dictError`（加载状态）、`getDictLabel` / `getDictOptions`（同步读取响应式缓存） |
| `settlement.ts` | 企业端全部接口：`settlementLogin` / `settlementRegister` / `getSettlementApplyList` / `submitSettlementApply` / `getSettlementContractList` / `getSettlementRepairList` / `submitSettlementRepair` / `getSettlementFeedbackList` / `submitSettlementFeedback` / `getSettlementProfile` / `updateSettlementProfile` / `changeSettlementPassword` / `getSettlementNoticeList`；申请材料 `uploadApplyMaterial` / `listApplyMaterials` → `/api/settlement/apply/{applyId}/materials*` |
| `knowledge.ts` | 知识文档上传、预览、发布、停用、下载、索引状态与来源预览 |
| `enterpriseVerification.ts` | 企业账号分页查询、目标企业检索、核验、撤销与审计查询 |
| `ai.ts` | 模型配置 CRUD + 启停 + 连通性测试 → `/api/ai/config*`（仅 super，enable/disable 为 POST）；`streamChat(message, sessionId, callbacks, scope, signal)` → `POST /api/ai/chat`（park）/ `POST /api/settlement/ai/chat`（settlement），fetch + ReadableStream 自解析 SSE（不用 EventSource，因需 `Authorization` 头），处理 data 粘包/跨 chunk 半行/心跳注释行，回调 `onDelta`/`onDone`/`onError`/`onConfirm`/`onSources`（confirm 事件带 `action` + `payload`，如 `repair:create` 报修起草、`apply:create` 入驻申请草稿，后者七字段全可选 string），支持 `AbortSignal` 中途停止 |

业务实体类型（`EnterpriseItem`、`SpaceItem`、`ContractItem` 等）就近定义在各 service 文件内并导出。

字典依赖的选项必须在 `computed` 中派生，禁止在页面 setup 时一次性复制空缓存。企业端报修/反馈、管理端企业/报修/反馈以及合同 composable 均采用此方式；标签查询在模板或 computed 中读取缓存，字典迟到后会更新，无需刷新或重新进入页面。`dict-display.test.mjs` 执行这些页面的实际选项声明，验证慢响应、标签响应式更新、并发去重及失败后重试。

## 类型定义（`src/types/`）

仅 `types/auth.ts`：`UserInfo`、`AuthSession`、`LoginPayload`。其余类型分散在 services 中。

## 公共组件与组合式函数

### 页面样式与信息层级

企业账号、助手设置、助手资料、管理端公告和搜索按需导入 `src/styles/park-management.css`，复用 `.park-management-page` 单一主面板。外层统一 14px 内边距和主题背景/边框，页头使用 16px 标题、一条分隔线及普通文字计数；筛选、说明和列表不各自套卡片。窄内容区允许工具栏换行，宽表格保留自身横向滚动。

助手资料的更新检索和上传资料集中在页头，检索状态与发布范围说明放在表格上方，保留各状态提示。助手设置空列表显示添加配置入口，非空表格保留滚动；企业账号保留核验说明、筛选、操作和分页。公告的全量统计显示为轻量摘要，统计仍独立于列表筛选；公告记录采用分隔线列表，保留发布状态、时间、操作权限和分页。搜索保留企业/合同/报修/公告分组，分组不再独立套卡片。

企业资料保留企业身份摘要，联系方式和密码改为面板内横向切换，表单与校验不变。合同页对齐 16px 页头标题、34px 按钮、8px 模块间距，保留统计与图表分区。企业、管理员列表保留与旁侧图表平齐的高度，去掉容器灰底；只有加载结束、无错误且无记录时显示空状态，错误仍走原提示。

管理端登录保留品牌双栏，企业登录和注册保留居中表单；公共视觉规格统一为 44px 输入/提交控件、10px 控件圆角、16px 表单卡片圆角及蓝色主按钮，企业入口补齐园区品牌文字。登录页沿用浅色入口设计；本轮不新增登录主题切换，不改变认证、权限、API 或数据操作。首页、审批看板、场地视图仍按业务需要保留多区域结构。

### `src/components/common/`（统一导出）

- `StatCard.vue`：统计卡片（趋势、渐变配色、loading，数字变化 `requestAnimationFrame` 缓动动画）
- `ChartCard.vue`：图表容器卡片（标题 + 副标题 + actions 插槽 + loading 遮罩）
- `DetailDialog.vue`：通用详情对话框（label/value 列表，报修/公告/反馈/管理员四页「查看」共用）。`utils/exportCsv.ts`：`exportCsv`（带 BOM UTF-8 CSV 下载）+ `fetchAllPages`（按筛选条件循环拉全量，每页 500），管理端 8 个列表页与仪表盘「导出」共用。

### `src/components/layout/`

- `ParkSidebar.vue`：管理端侧边栏，菜单按 `authStore.userInfo.role` 过滤（四组：总览/园区管理/运营服务/系统管理，系统管理组含「管理员管理」「AI 设置」「知识库管理」，均 `roles: ['super']`）
- `ParkHeader.vue`：管理端头部（全局搜索【回车跳 `/park/search` 结果页，⌘K/Ctrl+K 聚焦】、通知下拉【调 `/api/notices?range=week`，为空时回退最新 5 条已发布公告；「查看全部通知」跳 `/park/notice`】、「新建」下拉【带 `create=1` 跳转目标页自动弹新建对话框】、「✦ 园区助手」按钮、用户下拉、主题切换）
- `views/park/search/index.vue`：全局搜索结果页（`/park/search?q=`），并行查企业/合同/报修接口（`keyword` 参数）与公告（接口无 keyword，前端按标题/内容过滤），按模块分组展示前 5 条与总数；单组 403/异常显示"暂不可用"，不影响其他组。

### `src/components/ai/`

- `ChatWidget.vue`：园区助手聊天面板（两套布局各挂一个，`scope` prop 区分 park/settlement，开关由布局通过 `v-model:open` 控制——park 端入口在 `ParkHeader` 顶栏「✦ 园区助手」按钮，settlement 端入口在顶栏按钮与侧边栏「服务支持 → 园区助手」）。标题「✦ 园区助手」，右上角关闭按钮，再点一次入口按钮也能收起。面板宽 480px，两种展开方式由布局按视口宽度（`useMediaQuery('(min-width: 1440px)')`）经 `docked` prop 切换：宽屏作为布局右侧列（静态占位、推挤主内容，宽度动画在布局 `.ai-dock` 容器上），窄屏为右侧滑出抽屉 + 半透明遮罩（点遮罩收起，<768px 全屏）；另有 **`inline` 模式**（2026-10-14 新增，供企业端工作台左主区内嵌：静态嵌入页面容器、无开关/遮罩/关闭按钮、忽略 `open` 恒显示；企业端 inline 增加可收窄或隐藏的会话列表，docked/抽屉模式头部不变）。空状态显示「可以问我园区数据、政策和报修」+ 3 个按 scope 区分的示例问题按钮（点击直接发送）；消息气泡（用户蓝底白字靠右、AI 浅灰底靠左），仅带参考资料时气泡下方小字显示来源（点击可预览原文）；AI 回复用 `markdown-it`（`html: false` 防 XSS）渲染；SSE 流式追加（打字机光标 + 自动滚底）、Enter 发送 / Shift+Enter 换行、发送中可 `AbortController` 停止、sessionId 按账号在共享状态中保存并落库；企业端可在列表中开启新对话并恢复历史。**报修确认卡片**（仅 settlement 端）：白底卡片（暗色主题回落 `--bg-card`），缺失字段橙色标注「待补充」；收到持久化的 `confirm` 事件（`repair:create`）后暂存，流结束（done）后追加卡片展示类型（`getDictLabel('repair_type', code)` 转中文）/内容/位置/联系人/电话；「确认提交」走 `submitSettlementRepair`（成功后卡片显示工单号并追加 system 消息，失败保持可重试），「取消」置灰，两操作均为一次性。**入驻申请草稿卡片**（仅 settlement 端，2026-10-14 新增）：收到持久化 `confirm` 事件（`apply:create`）后追加可编辑卡片，七字段（企业名称/联系人/联系电话/行业/规模/地址/申请说明）均可改、缺失字段可补（行业/规模选项取自 `applyOptions` 常量），办理任务及材料通过后端保存，确认后整体提交并显示申请编号。
- `ApplyDraftCard.vue`：承接入驻申请卡片的字段编辑、材料选择/校验、草稿操作和确认删除；共享对话状态由 `useAiChat.ts` 管理，草稿和材料流程由 `useAiApplyTask.ts` 管理。

### `src/composables/`

- `useTheme.ts`：按传入的存储键创建独立主题状态，统一初始化、持久化和用户切换；切换时同步更新 `<html>` 的 `dark` 类与 `data-theme`，并在支持时播放按钮中心向外扩散的 View Transition。初始化和减少动态效果/不支持 API 时直接应用。
- `useAiChat.ts`：园区助手对话状态（消息、会话、流式发送和报修确认），按 scope（park/settlement）在**模块级共享**——布局的抽屉/推挤列与工作台内嵌面板消费同一份状态，切换展示形态或跨页面跳转时消息与卡片状态不丢失。
- `useAiApplyTask.ts`：承接企业端办理草稿、材料和提交流程；依赖 `useAiChat` 提供的共享状态与身份校验回调，避免把办理生命周期与会话/SSE 生命周期混在同一 composable。
- `aiChatTypes.ts`：集中定义聊天消息、确认卡片和按端共享状态类型；供聊天和办理流程共用。
- `useRepairChartOptions.ts`：园区报修页的 ECharts 主题、统计数据映射和图表配置；报修视图保留工单列表、筛选、导出和操作流程。
- `useContractManagement.ts`：合同列表筛选、统计/提醒加载、表单校验和 CRUD/导出流程；合同视图保留图表选项与页面模板。
- `useEcharts.ts`：只注册共享的 CanvasRenderer、Grid、Tooltip、Legend，并用 `MutationObserver` 监听 `data-theme` 返回响应式 `isDark`；各页面再通过 `registerDashboardCharts`、`registerContractCharts` 或 `registerBarPieCharts` 注册本页使用的图表类型。
- `usePermission.ts`：操作级权限控制（`hasPermission` / `isSuperAdmin` 等），详见 [05-安全与权限](./05-security-and-permissions.md)。

### `src/components/common/`

- `ThemeToggleButton.vue`：园区端和企业端共用的主题按钮，发出自身中心的视口坐标，供 `useTheme` 设置圆形转场起点。

### `src/constants/`

- `applyOptions.ts`：入驻申请行业（8 项）与规模（4 档）选项常量，企业端申请页表单与园区助手申请草稿卡片共用，保持同一口径（与后端 `ApplyTools` 校验的选项一致）。

## 图表（ECharts）

通过 `vue-echarts` 的 `<v-chart>` 展示，共 6 个页面使用（全部在管理端）。路由组件采用动态导入；进入图表页后加载公共渲染组件与该页面依赖的图表注册模块：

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

新增 `useServerList`、`useListSummary` 和 `services/listSummary.ts`，双端业务列表统一服务端分页，处理筛选变化、旧响应、末页删除与统计失败。管理端统计为全量口径，企业端为当前账号可见记录口径。2026-10-13 的分页专项前端回归为 8 项，见 [分页与统计](14-server-pagination.md)；前端测试总数以当前运行结果为准。

## 界面文案统一（2026-10-14）

菜单、路由顶部标题、页面与快捷入口按 [界面文案约定](17-interface-copy.md) 统一。园区端“园区概况、园区企业、园区场地、企业合同、报修处理、园区公告、企业账号、管理账号、助手设置、助手资料”与企业端“企业首页、设施报修、园区公告”采用明确的业务名称；企业端路由补充 `meta.title`，权限和路径不变。

字典选项和标签查询在 `services/dict.ts` 统一显示旧库分类/状态用词，不改变缓存或代码。帮助页不再承诺示例处理时限和未实现的审批阶段。技术配置保留 API Key、接口地址、对话模型和向量模型，附简短解释。

## 助手配置连接流程（2026-10-14）

配置弹窗改为与卡片主题一致的顶部标签、紧凑输入框和固定底部操作区，内容过高时在正文滚动。服务商以同一下拉选择，常用项为 DeepSeek、阿里云百炼、硅基流动及自定义服务；服务商只是前端填写辅助，不持久化新字段、不提供专属流程。已知基础地址可预填，全部地址均可改为中转；百炼根据区域与空间填写实际地址。

填写地址和密钥后，失焦或展开模型下拉读取 `/api/ai/config/models`，还可主动刷新。对话模型支持搜索和手动输入，只有服务明确声明的对话模型可自动选首项；未声明能力的模型由用户选择。向量模型默认折叠、可选，保留已存值，不自动拿对话模型作为向量模型。

`useModelCatalog` 用请求序号隔离地址/密钥变化和关闭后的旧结果与错误。编辑保留原密钥，不把打码值当新密钥；地址变更要求新密钥。保存、启停、连接测试及权限保持现有契约。连接测试仍会调用模型，开发只用 mock/stub。

## 共享弹窗主题（2026-10-14）

两端表单、上传、详情和预览弹窗，以及确认/审批输入框和申请详情抽屉统一使用 `styles/element-theme.css` 的共享规则。22 处 `el-dialog` 均居中、传送到 body；保留各业务宽度、提交回调和关闭策略，表单采用顶部标签。长内容在正文滚动，标题与底部操作保留。清单和维护规则见 [弹窗样式约定](18-dialog-theme.md)。

## 企业工作台与入驻申请闭环（2026-10-14）

企业首页 `/settlement/portal` 重构为园区助手工作台（首期入驻申请闭环）：左主区内嵌园区助手对话（`ChatWidget` 新增 `inline` 模式），右栏待办提醒（申请审核中、申请被驳回含驳回原因摘要与「让助手帮我重新申请」、合同即将到期、反馈新回复，全部派生自现有 list-summary/apply-list/notices 接口，无新后端；合同/反馈类待办 2026-10-15 起在「去处理」旁增「问助手」预设问题直达对话——见下节）、快捷操作与最新公告；对话状态抽到 `useAiChat`（模块级按 scope 共享），首页路由下布局层不再渲染 docked 助手面板，内嵌面板与顶栏打开的抽屉/推挤列共享同一份对话，切换不丢消息与卡片。管理端 `views/park/apply/index.vue` 申请详情追加补充材料列表与下载（`listApplyMaterialsAdmin` / `downloadApplyMaterialAdmin`（下载经认证请求封装；旧buildApplyMaterialDownloadUrl描述为历史接口），无材料不渲染该区、加载失败行内提示不阻塞详情）。后端契约与材料接口见 [API 接口](03-api-reference.md)，表结构见 [数据库设计](04-database-design.md)。

## 企业端混合工作台精修（2026-10-15）

- **助手入口收口**：侧边栏菜单移除原无 path 的「园区助手」开关项，菜单三组（常用功能/入驻业务/园区服务）全为路由项，`goPage` 恢复纯路由跳转（path 必填）；助手入口 = 首页内嵌对话 + 其他页顶栏按钮，对话状态 `useAiChat` 按端共享，两种入口互不丢失。
- **全端单头约定**：settlement 各业务页（apply/contract/repair/feedback/notice）页内 `apply-header` 删除 h1（标题由顶栏 `route.meta.title` 提供），改为无边框 slim 工具行（副标题左 + 操作按钮右）；profile 页删除 `profile-header` 空壳，hero 卡直接接上。首页 `/settlement/portal` 顶栏为单头：标题旁并入问候语、右侧日期、隐藏园区助手按钮（对话已内嵌）。
- **侧栏折叠入口位置**：Fold/Expand 图标放在顶部品牌区右侧，折叠态放到 logo 下方；底部仅保留企业账号和退出登录。`narrow = useMediaQuery('(max-width: 1100px)')`，实际折叠态 `isCollapsed` 为手动折叠与 narrow 的或运算——窄屏强制图标栏、手动折叠仅宽屏生效。
- **ChatWidget inline 头部精简**：去下边框、padding 收紧，保留「✦ 园区助手」标识；企业端增加对话列表显隐入口，管理端 docked/抽屉模式保留「新建对话」入口。
- **待办「问助手」联动**：合同即将到期、反馈有新回复两类待办在「去处理」旁增「问助手」文字链，点击向共享对话发送该事项的预设问题（如「我的合同什么时候到期？」）；申请被驳回项的「让助手帮我重新申请」保持原有联动。


### 企业助手持续办理任务（2026-10-15）

`useAiApplyTask` 的企业端草稿接入 `/api/settlement/apply/tasks`：挂载时恢复最近任务；支持显式保存、保存状态提示、材料分类与预上传/删除/原件下载。上传或发送下一轮对话前先保存当前字段。用户勾选核对确认后，后端在事务内提交申请和材料；任何保存冲突阻断后续写入并显示重新加载入口。当前刷新可恢复已保存业务任务，并通过持久会话接口恢复已落库聊天文本及卡片事件；未保存字段和未落库片段不恢复。重置聊天消息不会删除办理任务。

模块状态以 scope 和当前会话令牌区分，迟到响应不能进入另一账号状态。任务操作串行且禁用编辑；卡片字段改动撤销核对勾选。前端不存储附件二进制或敏感身份材料到 localStorage。

首页右栏优先展示当前办理任务：字段缺项、按用户选择类别统计的材料清单、正式申请状态、审核备注和下一步；提交后刷新统计与申请列表，重复加载保留请求序号防竞态。保留原快捷操作与传统业务入口。点击“开始办理”无需模型可用；聊天问答依然需要启用模型或明确配置 mock。

文本 PDF 本地提取，识别企业名称仅作为可点击采用的建议；图片、扫描件及解析失败显示“需人工核对”。材料分类是用户申报，不代表已验证材料内容或完整性。


#### 新建对话与删除草稿（2026-10-15）

管理端助手右上角采用 Plus 图标与“新建对话”文字；企业端 inline 用持久会话列表切换和新开对话，旧会话保留，可恢复聊天文本及 Agent 生成的入驻/报修卡片。列表默认约 208px，可收窄为 48px，也可完全隐藏；头部按钮可重新显示。未提交草稿单独显示“删除草稿”；弹窗说明草稿及附件永久移除，选择“保留草稿”不发送删除请求。用户确认后调用带 expectedRevision 的删除接口；成功移除卡片并刷新待办，失败保留草稿与错误提示。生成回复和任务操作期间禁用删除，已提交卡片不显示删除入口；后端独立检查状态和归属。


#### 新建对话显示空态与继续办理（2026-10-15 修正）

办理任务 `activeApply` 在 useAiChat 的共享状态中独立于当前聊天；历史入驻卡片通过会话事件恢复并读取其账号名下的任务。管理端“新建对话”会清空当前消息；企业端“新对话”会创建新的会话 UUID、显示欢迎语与示例，同时保留旧对话和账号下的任务/附件。对话第一次发消息后才写入后端列表，未发送的空会话不持久化。历史卡片未关联办理草稿时可从卡片恢复为任务。

切换会话或新建对话都会递增 generation、撤销当前控制器并立即释放前端发送状态。所有 SSE 回调、catch、finally 必须同时匹配当前 generation、控制器和账号，过期来源/片段/错误/confirm/done 不得更新新对话；旧 finally 不能结束新流。待确认数据为每轮局部变量；入驻任务创建后通过持久事件 ID 关联回原会话，报修卡片沿用事件 ID 作为幂等 requestId。

刷新页面从后端读取当前账号最近 50 条会话，默认恢复最近一条，并读取对应文本和结构化卡片；办理任务及附件仍从任务接口按账号权限恢复。刷新不恢复未保存字段编辑或本地附件选择。

#### 企业助手对话工作区与 Agent 动态卡片（2026-10-15）

企业端首页保留传统后台导航、一个对话工作区和右侧业务面板，并在工作区内加入窄型对话列表；用户可收窄或隐藏列表，在多个持续对话间切换，也可从列表开启新会话。用户从首页示例问题、当前任务空态或驳回事项发起入驻时，入口把请求交给助手；仅收到模型 `apply:create` 确认事件后才创建并插入申请卡片。入驻卡片通过事件 ID 关联账号名下持久任务，报修卡片保存提交状态；切换对话会恢复文字和结构化卡片，草稿/材料/正式提交仍由既有业务任务接口管理。

工作台内嵌助手提供「专注对话」全屏视图；该视图复用同一个 `ChatWidget` 实例，顶部「返回企业工作台」退出后回到首页原布局，对话消息和办理任务均保留。

视觉上，内嵌助手与工作台面板共用卡片表面色；对话列表保持同底，选中项使用浅色强调。当前办理卡片在栏宽充足时将事项信息与主操作并排，窄栏则上下排列，避免单按钮卡片占满横向空间。

#### 企业工作台数据加载（2026-10-17）

`useSettlementPortalData` 管理待办统计、申请列表和公告列表。五个接口并行请求、分别更新成功结果；某一接口失败时保留该区域先前数据并提示失败区域，其余成功区域仍更新。请求序号阻止较早的响应覆盖较新的工作台数据。


## 完整布局回归（2026-10-20）

管理顶栏依据主列容器宽度收缩次要信息；企业/反馈/管理账号双列和筛选允许随助手推挤收缩与换行。资料、模型配置和企业账号列表显示持续错误与重新加载入口，失败时不显示成功空态。资料/配置复用 `useServerList` 的请求序号保护。通过 `npm run review:ui` 可运行实际 App + 内存 HTTP mock，复现尺寸、主题、角色及异常场景，详见 [完整布局与 mock 交互验收](19-ui-acceptance.md)。


## 草稿材料状态与原件下载（2026-10-20）

任务同步成功的服务器状态时清理临时材料错误，避免已提交卡片仍显示此前选错文件的提示；失败请求不预先清空本地编辑。管理端申请详情通过services/apply的downloadApplyMaterialAdmin及api/http的downloadParkFile下载原件，Token只在请求头，复用迟到401会话保护；按钮防重复，失败行内提示。实际专项验收见[入驻草稿与材料](16-business-acceptance.md#2026-10-20-入驻草稿与材料专项验收)。

2026-10-20 累计改动复核：管理端申请详情材料列表按请求序号接收结果，切换申请后的旧成功、错误及finally不得覆盖当前材料或加载状态；原件下载仍由服务端校验申请与材料关系。回归执行实际SFC setup并控制两个请求的完成顺序。


## 当前共享边界（2026-10-21核对）

- `api/http.ts`的API根地址由Vite构建时确定；缺省本地8080，显式空字符串表示同源。公开接口skipAuth不会携带Token；迟到401/企业停用403只清理匹配的请求身份。
- `useServerList`维护当前页；`useListSummary`维护资源全量统计。调用方安排首次reload和变更后的刷新；请求序号使旧响应失效，不取消网络请求，也不能替代服务端授权。统计失败保留原值，界面须结合error说明数据可能过时。
- `RepairHistoryDialog`在双端复用，使用工单ID、scope和会话快照保护回调；展示最近100条、倒序revision轨迹。未知时间显示未记录，直接完成不伪造首次处理。处理统计还需刷新独立的真实时效接口，409后不能只更新列表。
- `VITE_API_BASE_URL`、角色菜单和本地Token都不是服务端安全边界；实际权限、归属及数据源必须分别核对。当前真实模型及目标部署验收仍未完成。
