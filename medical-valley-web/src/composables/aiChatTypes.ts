import type { Ref } from 'vue'
import type {
  AiConversationSummary,
  ApplyConfirmPayload,
  KnowledgeSource,
  RepairConfirmPayload,
} from '@/services/ai'
import type { ApplyTaskMaterial } from '@/services/settlement'

/** 报修确认卡片状态。 */
export interface RepairCardState {
  requestId: string
  conversationEventId?: string
  conversationSessionId?: string
  payload: RepairConfirmPayload
  status: 'pending' | 'submitting' | 'submitted' | 'cancelled'
  repairNo?: string
  error?: string
}

/** 入驻任务中已预上传材料的展示状态。 */
export interface ApplyMaterialState {
  file: Pick<File, 'name' | 'size'>
  stored?: ApplyTaskMaterial
  status: 'ready' | 'uploading' | 'done' | 'error'
  error?: string
}

/** 入驻申请草稿卡片状态。 */
export interface ApplyCardState {
  taskId?: string
  conversationEventId?: string
  conversationSessionId?: string
  needsTask?: boolean
  taskRevision?: number
  confirmed?: boolean
  savedPayload?: string
  payload: Required<ApplyConfirmPayload>
  status: 'editing' | 'submitting' | 'submitted' | 'cancelled'
  applyId?: number
  applyNo?: string
  error?: string
  materialError?: string
  materials: ApplyMaterialState[]
}

/** 园区助手的一条消息或业务确认卡片。 */
export interface ChatMessage {
  role: 'user' | 'assistant' | 'system' | 'repair-card' | 'apply-card'
  content: string
  repairCard?: RepairCardState
  applyCard?: ApplyCardState
  sources?: KnowledgeSource[]
}

/** 按使用端共享的响应式聊天状态。 */
export interface AiChatState {
  messages: Ref<ChatMessage[]>
  sessionId: Ref<string | null>
  streaming: Ref<boolean>
  taskLoading: Ref<boolean>
  taskError: Ref<string>
  taskBusy: Ref<boolean>
  taskChange: Ref<number>
  identity: string | null
  generation: number
  activeApply: Ref<ApplyCardState | undefined>
  conversations: Ref<AiConversationSummary[]>
  conversationLoading: Ref<boolean>
  historyLoading: Ref<boolean>
  conversationVisible: Ref<boolean>
  conversationCollapsed: Ref<boolean>
  draftConversation: Ref<boolean>
  conversationRequestId: number
  revision: Ref<number>
}
