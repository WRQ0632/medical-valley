# 03 API 接口文档

统一约定：

- 基础地址：`http://localhost:8080`
- 响应体：`ApiResponse<T>` = `{ success: boolean, message: string, data: T, code?: string }`；空值字段可能省略。企业账号禁用返回 `403` 和 `code="SETTLEMENT_ACCOUNT_DISABLED"`，认证拦截器与控制器异常处理保持一致；普通权限不足的 `403` 不带该码。
- 认证：除公开接口外均需请求头 `Authorization: Bearer {token}`
  - 管理端 Token 前缀 `park-`，企业端 Token 前缀 `settlement-`
- 权限列：`@RequirePermission` 注解值（格式 `{资源}:{操作}`），详见 [05-安全与权限](./05-security-and-permissions.md)
- 分页：主要业务分页列表使用服务端分页（`LIMIT/OFFSET` + 独立 `COUNT`），返回 `PageResponse<T>` = `{ total, page, pageSize, totalPages, records }`；多数业务列表默认 `page=1,pageSize=500`，企业目录默认 10，企业账号核验/审计与知识文档列表默认 20。支持分页的接口显式传`page`/`pageSize`即按页取数；会话最近50条、轨迹最近100条等限量列表按各自接口契约返回，不统一套用PageResponse。

MVC参数绑定：路径参数与查询参数名称属于接口契约。当前统计接口显式命名`resource`；其余隐式注解仍要求构建保留`-parameters`。`spring.jackson.default-property-inclusion=non_null`会省略null字段，前端不能假定未知时间或零样本平均数一定以显式null出现。编译排查见[开发配置](07-deployment-and-configuration.md)。

须改密身份的服务端精确入口及403/PASSWORD_CHANGE_REQUIRED契约见[安全说明](05-security-and-permissions.md#须改密与管理端自助改密2026-10-22本地实现)。双域登录/me均返回passwordChangeRequired；企业自助改密仍保留当前会话，管理端自助须重新登录。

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
| GET | `/api/auth/me` | 当前登录管理员信息，含passwordChangeRequired | 需认证 |
| PUT | `/api/auth/password` | 自助改密：oldPassword/newPassword；仅当前账号，成功撤销全部管理端会话 | 需认证，不要求admin:update |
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
| GET | `/api/spaces/buildings` | 当前已使用的楼栋选项 | `space:view` |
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
| GET | `/api/applies/{id}/materials` | 该申请的补充材料列表（元数据，不含文件内容） | `apply:view` |
| GET | `/api/applies/{id}/materials/{materialId}/download` | 下载材料原件 | `apply:view` |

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
| GET | `/api/parkings/areas` | 当前已使用的停车区域选项 | `parking:view` |
| GET | `/api/parkings/{id}` | 详情 | `parking:view` |
| POST | `/api/parkings` | 创建 | `parking:create` |
| PUT | `/api/parkings/{id}` | 更新 | `parking:update` |
| POST | `/api/parkings/batch-assignment` | 批量关联或解除企业（body `{ids, enterpriseId}`；最多 100 个 ID，企业 ID 为空表示解除） | `parking:assign` |
| DELETE | `/api/parkings/{id}` | 删除 | `parking:delete` |

注意：车位记录响应含 `enterpriseId`（无关联为 null），供编辑表单回填；更新接口中 `enterpriseId=null` 表示明确解除关联，编辑其他字段时必须回传当前值。场地（`/api/spaces`）与合同（`/api/contracts`）记录响应同样含 `enterpriseId`，前端编辑表单直接使用，不再按企业名称反查。

### 报修管理 `RepairController` — `/api/repairs`

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| GET | `/api/repairs?keyword&status&type&page&pageSize` | 分页工单列表 | `repair:view` |
| GET | `/api/repairs/stats` | 工单统计（各状态工单数、处理中平均进度、完成率及全量有效样本真实时效，见 docs/15） | `repair:view` |
| GET | `/api/repairs/{id}/history` | 工单当前快照、系统时间与最近100条处理轨迹 | `repair:view` |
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

### 顶栏通知 `NotificationController` — `/api/notifications`

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| GET | `/api/notifications/inbox` | 当前用户最近 7 天已发布公告，若无则回退最新 5 条；返回用户级 `hasRead` | `notice:view` |
| POST | `/api/notifications/read-all` | 将当前用户的所有已发布公告标记为已读 | `notice:view` |

### 意见反馈 `FeedbackController` — `/api/feedbacks`

注意：反馈 ID 为 String 类型（`FB+日期+序号`）。

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| GET | `/api/feedbacks?keyword&status&type&page&pageSize` | 分页列表，记录含 `replyContent`（园区回复正文，未回复或历史记录可能为 `null`） | `feedback:view` |
| GET | `/api/feedbacks/stats/process-time` | 处理时效统计（全部平均处理时长 + 按类型分组平均处理时长，单位小时，返回 `{ averageProcessTime, byType }`） | `feedback:view` |
| GET | `/api/feedbacks/{id}` | 详情，含 `replyContent` | `feedback:view` |
| POST | `/api/feedbacks` | 创建（自动生成 FB 编号；请求可含 `replyContent`，标为 `replied` 时必须提供） | `feedback:create` |
| PUT | `/api/feedbacks/{id}` | 更新处理状态、时长与园区回复 `replyContent`（最多 1000 字；新转为 `replied` 时必填；原始 `content` 不可通过更新改写） | `feedback:update` 或 `feedback:reply` |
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
| POST | `/api/settlement/apply/submit` | 提交入驻申请（复用 `ApplyService` 建单，申请日期取服务端当天，回写企业用户 `status`/`apply_id`）；data 为 `{ applyId, applyNo }`（`SettlementApplySubmitResponse`；申请编号规则 `SQ+yyyyMMdd+4位序号` 不变，login/register 响应不变）；已有 pending/processing 申请或已核验企业 → 400「已有待审核申请或已核验企业，请联系园区管理员」 |
| POST | `/api/settlement/apply/{applyId}/materials` | 上传补充材料（multipart 字段 `file`；data 为材料元数据 `{ id, applyId, fileName, mimeType, sizeBytes, createdAt }`） |
| GET | `/api/settlement/apply/{applyId}/materials` | 补充材料列表（同元数据结构数组） |
| GET | `/api/settlement/apply/{applyId}/materials/{materialId}/download` | 材料原件下载 |

正式提交字段规则（2026-10-19）：普通 `/apply/submit` 与办理任务提交（包括 AI 起草后保存的任务）统一经过 `SettlementService` 的 `SettlementApplyValidation` 校验。企业名称、联系人、联系电话必填，不再以账号企业名称替代缺失的企业名称或联系人。去除首尾空白后，企业名称最多 128 字符、联系人最多 32 字符，联系电话须为 `1` 开头的 11 位数字；可选字段所属行业/规模/地址/简介分别最多 64/32/255/500 字符，空白可选项按未填写处理。失败返回 `400`，不会创建申请、更新账号申请指针或复制任务材料。请求和响应字段结构不变，无数据库迁移。

管理端材料原件下载（2026-10-20修正）：前端使用带管理端 Authorization 头的二进制请求，再保存Blob；禁止用裸链接跳转受保护接口，禁止在URL中放Token。后端路径与apply:view权限不变；401只撤销该请求对应的当前管理会话，迟到401不影响新登录。

材料约束（实现自定的技术约束，非业务规则）：单文件 ≤5 MB、仅 PDF/JPG/PNG（扩展名与 MIME 双校验）、每申请 ≤5 份、空文件拒绝；仅 `pending`/`processing` 状态申请可补传。归属校验与申请列表同规则（`owner_user_id`=本人或已核验 `enterprise_id` 匹配，禁止名称兜底）；材料存 `mv_apply_material`（内容 MEDIUMBLOB，见 [数据库设计](04-database-design.md)）。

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

默认 `app.ai.enabled=false`。关闭或 mock 模式下，聊天不调用外部模型、知识检索不使用向量模型；模型目录查询与连通性测试返回 400，提示不能访问外部模型服务。模型配置的查看、增删改与启停仍可操作，只有显式启用 AI 且关闭 mock 才允许外部访问。测试 profile 拒绝真实 AI 配置；真实联调不在本轮范围。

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
| POST | `/api/ai/config/models` | 读取模型列表：body `{id?, baseUrl, apiKey?}`，返回 `[{id, name, kind}]`；`admin:update`（仅 super），只调用目录 GET，不发起聊天/向量请求 |
| POST | `/api/ai/config/test` | 连通性测试：body `{id?, baseUrl, apiKey?, chatModel}`，实际发一次最小 chat 请求，返回 `{success, message, latencyMs}`；失败收敛为 `success=false` 而非 500 |

模型列表按基础地址追加 `/models`，保留中转路径前缀。仅支持公网 HTTPS；拒绝 URL 内凭证、查询参数、片段、本机和内网解析地址，不跟随跳转。目录请求超时为 10 秒。失败返回安全短提示，不回显上游正文或密钥。`kind` 为 `chat / embedding / other / unknown`，仅按服务返回的 `type/model_type` 标注；不按服务商或模型名字猜能力。无类型声明时，模型仍可在对话下拉中由用户选择，向量名称可手动填写。

编辑时可通过 `id` 复用已存密钥，基础地址必须与原配置一致（允许末尾斜杠差异）；换地址必须提供新密钥。配置表和新增/修改载荷不变，不需要迁移。目录获取失败不阻止手动填写和保存。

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
| 确认卡片 | `{"type":"confirm","action":"repair:create"/"apply:create","eventId":"...","payload":{...}}` | 对话式报修/入驻申请：AI 起草的待确认表单和持久事件 ID（仅企业端；回复和卡片事件持久化后发送，前端在流结束后展示卡片） |

`confirm` 事件说明（对话式报修与入驻申请起草）：

- `repair:create`（对话式报修）：`payload` 字段与企业端报修提交接口 `POST /api/settlement/repairs/submit` 请求体对齐：`{repairType, content, reporter, phone}`（`repairType` 为字典 `repair_type` 的 code：water/ac/fire/access）；另可能带展示用附加字段 `location`（submit 接口不消费）。
- `apply:create`（入驻申请起草，2026-10-14 新增）：`payload` 七字段全可选 string，与 `POST /api/settlement/apply/submit` 请求体同名：`{enterpriseName, contactName, contactPhone, industry, scale, address, description}`；企业名称/联系人/联系电话缺失时工具不生成 confirm，而让模型向用户追问，行业须八类之一、规模须四档之一。
- Agent 只负责起草业务内容；后端会保存会话卡片事件以便恢复，并在前端确认后由前端调 `POST /api/settlement/repairs/submit` 或办理任务提交接口完成正式提交。
- 字段缺失或类型不支持时工具不会生成 confirm，而是让模型向用户追问。

降级行为：未启用模型配置时返回 error 事件；`app.ai.mock=true`（或环境变量 `APP_AI_MOCK=true`）时无论有无配置都返回逐字 mock 流式回复，供无模型 Key 环境联调前端。企业端文本和卡片事件落库 `mv_ai_chat_record`，会话索引保存在 `mv_ai_conversation`，按认证账号隔离。

企业端会话接口（`settlement-token`，账号归属由服务端认证确定）：

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/settlement/ai/conversations` | 最近 50 条会话摘要 |
| GET | `/api/settlement/ai/conversations/{sessionId}` | 恢复会话文本与 Agent 卡片事件 |
| PATCH | `/api/settlement/ai/conversations/{sessionId}/events/{eventId}/apply-task` | 将入驻卡片关联到本人办理任务，body `{taskId}` |
| PATCH | `/api/settlement/ai/conversations/{sessionId}/events/{eventId}/repair` | 保存报修卡片状态，body `{status, repairNo?}` |

上述接口都会重新核对登录账号、会话和任务/事件归属。`GET /api/settlement/apply/tasks/{id}` 可读取本人指定办理任务，供历史入驻卡片恢复。旧聊天记录没有可靠的账号与会话关联信息，不在新列表中回填。

## 参数校验

多数 `*UpsertRequest` 使用 `jakarta.validation` 注解校验，包括 `@NotBlank` / `@NotNull` / `@Min` / `@Max` / 手机号 `@Pattern` 等；校验失败返回 400 及首个字段错误信息。企业申请与草稿共享 `SettlementApplyRequest` 结构，正式提交校验在服务层统一执行，不能只根据 Controller 有 `@Valid` 判断字段已校验。

## 企业账号核验

| 方法 | 路径 | 权限与说明 |
|---|---|---|
| GET | `/api/enterprise-accounts` | `apply:view`；keyword、verified、page、pageSize |
| GET | `/api/enterprise-accounts/targets` | `apply:update`；搜索可授权企业 |
| POST | `/api/enterprise-accounts/{id}/verify` | `apply:update`；body `{enterpriseId, expectedRevision, evidence}` |
| POST | `/api/enterprise-accounts/{id}/revoke` | `apply:update`；body `{expectedRevision, evidence}` |
| POST | `/api/enterprise-accounts/{id}/password` | `apply:update`；管理员设置新密码（15～128个Unicode code point，统一弱口令校验），以 PBKDF2 存储并撤销该账号全部企业端会话 |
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


### 企业助手办理任务 `/api/settlement/apply/tasks`（2026-10-15）

全部使用企业端 Bearer 会话，任务与原件仅当前账号本人可访问。

| 方法与路径（相对上述前缀） | 请求 / 作用 |
| --- | --- |
| GET `/latest` | 最近任务，无任务时 data 为空 |
| POST 根路径 | 创建草稿，复用已有 editing 任务；默认填入企业资料 |
| PUT `/{id}` | `{expectedRevision,payload}`，保存七字段草稿 |
| POST `/{id}/materials` | multipart：file、category、expectedRevision，正式申请前预上传 |
| DELETE `/{id}/materials/{materialId}?expectedRevision=…` | 删除本人草稿材料 |
| GET `/{id}/materials/{materialId}/download` | 带认证头下载原件（attachment/octet-stream） |
| POST `/{id}/submit` | `{expectedRevision,confirmed:true}`；事务提交草稿及已保存材料，返回原申请编号支持重试 |

任务响应：`{id,status,revision,payload,applyId?,applyNo?,materials}`。材料含 `id,fileName,mimeType,sizeBytes,category,recognitionStatus,suggestedEnterpriseName?`。类别为 business_license/legal_id/industry_qualification/other，用户自主选择。识别状态为 text_extracted/manual_required，均不代表业务核验通过。版本冲突返回业务错误并要求重新加载；未确认或缺少企业名称/联系人/电话不能提交。材料清单参考现有知识库，不新增硬性材料门禁。旧 `/apply/submit` 与申请后补充材料接口保持兼容。

草稿 `PUT /{id}` 仍允许保存不完整字段，维持既有 payload 大小限制；正式提交执行上文统一字段规则。已成功提交的任务重试返回原申请，不重新校验历史 payload、不再次建单或复制材料，原版本检查与账号→任务→申请锁序保持。

AI 新增只读 `currentApplyTask` 工具，查询最新已保存字段、材料状态和提交结果；它没有代用户提交权限。


#### 草稿删除（2026-10-15）

`DELETE /api/settlement/apply/tasks/{id}?expectedRevision=…`：仅当前账号本人、状态 editing 且版本一致可调用。事务内移除草稿全部附件与草稿；失败回滚。已提交任务拒绝删除，不能通过此接口撤销正式申请。响应 `success:true`，data 为空。与上传、提交、创建共享账号→任务锁序；创建最新草稿使用锁定读取，避免旧事务快照复用已删除任务。

### 企业端报修处理记录

`GET /api/settlement/repairs/{id}/history` 使用企业域Token，只允许已核验企业归属或未绑定工单的本人提交归属。不存在或无权访问统一返回400；登录及禁用账号按既有401/403处理。管理端同名history接口要求 `repair:view`。成功数据为 `{repair, timing:{id,receivedAt,firstProcessedAt,completedAt},events:[{id,action,fromStatus,status,fromHandler,handler,fromProgress,progress,actor,occurredAt,revision}]}`，未知时间在服务层为null，受全局non_null序列化配置影响，JSON字段可省略；前端按未记录显示。

管理端stats新增 `timing:{responseSampleCount,avgResponseMinutes,completionSampleCount,avgCompletionMinutes}`；平均数为分钟，样本数为0时平均数为空且JSON字段可省略；口径与迁移见[报修工作流](15-repair-workflow.md)。

### 密码相关操作的繁忙响应

双端登录、企业注册/改密、管理员建号/改密及企业账号密码重置，在本实例密码事务名额耗尽时返回HTTP 429、`Retry-After: 1`，使用既有 `ApiResponse` 格式和文案“认证服务繁忙，请稍后重试”。
该拒绝不区分账号存在性，不创建认证事务或执行密码计算；无准入排队。管理员仅编辑资料而不改密码时不受该计算名额限制。

## 认证操作的窗口与密码契约（2026-10-22）

双端登录与企业自助改密新增失败窗口；注册与管理员密码设置新增提交配额。超限统一HTTP429、`code=AUTH_ATTEMPT_LIMITED`、`Retry-After`秒数；原计算繁忙429保持原契约。客户端不得自动重试429或因此清会话。窗口阈值、计数维度、已验证身份和代理来源要求见[安全说明](05-security-and-permissions.md#认证失败窗口与新密码规则2026-10-22)。

所有新密码设置入口统一15～128个Unicode code point，拒绝首尾空白、常见弱口令及与账号相同（忽略大小写）的新密码；不改登录/旧密码校验的长度和原文语义。管理员更新密码null/blank继续表示不修改。密码规则不等于强制改密，存量密码不被批量失效。
