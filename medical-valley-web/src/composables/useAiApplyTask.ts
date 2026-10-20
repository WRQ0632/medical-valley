import { computed } from 'vue'
import type { AiScope, ApplyConfirmPayload } from '@/services/ai'
import { linkApplyTaskToConversation } from '@/services/ai'
import {
  getLatestApplyTask,
  getApplyTask,
  createApplyTask,
  saveApplyTask,
  submitApplyTask,
  deleteApplyTask,
  uploadTaskMaterial,
  removeTaskMaterial,
  downloadTaskMaterial,
  type ApplyTask,
  type ApplyMaterialCategory,
} from '@/services/settlement'
import type { AiChatState, ApplyCardState, ApplyMaterialState } from '@/composables/aiChatTypes'

const taskLoads = new WeakMap<AiChatState, Promise<void>>()

/** 由模型确认载荷生成可编辑草稿卡片，缺失字段统一置空。 */
export const createApplyCard = (payload: ApplyConfirmPayload): ApplyCardState => ({
  payload: {
    enterpriseName: payload.enterpriseName ?? '',
    contactName: payload.contactName ?? '',
    contactPhone: payload.contactPhone ?? '',
    industry: payload.industry ?? '',
    scale: payload.scale ?? '',
    address: payload.address ?? '',
    description: payload.description ?? '',
  },
  status: 'editing',
  materials: [],
})

interface AiApplyTaskOptions {
  scope: AiScope
  state: AiChatState
  currentIdentity: () => boolean
  touch: () => void
}

/** 管理与聊天会话解耦的入驻办理草稿、材料和提交流程。 */
export function useAiApplyTask({ scope, state, currentIdentity, touch }: AiApplyTaskOptions) {
  const activeApply = state.activeApply
  const applyVisible = computed(() => !!activeApply.value && state.messages.value.some(message => message.applyCard === activeApply.value))

  const showApply = (generation = state.generation) => {
    if (generation !== state.generation || !currentIdentity() || !activeApply.value) return
    if (!applyVisible.value) state.messages.value.push({ role: 'apply-card', content: '', applyCard: activeApply.value })
    touch()
  }
  const continueApply = () => {
    if (state.taskBusy.value || state.streaming.value) return
    if (activeApply.value) activeApply.value.confirmed = false
    showApply()
  }
  const requireIdentity = () => {
    if (!currentIdentity()) throw new Error('登录状态已变化，请重新打开办理任务')
  }

  const updateApplyCard = (task: ApplyTask, card: ApplyCardState) => {
    const payload = createApplyCard(task.payload).payload
    card.taskId = task.id
    card.taskRevision = task.revision
    card.payload = payload
    card.savedPayload = JSON.stringify(payload)
    card.status = task.status
    card.applyId = task.applyId ?? undefined
    card.applyNo = task.applyNo ?? undefined
    card.materials = task.materials.map(stored => ({ file: { name: stored.fileName, size: stored.sizeBytes }, stored, status: 'done' }))
    card.confirmed = false
    card.error = undefined
    card.materialError = undefined
  }
  const createApplyTaskCard = (task: ApplyTask) => {
    const card = createApplyCard(task.payload)
    updateApplyCard(task, card)
    return card
  }
  const syncTaskCard = (task: ApplyTask, card?: ApplyCardState) => {
    if (card) updateApplyCard(task, card)
    if (activeApply.value?.taskId === task.id && activeApply.value !== card) updateApplyCard(task, activeApply.value)
    touch()
  }
  const replaceTask = (task: ApplyTask) => {
    if (!currentIdentity()) return
    let card = activeApply.value
    if (!card || card.taskId !== task.id) {
      card = createApplyCard(task.payload)
      activeApply.value = card
      card = activeApply.value!
    }
    updateApplyCard(task, card)
    touch()
  }

  const restoreApply = () => {
    if (scope !== 'settlement') return Promise.resolve()
    const existing = taskLoads.get(state)
    if (existing) return existing
    const promise = (async () => {
      state.taskLoading.value = true
      state.taskError.value = ''
      try {
        const task = await getLatestApplyTask()
        if (task) replaceTask(task)
        else if (currentIdentity()) {
          activeApply.value = undefined
          state.messages.value = state.messages.value.filter(message => !message.applyCard?.taskId)
          touch()
        }
      } catch (error) {
        if (currentIdentity()) state.taskError.value = error instanceof Error ? error.message : '办理任务加载失败'
      } finally {
        state.taskLoading.value = false
      }
    })()
    taskLoads.set(state, promise)
    return promise
  }
  const taskOperation = async (operation: () => Promise<void>) => {
    if (state.taskBusy.value || !currentIdentity()) return
    state.taskBusy.value = true
    state.taskError.value = ''
    try {
      await operation()
    } catch (error) {
      if (currentIdentity()) state.taskError.value = error instanceof Error ? error.message : '办理任务操作失败'
    } finally {
      state.taskBusy.value = false
      touch()
    }
  }
  const startApply = (
    draft?: ApplyConfirmPayload,
    generation = state.generation,
    conversation?: { sessionId: string; eventId?: string; card?: ApplyCardState },
  ) => taskOperation(async () => {
    if (generation !== state.generation) return
    await restoreApply()
    if (generation !== state.generation) return
    if (!draft && activeApply.value?.status === 'editing') {
      showApply(generation)
      return
    }
    requireIdentity()
    let task = await createApplyTask()
    // 已发出的创建请求不能撤回；新对话只保留业务结果，不使用旧轮模型字段更新。
    requireIdentity()
    // 仅更新模型明确提供的字段，保留用户已有资料和文件。
    if (draft) {
      const payload = { ...task.payload, ...Object.fromEntries(Object.entries(draft).filter(([, value]) => value?.trim())) }
      task = await saveApplyTask(task.id, task.revision, payload)
    }
    if (conversation?.eventId) {
      await linkApplyTaskToConversation(conversation.sessionId, conversation.eventId, task.id)
    }
    if (generation !== state.generation) {
      replaceTask(task)
      return
    }
    if (conversation?.card) {
      updateApplyCard(task, conversation.card)
      conversation.card.conversationEventId = conversation.eventId
      conversation.card.conversationSessionId = conversation.sessionId
      conversation.card.needsTask = false
      activeApply.value = conversation.card
      touch()
    } else {
      replaceTask(task)
      if (conversation?.eventId && activeApply.value) {
        activeApply.value.conversationEventId = conversation.eventId
        activeApply.value.conversationSessionId = conversation.sessionId
        activeApply.value.needsTask = false
      }
    }
    showApply(generation)
  })
  const restoreApplyDraft = (card: ApplyCardState) => {
    if (!card.needsTask || !card.conversationSessionId) return
    return startApply(card.payload, state.generation, {
      sessionId: card.conversationSessionId,
      eventId: card.conversationEventId,
      card,
    })
  }
  const createTaskCardFromId = async (taskId: string) => createApplyTaskCard(await getApplyTask(taskId))

  const persistApply = async (card: ApplyCardState) => {
    requireIdentity()
    if (!card.taskId || card.taskRevision === undefined) throw new Error('请重新加载办理任务')
    if (card.savedPayload === JSON.stringify(card.payload)) return
    const task = await saveApplyTask(card.taskId, card.taskRevision, { ...card.payload })
    syncTaskCard(task, card)
  }
  const saveApply = (card: ApplyCardState) => taskOperation(() => persistApply(card))
  const deleteApply = (card: ApplyCardState) => taskOperation(async () => {
    if (state.streaming.value || card.status !== 'editing' || !card.taskId || card.taskRevision === undefined) return
    requireIdentity()
    await deleteApplyTask(card.taskId, card.taskRevision)
    if (!currentIdentity()) return
    state.messages.value = state.messages.value.filter(message => message.applyCard?.taskId !== card.taskId)
    if (activeApply.value?.taskId === card.taskId) activeApply.value = undefined
    state.taskChange.value++
  })
  const reloadApply = async () => {
    if (state.taskBusy.value) return
    taskLoads.delete(state)
    await restoreApply()
  }
  const addApplyMaterial = (card: ApplyCardState, file: File, category: ApplyMaterialCategory) => taskOperation(async () => {
    await persistApply(card)
    requireIdentity()
    syncTaskCard(await uploadTaskMaterial(card.taskId!, card.taskRevision!, category, file), card)
  })
  const downloadApplyMaterial = (card: ApplyCardState, material: ApplyMaterialState) => taskOperation(async () => {
    if (card.taskId && material.stored) await downloadTaskMaterial(card.taskId, material.stored)
  })
  const deleteApplyMaterial = (card: ApplyCardState, material: ApplyMaterialState) => taskOperation(async () => {
    if (!material.stored) return
    await persistApply(card)
    requireIdentity()
    syncTaskCard(await removeTaskMaterial(card.taskId!, material.stored.id, card.taskRevision!), card)
  })
  const confirmApply = (card: ApplyCardState) => taskOperation(async () => {
    if (card.status !== 'editing' || !card.confirmed) return
    const generation = state.generation
    await persistApply(card)
    requireIdentity()
    const task = await submitApplyTask(card.taskId!, card.taskRevision!)
    syncTaskCard(task, card)
    state.taskChange.value++
    if (generation === state.generation && currentIdentity()) {
      state.messages.value.push({ role: 'system', content: `入驻申请及材料已提交，申请编号 ${task.applyNo}` })
    }
  })

  return {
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
  }
}
