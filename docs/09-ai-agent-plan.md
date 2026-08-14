# 09 AI Agent 功能规划（讨论稿）

> 本文档是 AI Agent 功能的讨论与规划汇总。状态：**第 1 步前后端已完成、第 2 步前后端已完成**（2026-08-14，均经 mock 联调 + build/lint 验证，待真实模型联调与 UI 人工点验），第 3~4 步仍在规划中。

## 一、产品定位（大前提）

通用园区管理模板 + AI Agent，"改名即交付"——医疗园区、低空经济园区、孵化器、众创空间通用。目标客户是中小园区 / 民营产业园 / 孵化器，即头部厂商看不上、外包公司做不好的空档市场。

## 二、技术方案（底座）

- **框架**：LangChain4j（Spring Boot Starter），嵌入现有 Spring Boot 单体，不新增中间件
- **模型接入**：OpenAI 兼容协议，一套代码通吃云端（DeepSeek / 通义 / Kimi）与本地部署（Ollama / vLLM）
- **向量库**：内存向量库（InMemoryEmbeddingStore），不引入独立向量数据库，保住"一键部署"
- **模型配置入库**：`mv_model_config` 表 + 管理端设置页（baseUrl / apiKey / 模型名 / 向量模型），交付时换模型不改代码
- **AI 模块可拔插**：独立 `ai/` 包 + 全局开关，客户不要 AI 时关掉即为纯后台系统
- **权限约束**：Agent 工具调用必须走现有 Token 会话与角色校验；企业端工具集只能查本企业数据

## 三、功能清单（2 + 2 + 1）

### 企业端

**① 园区智能客服（第一个做）**

- RAG 知识库问答：公告、制度、入驻流程、FAQ
- 工具调用查本企业数据：申请进度、合同、工单状态
- 承担地基职责：聊天窗 UI、SSE 流式输出、RAG 管线均在此步建成

**② 对话式报修**

- 用户自然语言描述（如"三楼空调漏水"）→ AI 提取类型 / 位置 / 紧急度 → 预填表单 → 用户确认提交 → 对话内追问处理进度
- 唯一写操作由用户确认兜底，企业端从"问答"升级为"办事"

### 管理端

**③ 自然语言查数**

- 示例："30 天内到期的合同有哪些""上月工单平均处理时长" → 输出表格 + 图表
- 实现约束：不放任模型自由写 SQL，提供一组预定义的只读统计工具函数供其选择；schema 仅十几张表，准确率可控
- 定位为演示杀手锏

**④ 工单闭环 Agent（唯一的真 Agent）**

- 事件驱动：新工单 → 自动分类 → 查重 → 建议派单（人确认）→ SLA 监控自动催办 → 完工自动回访
- 效果可量化：平均处理时长、人工介入率，可直接写进销售材料
- 依赖定时任务（顺带补齐商业化短板之一）

### 底座

**⑤ 模型配置体系（最先做）**：配置表 + 管理端设置页，云端 / 本地双模式。

## 四、Agent 化四条铁律

1. **写操作分级**：低风险自动执行；高风险（审批、金额相关）强制人工确认——"AI 干活、人按按钮"是 ToB 的正确形态
2. **审计日志**：每一步工具调用与决策依据落库可回放
3. **触发器体系**：事件驱动（新工单 / 新申请）+ 定时驱动（每日扫描），Agent 是被触发的循环，不是被提问的对话
4. **不做清单**：数字人 / 语音助手；无人工兜底的全自动审批；给每条数据挂"AI 总结"按钮；企业端长期记忆型 Agent（成本高收益虚）

## 五、实施节奏（约 4~6 周，每步结束均可演示）

| 步骤 | 内容 | 预估工期 | 状态 |
|------|------|---------|------|
| 1 | 模型配置底座 + 企业端智能客服 | 1~1.5 周（打通全链路） | **前后端已完成**（2026-08-14）。后端：`ai/` 包 + `mv_model_config` / `mv_ai_chat_record` 两表 + SSE 双端聊天接口 + RAG（公告 + ai-knowledge 文档）+ 企业端三个 @Tool；mock 验证通过，待真实模型联调。前端：`services/ai.ts`（配置 CRUD/启停/连通性测试 + fetch 流式解析 SSE，处理 data 粘包/跨 chunk 半行/心跳行，支持 AbortSignal 停止）、`components/ai/ChatWidget.vue`（双布局挂载的悬浮聊天窗，markdown-it `html:false` 渲染防 XSS，多轮 sessionId，Enter 发送/可中途停止/新对话）、`views/park/ai-setting`（super 专属模型设置页，路由 + 侧边栏菜单均已做 super 过滤）；build（vue-tsc）与 lint 0 错误，curl 联调双端 SSE、配置 CRUD、权限边界（park 角色 403、无 token 401）均通过；UI 未人工点验 |
| 2 | 对话式报修 | 3~5 天 | **前后端已完成**（2026-08-14）。后端：`RepairTools` 起草工具（不写库，字段缺失让模型追问、类型映射字典 `repair_type` code）+ SSE `confirm` 事件（`action=repair:create`，payload 对齐 `/api/settlement/repairs/submit` 请求体，工具执行时立即发射）+ mock 报修场景（关键词触发演示 confirm）；mock 验证通过（企业端有 confirm、管理端无），待真实模型联调。前端：`streamChat` 增加 `onConfirm` 回调；ChatWidget 企业端渲染报修确认卡片（类型 `getDictLabel('repair_type', code)` 转中文，展示内容/位置/联系人/电话），confirm 先暂存、done 后再展示（兼容真实模型下与 delta 交错），「确认提交」走 `submitSettlementRepair`（成功显示工单号 + 追加 system 消息，失败保持可重试），「取消」置灰，卡片状态一次性；park 端忽略 confirm。build（vue-tsc）/lint 0 错误，curl 验证 mock confirm 事件格式与时序（delta 结束后、done 之前）及提交接口返回 `repairNo`；UI 未人工点验 |
| 3 | 管理端自然语言查数 | 1 周（工具函数定义是细活） | 规划中 |
| 4 | 工单闭环 Agent | 1~1.5 周（含定时任务） | 规划中 |

## 六、配套商业结论

- **定价**：主报价 2.98 万/年（含 AI），续费 1.2 万/年；本地大模型部署版 4.98 万起；token 费用客户自充 Key，不打包；月付挂 2980 元/月作为锚点引导年付
- **AI 不拆卖**：全部打包进主版本，避免客户砍掉 AI 后产品失去差异化
- **后续产品主线**：AI 之后向"管钱"（收费账单模块）与"管招商"（招商 CRM）升级，AI 催收话术、招商文案生成自然衔接
- **竞争判断**：系统本身处红海，AI Agent 是唯一差异化，窗口期约 1~2 年——用 AI 抢客户，用续费留客户
- **商业化前置短板**（需在交付前补齐，详见 [08-已知问题](./08-known-issues.md)）：
  1. ~~会话持久化（Redis 替换内存会话）~~ **已完成（2026-08-14）**：按零新增中间件原则改为 MySQL `mv_session` 表持久化（未引入 Redis），重启不掉线
  2. ~~真分页 + 企业 ID 数据隔离（替换 enterprise_name 字符串匹配）~~ **已完成（2026-08-14）**：全部列表接口改服务端真分页（`LIMIT/OFFSET` + `COUNT`，`page`/`pageSize` 默认 1/500，企业列表 1/10）；四张企业端相关表加 `enterprise_id` 列并按名回填（`sql/migration_enterprise_isolation.sql`），审批通过自动建档并回写关联，企业端查询 `enterprise_id` 为主、名称兜底，改名不断联（已回归验证）；企业页/管理员页分布图表改接 `/api/enterprises/stats/distribution`、`/api/admins/stats/distribution`
  3. ~~定时任务（合同到期 / 工单超时自动流转）~~ **已完成（2026-08-14）**：新增 `StatusScheduler`，合同每天 01:17（过期 / 临期）、工单每小时第 23 分钟（超时）自动流转，阈值走 `app.jobs.*` 配置，启动后立即执行一遍收敛存量数据
  4. ~~清理演示数据（`ParkQueryService`、`ParkDataStore`、前端硬编码图表）~~ **已完成（2026-08-14）**：grep 确认零引用后删除两个遗留类；前端合同趋势 / 报修 / 反馈三处硬编码图表及 `ParkHeader` 通知下拉改接真实统计接口（`/api/contracts/amount-trend`、`/api/repairs/stats`、`/api/feedbacks/stats/process-time`、`/api/notices?range=week`），报修因无完成时间字段改为展示状态统计 / 平均进度 / 完成率等真实指标
  5. ~~部署标准化（合并 SQL 脚本、一键初始化）~~ **已完成（2026-08-14）**：`dict_data.sql` / `optimization_v2.sql` / `settlement_enterprise_user.sql` 有效内容全部并入 `mysql_bootstrap.sql`（消除 `mv_dict` 两版结构冲突，保留代码兼容的 `(type, code)` 复合主键版；`mv_contract` 复合索引并入建表语句），新装一个脚本完成，旧脚本删除；新增 `sql/init.sh` 一键初始化（环境变量/交互输入连接信息 + 结果校验）；新增根目录 `docker-compose.yml`（mysql:8.0 + 自动初始化 + 健康检查）；`application.yml` 用户名密码改 `DB_USERNAME`/`DB_PASSWORD` 环境变量占位（默认值不变）；`application-mysql.example.yml` 删除无效的 `mapper-locations`；已用全新库 `medical_valley_test` 实测启动并抽查接口通过
