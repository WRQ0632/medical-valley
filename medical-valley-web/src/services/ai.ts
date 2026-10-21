/**
 * AI 服务模块
 * 提供 AI 模型配置管理（管理端）与流式聊天（管理端/企业端）操作
 */
import { ApiError, requestData } from '@/api/http'
import { getSettlementToken, handleSettlementUnauthorized } from '@/utils/settlementAuth'

/** AI 使用端：管理端 | 企业端 */
export type AiScope = 'park' | 'settlement'

export interface KnowledgeSource {
  kind: 'document' | 'notice' | 'builtin'
  id: string
  title: string
  version: string
  location: string
  excerpt: string
}

export interface AiConversationSummary {
  sessionId: string
  title: string
  preview: string
  updatedAt: string
}

export interface AiConversationEntry {
  id: number
  role: 'user' | 'assistant' | 'event'
  content: string
  eventType: string | null
  eventId: string | null
  payload: Record<string, unknown> | null
  createdAt: string
}

const settlementConversationPath = '/api/settlement/ai/conversations'
const settlementConversationOptions = { tokenKey: 'settlement-token' }

export const listSettlementConversations = () =>
  requestData<AiConversationSummary[]>(settlementConversationPath, settlementConversationOptions)

export const getSettlementConversation = (sessionId: string) =>
  requestData<AiConversationEntry[]>(`${settlementConversationPath}/${encodeURIComponent(sessionId)}`, settlementConversationOptions)

export const linkApplyTaskToConversation = (sessionId: string, eventId: string, taskId: string) =>
  requestData<null>(`${settlementConversationPath}/${encodeURIComponent(sessionId)}/events/${encodeURIComponent(eventId)}/apply-task`, {
    ...settlementConversationOptions,
    method: 'PATCH',
    body: JSON.stringify({ taskId }),
  })

export const updateRepairConversationEvent = (
  sessionId: string,
  eventId: string,
  status: 'pending' | 'submitted' | 'cancelled',
  repairNo?: string,
) => requestData<null>(`${settlementConversationPath}/${encodeURIComponent(sessionId)}/events/${encodeURIComponent(eventId)}/repair`, {
  ...settlementConversationOptions,
  method: 'PATCH',
  body: JSON.stringify({ status, repairNo }),
})

/**
 * 模型配置视图（apiKey 已打码，如 sk-****1234）
 */
export interface ModelConfigItem {
  id: number                  // 配置ID
  name: string                // 配置名称
  baseUrl: string             // OpenAI 兼容接口地址
  apiKey: string              // 打码后的 API Key
  chatModel: string           // 对话模型名
  embeddingModel: string      // 向量模型名
  enabled: boolean            // 是否启用
  createdAt: string           // 创建时间
  updatedAt: string           // 更新时间
}

/**
 * 模型配置新增/修改请求载荷
 * 修改时 apiKey 传空或打码值（含 ****）表示保持原值不变
 */
export interface ModelConfigPayload {
  name: string                // 配置名称
  baseUrl: string             // OpenAI 兼容接口地址
  apiKey?: string             // API 密钥
  chatModel: string           // 对话模型名
  embeddingModel?: string     // 向量模型名（可空）
}

/**
 * 模型连通性测试请求载荷
 * apiKey 为空或打码值时，若指定 id 则使用该配置的已存 Key
 */
export interface ModelConfigTestPayload {
  id?: number                 // 已存配置ID（可空）
  baseUrl: string             // OpenAI 兼容接口地址
  apiKey?: string             // API 密钥
  chatModel: string           // 对话模型名
}

/**
 * 模型连通性测试结果
 */
export interface ModelConfigTestResult {
  success: boolean            // 是否连通
  message: string             // 结果说明（失败时含原因）
  latencyMs: number           // 耗时（毫秒）
}

export interface ModelCatalogItem {
  id: string
  name: string
  kind: 'chat' | 'embedding' | 'other' | 'unknown'
}

/** 读取可用模型，不发送聊天请求。 */
export const getAiModelCatalog = (payload: Omit<ModelConfigTestPayload, 'chatModel'>) =>
  requestData<ModelCatalogItem[]>('/api/ai/config/models', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

/**
 * 获取模型配置列表（管理端，仅 super）
 * @returns 配置列表
 */
export const getAiConfigList = () =>
  requestData<ModelConfigItem[]>('/api/ai/config')

/**
 * 获取模型配置详情（管理端，仅 super）
 * @param id - 配置ID
 * @returns 配置详情
 */
export const getAiConfigDetail = (id: number) =>
  requestData<ModelConfigItem>(`/api/ai/config/${id}`)

/**
 * 新增模型配置（管理端，仅 super）
 * @param payload - 配置信息
 * @returns 新增后的配置
 */
export const createAiConfig = (payload: ModelConfigPayload) =>
  requestData<ModelConfigItem>('/api/ai/config', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

/**
 * 修改模型配置（管理端，仅 super）
 * @param id - 配置ID
 * @param payload - 配置信息
 * @returns 修改后的配置
 */
export const updateAiConfig = (id: number, payload: ModelConfigPayload) =>
  requestData<ModelConfigItem>(`/api/ai/config/${id}`, {
    method: 'PUT',
    body: JSON.stringify(payload),
  })

/**
 * 删除模型配置（管理端，仅 super）
 * @param id - 配置ID
 */
export const deleteAiConfig = (id: number) =>
  requestData<null>(`/api/ai/config/${id}`, {
    method: 'DELETE',
  })

/**
 * 启用指定配置（同时禁用其他配置，保证唯一生效）
 * @param id - 配置ID
 */
export const enableAiConfig = (id: number) =>
  requestData<null>(`/api/ai/config/${id}/enable`, {
    method: 'POST',
  })

/**
 * 停用指定配置
 * @param id - 配置ID
 */
export const disableAiConfig = (id: number) =>
  requestData<null>(`/api/ai/config/${id}/disable`, {
    method: 'POST',
  })

/**
 * 模型连通性测试：用给定配置实际发一次最小 chat 请求
 * @param payload - 测试配置内容
 * @returns 测试结果（含耗时）
 */
export const testAiConfig = (payload: ModelConfigTestPayload) =>
  requestData<ModelConfigTestResult>('/api/ai/config/test', {
    method: 'POST',
    body: JSON.stringify(payload),
  })

/**
 * 报修确认卡片载荷（action = repair:create）
 * 字段与 POST /api/settlement/repairs/submit 请求体对齐，location 为展示用附加字段（提交时不消费）
 */
export interface RepairConfirmPayload {
  repairType: string          // 报修类型（字典 repair_type 的 code：water/ac/fire/access）
  content: string             // 报修内容
  reporter: string            // 报修人
  phone: string               // 联系电话
  location?: string           // 位置（展示用，可空）
}

/**
 * 入驻申请确认卡片载荷（action = apply:create）
 * 七字段全可选 string；缺失字段由用户在草稿卡片上补充
 */
export interface ApplyConfirmPayload {
  enterpriseName?: string     // 企业名称
  contactName?: string        // 联系人
  contactPhone?: string       // 联系电话
  industry?: string           // 所属行业
  scale?: string              // 企业规模
  address?: string            // 企业地址
  description?: string        // 申请说明
}

/**
 * 校验 confirm 事件载荷并按 action 分派（纯函数，便于单测）
 * - repair:create 维持原有必填校验（repairType/content 必须为 string）
 * - apply:create 要求 payload 为对象，七字段若存在必须是 string（缺字段允许，卡片可补）
 * - 其他 action 直接忽略（返回 null）
 * @returns 校验通过的载荷；不通过或未知 action 返回 null
 */
export const parseConfirmPayload = (
  action: string,
  payload: unknown,
): RepairConfirmPayload | ApplyConfirmPayload | null => {
  if (action === 'repair:create') {
    if (
      payload
      && typeof payload === 'object'
      && typeof (payload as { repairType?: unknown }).repairType === 'string'
      && typeof (payload as { content?: unknown }).content === 'string'
    ) {
      return payload as RepairConfirmPayload
    }
    return null
  }
  if (action === 'apply:create') {
    if (!payload || typeof payload !== 'object' || Array.isArray(payload)) {
      return null
    }
    const fields: (keyof ApplyConfirmPayload)[] = [
      'enterpriseName', 'contactName', 'contactPhone', 'industry', 'scale', 'address', 'description',
    ]
    const candidate = payload as Record<string, unknown>
    for (const field of fields) {
      // 缺字段允许（卡片可补）；字段存在则必须是 string
      if (candidate[field] !== undefined && typeof candidate[field] !== 'string') {
        return null
      }
    }
    return payload as ApplyConfirmPayload
  }
  return null
}


/**
 * 流式聊天回调
 */
export interface ChatStreamCallbacks {
  onSources?: (sources: KnowledgeSource[]) => void
  onDelta?: (content: string) => void    // 收到流式文本片段（追加渲染）
  onDone?: (sessionId: string) => void   // 流结束（保存 sessionId 供下一轮带上）
  onError?: (message: string) => void    // 服务端 error 事件（如未配置模型）
  onConfirm?: (action: string, payload: RepairConfirmPayload | ApplyConfirmPayload, eventId?: string) => void  // 待用户确认的动作（如 repair:create/apply:create），可能在 delta 中间到达
}

/** 各端的聊天接口路径与令牌存储键名 */
const CHAT_ENDPOINTS: Record<AiScope, { path: string; tokenKey: string }> = {
  park: { path: '/api/ai/chat', tokenKey: 'park-token' },
  settlement: { path: '/api/settlement/ai/chat', tokenKey: 'settlement-token' },
}

/**
 * 解析 SSE 缓冲区中的完整事件（以空行分隔）
 * 处理：多个 data 行粘包（同一事件多行 data 拼接）、心跳/注释行（: 开头）忽略、
 * 非 data 字段行（event:/id:/retry:）忽略
 * @param buffer - 已按行切分的完整行（不含跨 chunk 的残留半行）
 * @param dispatch - 事件分发函数
 */
const dispatchSseLines = (
  lines: string[],
  dispatch: (data: string) => void,
) => {
  let dataLines: string[] = []
  const flush = () => {
    if (dataLines.length > 0) {
      dispatch(dataLines.join('\n'))
      dataLines = []
    }
  }
  for (const rawLine of lines) {
    const line = rawLine.endsWith('\r') ? rawLine.slice(0, -1) : rawLine
    if (line === '') {
      // 空行 = 事件边界，投递累积的 data
      flush()
    } else if (line.startsWith(':')) {
      // 心跳/注释行，忽略
    } else if (line.startsWith('data:')) {
      dataLines.push(line.startsWith('data: ') ? line.slice(6) : line.slice(5))
    }
    // event:/id:/retry: 等字段本业务不用，忽略
  }
  // 缓冲区末尾未闭合的 data（无空行收尾）保留给下个 chunk：
  // 由于调用方只传入完整行，未闭合事件会在后续空行到达时投递；
  // 这里返回未投递的 data 供调用方拼回缓冲区
  return dataLines
}

/**
 * 发起 SSE 流式聊天（fetch + ReadableStream，不用 EventSource 以支持 Authorization 头）
 * @param message - 用户消息
 * @param sessionId - 会话ID（首轮传 null 由服务端生成）
 * @param callbacks - 流式回调（onDelta/onDone/onError）
 * @param scope - 使用端，决定端点与 tokenKey
 * @param signal - 中止信号（中途停止）
 */
export const streamChat = async (
  message: string,
  sessionId: string | null,
  callbacks: ChatStreamCallbacks,
  scope: AiScope,
  signal?: AbortSignal,
): Promise<void> => {
  const { path, tokenKey } = CHAT_ENDPOINTS[scope]
  const baseUrl = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'
  const token = tokenKey === 'settlement-token' ? getSettlementToken() : localStorage.getItem(tokenKey)

  const response = await fetch(`${baseUrl}${path}`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: JSON.stringify({ sessionId, message }),
    signal: signal ?? null,
  })

  if (!response.ok) {
    let errorMessage = `请求失败 (${response.status})`
    let code: string | undefined
    try {
      const result = await response.json() as { message?: string; code?: string }
      if (typeof result.message === 'string' && result.message) {
        errorMessage = result.message
      }
      if (typeof result.code === 'string') code = result.code
    } catch {
      // 忽略无效的 JSON 响应体
    }
    if (scope === 'settlement' && (response.status === 401
      || (response.status === 403 && code === 'SETTLEMENT_ACCOUNT_DISABLED'))) {
      handleSettlementUnauthorized(token)
    }
    throw new ApiError(errorMessage, response.status)
  }

  if (!response.body) {
    throw new ApiError('响应不支持流式读取')
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  // 跨 chunk 的残留文本（未出现 \n 的半行 + 未闭合事件的 data 行）
  let pending = ''

  const dispatch = (data: string) => {
    let event: {
      type?: string
      content?: string
      sessionId?: string
      message?: string
      action?: string
      eventId?: string
      payload?: unknown
      sources?: KnowledgeSource[]
    }
    try {
      event = JSON.parse(data)
    } catch {
      // 忽略无法解析的事件数据
      return
    }
    if (event.type === 'sources' && Array.isArray(event.sources)) {
      callbacks.onSources?.(event.sources.filter(source =>
        source && ['document', 'notice', 'builtin'].includes(source.kind)
        && typeof source.id === 'string' && typeof source.title === 'string'
        && typeof source.version === 'string' && typeof source.location === 'string'
        && typeof source.excerpt === 'string',
      ))
    } else if (event.type === 'delta' && typeof event.content === 'string') {
      callbacks.onDelta?.(event.content)
    } else if (event.type === 'done' && typeof event.sessionId === 'string') {
      callbacks.onDone?.(event.sessionId)
    } else if (event.type === 'error') {
      callbacks.onError?.(event.message || '服务异常，请稍后重试')
    } else if (event.type === 'confirm' && typeof event.action === 'string') {
      // confirm 校验按 action 分派：repair:create 维持必填校验，apply:create 七字段全可选
      const payload = parseConfirmPayload(event.action, event.payload)
      if (payload) {
        callbacks.onConfirm?.(event.action, payload, typeof event.eventId === 'string' ? event.eventId : undefined)
      }
    }
  }

  for (;;) {
    const { done, value } = await reader.read()
    if (done) {
      break
    }
    pending += decoder.decode(value, { stream: true })
    const lines = pending.split('\n')
    // 最后一个元素是未结束的半行（或无 \n 时的全部），留待下个 chunk 拼接
    pending = lines.pop() ?? ''
    const undelivered = dispatchSseLines(lines, dispatch)
    if (undelivered.length > 0) {
      // 未闭合事件的 data 行拼回 pending，等待空行边界
      pending = `${undelivered.join('\n')}\n${pending}`
    }
  }

  // 流结束：冲刷解码器与残留缓冲，投递最后一个可能未以空行收尾的事件
  pending += decoder.decode()
  if (pending) {
    const lines = pending.split('\n')
    const undelivered = dispatchSseLines(lines, dispatch)
    if (undelivered.length > 0) {
      dispatch(undelivered.join('\n'))
    }
  }
}
