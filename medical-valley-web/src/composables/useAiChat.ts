/**
 * 园区助手对话状态管理
 * 对话状态按使用端（park/settlement）在模块级共享：抽屉、推挤列与工作台内嵌面板
 * 消费同一份状态，切换展示形态时消息与卡片状态不丢失
 */
import { ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  getSettlementConversation,
  listSettlementConversations,
  parseConfirmPayload,
  streamChat,
  updateRepairConversationEvent,
  type AiScope,
  type AiConversationEntry,
  type AiConversationSummary,
  type ApplyConfirmPayload,
  type RepairConfirmPayload,
} from '@/services/ai'
import { submitSettlementRepair } from '@/services/settlement'
import { getSettlementToken } from '@/utils/settlementAuth'
import { createApplyCard, useAiApplyTask } from '@/composables/useAiApplyTask'
import type { AiChatState, ApplyCardState, ChatMessage, RepairCardState } from '@/composables/aiChatTypes'
export type { ApplyCardState, ApplyMaterialState, ChatMessage, RepairCardState } from '@/composables/aiChatTypes'

/** 模块级状态表：同一 scope 的所有面板实例共享 */
const chatStates = new Map<AiScope, AiChatState>()
/** 非响应式：当前流的中止控制器（每端同时最多一轮流） */
const abortControllers = new WeakMap<AiChatState, AbortController | null>()
const getScopeIdentity = (scope: AiScope) => scope === 'settlement'
  ? getSettlementToken()
  : localStorage.getItem(`${scope}-token`)

const getState = (scope: AiScope): AiChatState => {
  let state = chatStates.get(scope)
  const identity = getScopeIdentity(scope)
  if (!state || state.identity !== identity) {
    if (state) abortControllers.get(state)?.abort()
    state = {
      messages: ref<ChatMessage[]>([]),
      taskLoading: ref(false), taskError: ref(''), taskBusy: ref(false), taskChange: ref(0), identity,
      generation: 0, activeApply: ref<ApplyCardState>(),
      conversations: ref<AiConversationSummary[]>([]), conversationLoading: ref(false), historyLoading: ref(false),
      conversationVisible: ref(true), conversationCollapsed: ref(false), draftConversation: ref(false),
      conversationRequestId: 0,
      sessionId: ref<string | null>(null),
      streaming: ref(false),
      revision: ref(0),
    }
    chatStates.set(scope, state)
  }
  return state
}

export function useAiChat(scope: AiScope) {
  const state = getState(scope)

  /** 消息内容变更后自增 revision，通知组件滚动到底部 */
  const touch = () => {
    state.revision.value++
  }

  const currentIdentity = () => getScopeIdentity(scope) === state.identity
  const applyTask = useAiApplyTask({ scope, state, currentIdentity, touch })
  const {
    activeApply,
    applyVisible,
    continueApply,
    createTaskCardFromId,
    restoreApplyDraft,
    restoreApply,
    startApply,
    saveApply,
    deleteApply,
    reloadApply,
    addApplyMaterial,
    downloadApplyMaterial,
    deleteApplyMaterial,
    confirmApply,
  } = applyTask
  const refreshConversations = async () => {
    if (scope !== 'settlement' || !currentIdentity()) return
    const requestId = ++state.conversationRequestId
    state.conversationLoading.value = true
    try {
      const result = await listSettlementConversations()
      if (requestId === state.conversationRequestId && currentIdentity()) state.conversations.value = result
    } catch (error) {
      console.warn('助手会话列表加载失败', error)
    } finally {
      if (requestId === state.conversationRequestId) state.conversationLoading.value = false
    }
  }
  const selectConversation = async (sessionId: string) => {
    if (scope !== 'settlement' || state.streaming.value || state.taskBusy.value || !currentIdentity()) return
    const summary = state.conversations.value.find(item => item.sessionId === sessionId)
    if (!summary) return
    invalidateStream()
    const generation = state.generation
    state.sessionId.value = sessionId
    state.draftConversation.value = false
    state.messages.value = []
    state.historyLoading.value = true
    touch()
    try {
      const entries = await getSettlementConversation(sessionId)
      for (const entry of entries) {
        if (generation !== state.generation || !currentIdentity()) return
        const message = await restoreEntry(entry, sessionId)
        // 恢复卡片可能继续请求办理任务；等待期间可切换对话或账号。
        if (generation !== state.generation || !currentIdentity()) return
        if (message) state.messages.value.push(message)
      }
    } catch (error) {
      if (generation === state.generation && currentIdentity()) {
        state.messages.value.push({
          role: 'system',
          content: error instanceof Error ? error.message : '对话加载失败，请重试',
        })
      }
    } finally {
      if (generation === state.generation) {
        state.historyLoading.value = false
        touch()
      }
    }
  }
  const restoreEntry = async (entry: AiConversationEntry, sessionId: string): Promise<ChatMessage | null> => {
    if (entry.role === 'user' || entry.role === 'assistant') {
      return { role: entry.role, content: entry.content }
    }
    if (entry.role !== 'event' || !entry.eventType || !entry.payload) return null
    const payload = entry.payload
    if (entry.eventType === 'repair:create') {
      const parsed = parseConfirmPayload(entry.eventType, payload)
      if (!parsed || !entry.eventId) return null
      const status = payload.status === 'submitted' || payload.status === 'cancelled' ? payload.status : 'pending'
      return {
        role: 'repair-card', content: '',
        repairCard: {
          requestId: entry.eventId,
          conversationEventId: entry.eventId,
          conversationSessionId: sessionId,
          payload: parsed as RepairConfirmPayload,
          status,
          repairNo: typeof payload.repairNo === 'string' ? payload.repairNo : undefined,
        },
      }
    }
    if (entry.eventType === 'apply:create') {
      const parsed = parseConfirmPayload(entry.eventType, payload)
      if (!parsed || !entry.eventId) return null
      const taskId = typeof payload.taskId === 'string' ? payload.taskId : ''
      let card: ApplyCardState
      if (taskId) {
        try {
          card = await createTaskCardFromId(taskId)
        } catch {
          card = createApplyCard(parsed as ApplyConfirmPayload)
          card.needsTask = true
        }
      } else {
        card = createApplyCard(parsed as ApplyConfirmPayload)
        card.needsTask = true
      }
      card.conversationEventId = entry.eventId
      card.conversationSessionId = sessionId
      return { role: 'apply-card', content: '', applyCard: card }
    }
    return null
  }
  const restoreConversations = async () => {
    if (scope !== 'settlement') return
    await refreshConversations()
    if (!currentIdentity() || state.sessionId.value || state.draftConversation.value || state.messages.value.length) return
    const latest = state.conversations.value[0]
    if (latest) await selectConversation(latest.sessionId)
  }
  const startNewConversation = () => {
    if (scope !== 'settlement' || state.streaming.value || state.taskBusy.value || !currentIdentity()) return
    invalidateStream()
    state.sessionId.value = crypto.randomUUID()
    state.draftConversation.value = true
    state.historyLoading.value = false
    state.messages.value = []
    if (activeApply.value) activeApply.value.confirmed = false
    touch()
  }
  /** 发送消息（发送中禁发；占位气泡 + 流式追加，行为与原 ChatWidget 一致） */
  const send = async (text: string) => {
    if (state.taskBusy.value || state.streaming.value || !text.trim()) return
    const generation = state.generation
    if (scope === 'settlement' && activeApply.value?.status === 'editing') {
      await saveApply(activeApply.value)
      if (state.taskError.value || !currentIdentity()) return
    }
    if (generation === state.generation && currentIdentity()) sendText(text)
  }
  const sendText = (text: string) => {
    const content = text.trim()
    if (!content || state.streaming.value) {
      return
    }
    if (scope === 'settlement' && !state.sessionId.value) state.sessionId.value = crypto.randomUUID()
    state.draftConversation.value = false
    state.messages.value.push({ role: 'user', content })
    // 占位一条 AI 消息，流式追加
    state.messages.value.push({ role: 'assistant', content: '' })
    state.streaming.value = true
    touch()

    const generation = state.generation
    let pendingRepair: { payload: RepairConfirmPayload; eventId?: string } | null = null
    let pendingApply: { payload: ApplyConfirmPayload; eventId?: string } | null = null
    const controller = new AbortController()
    const isCurrent = () => generation === state.generation && currentIdentity()
      && abortControllers.get(state) === controller && !controller.signal.aborted
    abortControllers.set(state, controller)
    const assistantMessage = state.messages.value[state.messages.value.length - 1]!

    streamChat(
      content,
      state.sessionId.value,
      {
        onSources: (sources) => {
          if (!isCurrent()) return
          assistantMessage.sources = sources
          touch()
        },
        onDelta: (content) => {
          if (!isCurrent()) return
          assistantMessage.content += content
          touch()
        },
        onDone: (newSessionId) => {
          if (!isCurrent()) return
          state.sessionId.value = newSessionId
          state.draftConversation.value = false
          if (scope === 'settlement') void refreshConversations()
          // 流结束后才把本轮收到的核对卡片追加到消息列表
          if (scope === 'settlement' && pendingRepair) {
            state.messages.value.push({
              role: 'repair-card',
              content: '',
              repairCard: {
                payload: pendingRepair.payload,
                status: 'pending',
                requestId: pendingRepair.eventId ?? crypto.randomUUID(),
                conversationEventId: pendingRepair.eventId,
                conversationSessionId: newSessionId,
              },
            })
            pendingRepair = null
            touch()
          }
          if (scope === 'settlement' && pendingApply) {
            void startApply(pendingApply.payload, generation, { sessionId: newSessionId, eventId: pendingApply.eventId })
            pendingApply = null
            touch()
          }
        },
        onError: (message) => {
          if (!isCurrent()) return
          // 服务端 error 事件：占位气泡仍为空则移除；已流出部分内容（如超时前已吐字、
          // 全文流完但保存失败）时保留气泡，另追加系统提示（对齐下方 .catch 网络错误分支）
          if (!assistantMessage.content) {
            const index = state.messages.value.indexOf(assistantMessage)
            if (index >= 0) state.messages.value.splice(index, 1)
          }
          state.messages.value.push({ role: 'system', content: message })
          if (scope === 'settlement') void refreshConversations()
          touch()
        },
        onConfirm: (action, payload, eventId) => {
          if (!isCurrent()) return
          // 核对卡片仅企业端展示；park 端收到 confirm 直接忽略
          if (scope !== 'settlement') {
            return
          }
          if (action === 'repair:create') {
            pendingRepair = { payload: payload as RepairConfirmPayload, eventId }
          } else if (action === 'apply:create') {
            pendingApply = { payload: payload as ApplyConfirmPayload, eventId }
          }
        },
      },
      scope,
      controller.signal,
    )
      .catch((error: unknown) => {
        if (!isCurrent()) return
        if (error instanceof DOMException && error.name === 'AbortError') {
          // 用户主动停止，保留已收到的部分内容
          return
        }
        // 网络/HTTP 错误：移除空的占位气泡，提示系统消息
        if (!assistantMessage.content) {
          const index = state.messages.value.indexOf(assistantMessage)
          if (index >= 0) state.messages.value.splice(index, 1)
        }
        state.messages.value.push({
          role: 'system',
          content: error instanceof Error ? error.message : '网络异常，请稍后重试',
        })
        if (scope === 'settlement') void refreshConversations()
      })
      .finally(() => {
        if (!isCurrent()) return
        state.streaming.value = false
        abortControllers.set(state, null)
        // 中途停止/异常时未展示的待确认卡片直接丢弃，避免带入下一轮
        pendingRepair = null
        pendingApply = null
        touch()
      })
  }

  const invalidateStream = () => {
    state.generation++
    const controller = abortControllers.get(state)
    abortControllers.set(state, null)
    controller?.abort()
    state.streaming.value = false
  }

  /** 停止后立即允许下一轮；旧请求的回调和 finally 不得再修改新一轮。 */
  const stopStreaming = () => {
    invalidateStream()
    if (scope === 'settlement') void refreshConversations()
    touch()
  }

  /** 只重置对话；已保存任务与本地未保存编辑保持独立，需继续办理时显式打开。 */
  const resetChat = () => {
    invalidateStream()
    state.messages.value = []
    state.sessionId.value = null
    state.draftConversation.value = false
    if (activeApply.value) activeApply.value.confirmed = false
    touch()
  }

  /** 提交报修（走现有企业端报修接口；失败保持 pending 可重试） */
  const confirmRepair = async (card: RepairCardState) => {
    if (card.status !== 'pending') {
      return
    }
    const generation = state.generation
    card.status = 'submitting'
    card.error = undefined
    touch()
    try {
      const item = await submitSettlementRepair({
        requestId: card.requestId,
        repairType: card.payload.repairType,
        content: card.payload.content,
        reporter: card.payload.reporter,
        phone: card.payload.phone,
      })
      card.status = 'submitted'
      card.repairNo = item.repairNo
      if (card.conversationEventId && card.conversationSessionId && currentIdentity()) {
        void updateRepairConversationEvent(card.conversationSessionId, card.conversationEventId, 'submitted', item.repairNo)
          .catch(error => console.warn('报修卡片状态保存失败', error))
      }
      if (generation === state.generation && currentIdentity()) state.messages.value.push({
        role: 'system',
        content: item.repairNo ? `报修已提交，报修编号 ${item.repairNo}` : '报修已提交',
      })
    } catch (error) {
      console.error(error)
      card.status = 'pending'
      card.error = error instanceof Error ? error.message : '提交失败，请重试'
      ElMessage({ message: card.error, type: 'error', plain: true })
    } finally {
      touch()
    }
  }

  /** 取消报修（卡片一次性，取消后按钮禁用） */
  const cancelRepair = (card: RepairCardState) => {
    if (card.status !== 'pending') {
      return
    }
    card.status = 'cancelled'
    if (card.conversationEventId && card.conversationSessionId && currentIdentity()) {
      void updateRepairConversationEvent(card.conversationSessionId, card.conversationEventId, 'cancelled')
        .catch(error => console.warn('报修卡片状态保存失败', error))
    }
    touch()
  }

  // 取消只关闭本轮对话，已保存草稿可继续办理，不删除企业材料。
  const cancelApply = () => { resetChat() }

  return {
    messages: state.messages,
    sessionId: state.sessionId,
    conversations: state.conversations,
    conversationLoading: state.conversationLoading,
    historyLoading: state.historyLoading,
    conversationVisible: state.conversationVisible,
    conversationCollapsed: state.conversationCollapsed,
    streaming: state.streaming,
    revision: state.revision,
    send,
    stopStreaming,
    resetChat,
    startNewConversation,
    selectConversation,
    refreshConversations,
    restoreConversations,
    restoreApplyDraft,
    confirmRepair,
    cancelRepair,
    confirmApply,
    cancelApply,
    activeApply, applyVisible, continueApply,
    taskLoading: state.taskLoading, taskError: state.taskError, taskBusy: state.taskBusy, taskChange: state.taskChange,
    restoreApply, reloadApply, startApply, saveApply, deleteApply, addApplyMaterial, deleteApplyMaterial, downloadApplyMaterial,
  }
}
