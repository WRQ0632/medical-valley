# 03 API 接口文档

统一约定：

- 基础地址：`http://localhost:8080`
- 响应体：`ApiResponse<T>` = `{ success: boolean, message: string, data: T }`
- 认证：除公开接口外均需请求头 `Authorization: Bearer {token}`
  - 管理端 Token 前缀 `park-`，企业端 Token 前缀 `settlement-`
- 权限列：`@RequirePermission` 注解值（格式 `{资源}:{操作}`），详见 [05-安全与权限](./05-security-and-permissions.md)
- 分页：所有列表接口均为服务端真分页（`LIMIT/OFFSET` + 独立 `COUNT`），统一返回 `PageResponse<T>` = `{ total, page, pageSize, totalPages, records }`；除企业列表（默认 `page=1, pageSize=10`）外，各列表默认 `page=1, pageSize=500`（对齐前端全量展示现状），显式传 `page`/`pageSize` 即按页取数

## 公开接口（无需认证）

### 健康检查 `HealthController`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/health` | 聚合健康检查：返回 `status`（up/degraded）、`db`（up/down，`SELECT 1` 探测）、`ai`（enabled/mock/disabled）、`knowledgeIndex`（state/message）；任何组件异常降级为 degraded 而非 500，不泄露敏感信息 |

### 字典 `DictController`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/dicts` | 全部字典，按 type 分组返回 `Map<String, List<DictItem>>` |
| GET | `/api/dicts/{type}` | 按类型查询字典项 |

### 管理员认证 `AuthController`

| 方法 | 路径 | 说明 | 认证 |
|------|------|------|------|
| POST | `/api/auth/login` | 管理员登录（账号+密码 → token），**无需认证** | — |
| GET | `/api/auth/me` | 当前登录管理员信息 | 需认证 |
| POST | `/api/auth/logout` | 登出，销毁会话 | 需认证 |

## 园区管理端

### 企业管理 `EnterpriseController` — `/api/enterprises`

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| GET | `/api/enterprises?keyword&status&page&pageSize` | 分页列表（默认 page=1, pageSize=10） | `enterprise:view` |
| GET | `/api/enterprises/stats/distribution` | 企业分布统计（行业分布 + 规模分布 + 状态分布，全量聚合供企业页图表与统计卡片使用，返回 `{ industries: [{industry, count}], scales: [{scale, count}], statuses: [{status, count}] }`） | `enterprise:view` |
| GET | `/api/enterprises/{id}` | 详情 | `enterprise:view` |
| POST | `/api/enterprises` | 创建 | `enterprise:create` |
| PUT | `/api/enterprises/{id}` | 更新 | `enterprise:update` |
| DELETE | `/api/enterprises/{id}` | 删除（有关联合同/场地/车位时拒绝） | `enterprise:delete` |

### 场地管理 `SpaceController` — `/api/spaces`

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| GET | `/api/spaces?building&keyword&page&pageSize` | 分页列表（按楼栋/关键字筛选） | `space:view` |
| GET | `/api/spaces/{id}` | 详情 | `space:view` |
| POST | `/api/spaces` | 创建（`reserved`/`in-use` 状态必须关联企业） | `space:create` |
| PUT | `/api/spaces/{id}` | 更新 | `space:update` |
| DELETE | `/api/spaces/{id}` | 删除 | `space:delete` |

### 入驻申请 `ApplyController` — `/api/applies`

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| GET | `/api/applies?status&page&pageSize` | 分页列表 | `apply:view` |
| GET | `/api/applies/{id}` | 详情 | `apply:view` |
| POST | `/api/applies` | 创建（自动生成 `applyNo`） | `apply:create` |
| PUT | `/api/applies/{id}` | 更新/审批（改 `status`、`reason`；置为 `approved` 时若企业未建档则自动创建 `mv_enterprise` 档案，并回写申请单与企业用户的 `enterprise_id`、激活企业用户） | `apply:update` |
| DELETE | `/api/applies/{id}` | 删除 | `apply:delete` |

### 合同管理 `ContractController` — `/api/contracts`

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| GET | `/api/contracts?keyword&status&type&page&pageSize` | 分页列表（按到期日升序） | `contract:view` |
| GET | `/api/contracts/amount-trend` | 合同金额月度趋势（近 12 个月按签订月份汇总金额，无数据月份补零，返回 `{ months, amounts }`，单位元） | `contract:view` |
| GET | `/api/contracts/{id}` | 详情 | `contract:view` |
| POST | `/api/contracts` | 创建（校验编号唯一、企业存在） | `contract:create` |
| PUT | `/api/contracts/{id}` | 更新 | `contract:update` |
| DELETE | `/api/contracts/{id}` | 删除 | `contract:delete` |

### 车位管理 `ParkingController` — `/api/parkings`

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| GET | `/api/parkings?area&keyword&page&pageSize` | 分页列表（按区域/编号/车牌/车主筛选） | `parking:view` |
| GET | `/api/parkings/{id}` | 详情 | `parking:view` |
| POST | `/api/parkings` | 创建 | `parking:create` |
| PUT | `/api/parkings/{id}` | 更新 | `parking:update` |
| DELETE | `/api/parkings/{id}` | 删除 | `parking:delete` |

注意：车位记录响应含 `enterpriseId`（无关联为 null），供编辑表单回填；更新接口中 `enterpriseId=null` 表示明确解除关联，编辑其他字段时必须回传当前值。场地（`/api/spaces`）与合同（`/api/contracts`）记录响应同样含 `enterpriseId`，前端编辑表单直接使用，不再按企业名称反查。

### 报修管理 `RepairController` — `/api/repairs`

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| GET | `/api/repairs?keyword&status&type&page&pageSize` | 分页工单列表 | `repair:view` |
| GET | `/api/repairs/stats` | 工单统计（各状态工单数、处理中平均进度、完成率；工单无完成时间字段，不提供完成时效） | `repair:view` |
| GET | `/api/repairs/{id}` | 工单详情 | `repair:view` |
| POST | `/api/repairs` | 创建（自动生成 `repairNo`；必须携带 UUID `requestId` 幂等键：同账号同 `requestId` 重试返回首个响应快照，内容不同返回 409） | `repair:create` |
| PUT | `/api/repairs/{id}` | 更新（派单/进度/状态流转；必须携带 `expectedRevision` 乐观锁，过期返回 409；`completed` 为终态不可回退） | `repair:update` 或 `repair:process` |
| DELETE | `/api/repairs/{id}` | 删除 | `repair:delete` |

### 公告管理 `NoticeController` — `/api/notices`

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| GET | `/api/notices?range&keyword&status&page&pageSize` | 分页列表（range: `week`/`month`/`older`；status 缺省仅返回已发布，`all` 返回全部状态含草稿/已下线，其余值精确过滤） | `notice:view` |
| GET | `/api/notices/{id}` | 详情 | `notice:view` |
| POST | `/api/notices` | 发布 | `notice:create` |
| PUT | `/api/notices/{id}` | 更新 | `notice:update` |
| DELETE | `/api/notices/{id}` | 删除 | `notice:delete` |

### 意见反馈 `FeedbackController` — `/api/feedbacks`

注意：反馈 ID 为 String 类型（`FB+日期+序号`）。

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| GET | `/api/feedbacks?keyword&status&type&page&pageSize` | 分页列表 | `feedback:view` |
| GET | `/api/feedbacks/stats/process-time` | 处理时效统计（全部平均处理时长 + 按类型分组平均处理时长，单位小时，返回 `{ averageProcessTime, byType }`） | `feedback:view` |
| GET | `/api/feedbacks/{id}` | 详情 | `feedback:view` |
| POST | `/api/feedbacks` | 创建（自动生成 FB 编号） | `feedback:create` |
| PUT | `/api/feedbacks/{id}` | 更新（处理状态/时长） | `feedback:update` |
| DELETE | `/api/feedbacks/{id}` | 删除 | `feedback:delete` |

### 管理员管理 `AdminController` — `/api/admins`

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| GET | `/api/admins?keyword&role&department&page&pageSize` | 分页列表 | `admin:view` |
| GET | `/api/admins/stats/distribution` | 管理员分布统计（角色分布 + 部门人员分布，全量聚合供管理员页图表使用，返回 `{ roles: [{role, count}], departments: [{department, count}] }`） | `admin:view` |
| GET | `/api/admins/{id}` | 详情 | `admin:view` |
| POST | `/api/admins` | 创建（密码 PBKDF2 加密入库） | `admin:create` |
| PUT | `/api/admins/{id}` | 更新（可选改密码） | `admin:update` |
| DELETE | `/api/admins/{id}` | 删除 | `admin:delete` |

### 仪表盘 `DashboardController` — `/api/dashboard`

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| GET | `/api/dashboard/overview` | 概览指标（企业数、场地/车位使用率、待处理报修/申请、临期合同、未读反馈） | `space:view` |
| GET | `/api/dashboard/chart-data` | 图表数据（近 6 月合同签订数量 `contractTrendData`、企业增长、报修类型分布、车位使用率） | `space:view` |

## 企业入驻端 `/api/settlement/**`

使用 `settlement-` 前缀 Token；除 auth 外均需登录。**不使用 `@RequirePermission`**，数据隔离按已核验企业 ID 与本人提交账号执行，无名称兜底；具体规则见 [企业隔离](11-enterprise-isolation.md)。各 list 接口均为服务端分页，返回 `PageResponse`，支持 `page`/`pageSize`（默认 1/500）。

### 企业认证 `SettlementAuthController` — `/api/settlement/auth`（拦截器放行）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/settlement/auth/register` | 注册（pending、未核验，不按企业名称关联；自动登录返回 token） |
| POST | `/api/settlement/auth/login` | 登录 |
| POST | `/api/settlement/auth/logout` | 登出 |
| GET | `/api/settlement/auth/me` | 当前企业用户信息 |

### 入驻申请 `SettlementApplyController` — `/api/settlement/apply`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/settlement/apply/list?page&pageSize` | 已核验企业或本人提交的申请记录分页（含审核 `reason` 字段，驳回原因对企业可见） |
| POST | `/api/settlement/apply/submit` | 提交入驻申请（复用 `ApplyService` 建单，申请日期取服务端当天，回写企业用户 `status`/`apply_id`） |

### 合同 `SettlementContractController` — `/api/settlement/contracts`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/settlement/contracts/list?page&pageSize` | 已核验企业合同分页列表（未核验无合同访问权限） |

### 报修 `SettlementRepairController` — `/api/settlement/repairs`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/settlement/repairs/list?page&pageSize` | 已核验企业报修及本人提交且未关联企业的报修分页 |
| POST | `/api/settlement/repairs/submit` | 提交报修（初始 `status=pending`、`progress=0`，写入提交账号 `owner_user_id` 与已核验企业 `enterprise_id`；必须携带 UUID `requestId` 幂等键：同账号同 `requestId` 重试返回首个响应快照，内容不同返回 409；禁用/删除账号返回 403） |

### 意见反馈 `SettlementFeedbackController` — `/api/settlement/feedbacks`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/settlement/feedbacks/list?page&pageSize` | 已核验企业反馈及本人提交且未关联企业的反馈分页 |
| POST | `/api/settlement/feedbacks/submit` | 提交反馈（复用 `FeedbackService` 建单，初始 `status=pending`，写入提交账号 `owner_user_id` 与已核验企业 `enterprise_id`） |

### 企业资料 `SettlementProfileController` — `/api/settlement/profile`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/settlement/profile` | 查询本企业资料（账号/企业名/联系人/电话/最后登录/核验状态） |
| PUT | `/api/settlement/profile` | 更新联系资料（仅联系人、电话；账号与企业名不可改） |
| PUT | `/api/settlement/profile/password` | 修改密码（校验原密码，新密码 PBKDF2 加密入库） |

### 公告 `SettlementNoticeController` — `/api/settlement/notices`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/settlement/notices/list?page&pageSize` | 已发布公告分页列表 |

## AI 能力（`ai/` 包，`app.ai.enabled` 总开关）

### AI 模型配置 `AiConfigController` — `/api/ai/config`（管理端，仅 super）

权限说明：`admin:*` 权限仅 super 角色持有，故以 `admin:view` 作为 super 专属门禁。apiKey 在列表/详情中一律打码回显（如 `sk-****1234`），只在新增/修改时写入（修改时传空或打码值表示保持原值）。

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/ai/config` | 配置列表（apiKey 打码） |
| GET | `/api/ai/config/{id}` | 配置详情（apiKey 打码） |
| POST | `/api/ai/config` | 新增（默认不启用；body：`{name, baseUrl, apiKey?, chatModel, embeddingModel?}`） |
| PUT | `/api/ai/config/{id}` | 修改（apiKey 传空或打码值保持原值） |
| DELETE | `/api/ai/config/{id}` | 删除 |
| POST | `/api/ai/config/{id}/enable` | 启用（同时禁用其他配置，保证唯一生效） |
| POST | `/api/ai/config/{id}/disable` | 禁用 |
| POST | `/api/ai/config/test` | 连通性测试：body `{id?, baseUrl, apiKey?, chatModel}`，实际发一次最小 chat 请求，返回 `{success, message, latencyMs}`；失败收敛为 `success=false` 而非 500 |

### AI 流式聊天（SSE）

管理端 `AiChatController`（园区运营助手，RAG 知识库；登录管理员即可，不加权限注解）与企业端 `SettlementAiChatController`（园区智能客服，RAG + 本企业数据工具：查我的申请/合同/工单）：

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/ai/chat` | 管理端流式聊天（`park-` token） |
| POST | `/api/settlement/ai/chat` | 企业端流式聊天（`settlement-` token） |

请求体：`{"sessionId": string|null, "message": string}`（`sessionId` 首轮传 null，多轮传上一轮 `done` 事件返回的 UUID；服务端按身份域和认证账号隔离历史）。

响应：`Content-Type: text/event-stream`，每条事件为 `data: {json}\n\n`，事件类型：

| 事件 | 格式 | 说明 |
|------|------|------|
| 流式正文 | `{"type":"delta","content":"文本片段"}` | 逐段/逐字推送 |
| 结束 | `{"type":"done","sessionId":"..."}` | sessionId 供后续多轮关联 |
| 失败 | `{"type":"error","message":"..."}` | 含「未配置模型，请先在 AI 设置中配置」等降级提示 |
| 参考资料 | `{"type":"sources","sources":[...]}` | 实际检索来源，含 kind/id/title/version/location/excerpt；mock 不检索 |
| 确认卡片 | `{"type":"confirm","action":"repair:create","payload":{...}}` | 对话式报修：AI 起草的待确认表单（仅企业端；工具执行时立即发射，前端在流结束后展示确认卡片） |

`confirm` 事件说明（第 2 步对话式报修）：

- `payload` 字段与企业端报修提交接口 `POST /api/settlement/repairs/submit` 请求体对齐：`{repairType, content, reporter, phone}`（`repairType` 为字典 `repair_type` 的 code：water/ac/fire/access）；另可能带展示用附加字段 `location`（submit 接口不消费）。
- 后端只起草不写库；用户在前端确认后，由前端调现有 `POST /api/settlement/repairs/submit` 完成提交。
- 字段缺失或类型不支持时工具不会生成 confirm，而是让模型向用户追问。

降级行为：未启用模型配置时返回 error 事件；`app.ai.mock=true`（或环境变量 `APP_AI_MOCK=true`）时无论有无配置都返回逐字 mock 流式回复，供无模型 Key 环境联调前端。每轮对话的 user 消息与 assistant 全文落库 `mv_ai_chat_record`。

## 参数校验

所有写操作请求体（`*UpsertRequest` record）使用 `jakarta.validation` 注解校验，包括 `@NotBlank` / `@NotNull` / `@Min` / `@Max` / `@Pattern("^1\\d{10}$")`（手机号）等；校验失败返回 400 及首个字段错误信息。

## 企业账号核验

| 方法 | 路径 | 权限与说明 |
|---|---|---|
| GET | `/api/enterprise-accounts` | `apply:view`；keyword、verified、page、pageSize |
| GET | `/api/enterprise-accounts/targets` | `apply:update`；搜索可授权企业 |
| POST | `/api/enterprise-accounts/{id}/verify` | `apply:update`；body `{enterpriseId, expectedRevision, evidence}` |
| POST | `/api/enterprise-accounts/{id}/revoke` | `apply:update`；body `{expectedRevision, evidence}` |
| GET | `/api/enterprise-accounts/{id}/audits` | `apply:view`；分页审计 |

`evidence` 必填、最多 1000 字符；申请审批通过使用申请请求的 `reason` 保存依据，最多 255 字符。操作人从服务端认证上下文取得。授权规则见 [核验管理](12-enterprise-verification.md)。

## 知识文档与来源

文档管理前缀 `/api/ai/knowledge/documents`，仅 super 可访问。

| 方法 | 路径（相对前缀） | 说明 |
|---|---|---|
| GET | 空路径 | page/pageSize 分页 |
| POST | 空路径 | multipart：file 原件；metadata 为 application/json，含 title/category/version/visibility（public/internal） |
| GET / PUT / DELETE | `/{id}` | 解析预览 / 更新元数据（回草稿） / 删除 |
| POST | `/{id}/publish`、`/{id}/disable` | 发布 / 停用 |
| GET | `/{id}/download` | 下载原文件 |
| GET | `/index-status` | 索引状态 |
| POST | `/reindex` | 安排后台索引重建，返回成功不等于已经重建完成 |

来源预览：管理端 `GET /api/ai/knowledge/sources/{kind}/{id}`；企业端 `GET /api/settlement/ai/knowledge/sources/{kind}/{id}`。服务端按当前身份和文档状态重新鉴权；来源 ID 从 `sources` 事件取得。

## 聊天拒绝与超时

双端聊天在 SSE 建立前按认证账号准入。默认 10 次/60 秒、每账号并发 1、进程并发 8；超限 HTTP 429，响应为 `{success:false,message:...}` 并带 `Retry-After` 秒数。不要将此响应作为 SSE 解析或立即自动重试。请求建立后默认 300000 毫秒截止，连接可写时推送 error 后结束。模型实际工作结束前仍持有并发名额，配置与边界见 [流量控制](13-ai-traffic-control.md)。

## 全量统计与分页口径（2026-10-13）

新增 `GET /api/list-summary/{resource}`（管理端对应 `*:view` 权限）、`GET /api/settlement/list-summary/{resource}`（当前企业账号可见数据统计），以及 `GET /api/contracts/expiring?days=3&limit=10`（`contract:view`）。允许资源、返回字段与口径见 [分页与统计](14-server-pagination.md)。双端页面显式传 page/pageSize，不再依赖列表默认 500 条；统计接口不受列表筛选影响。
