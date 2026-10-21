export interface RepairDraft { repairType: string; content: string; reporter: string; phone: string }

/** 同一草稿的失败重试复用 ID；成功后清除。编辑内容表示新的提交意图。 */
export function createRepairSubmission(newId: () => string = () => crypto.randomUUID()) {
  let fingerprint = ''
  let requestId = ''
  return {
    prepare(draft: RepairDraft) {
      const payload = { repairType: draft.repairType.trim(), content: draft.content.trim(),
        reporter: draft.reporter.trim(), phone: draft.phone.trim() }
      const next = JSON.stringify(payload)
      if (next !== fingerprint || !requestId) { fingerprint = next; requestId = newId() }
      return { ...payload, requestId }
    },
    reset() { fingerprint = ''; requestId = '' },
  }
}

/** 管理端完整表单（含提交时间等）使用同样的稳定请求机制。 */
export function createManagedRepairSubmission(newId: () => string = () => crypto.randomUUID()) {
  let fingerprint = ''
  let requestId = ''
  return {
    prepare<T extends object>(payload: T) {
      const next = JSON.stringify(payload)
      if (next !== fingerprint || !requestId) { fingerprint = next; requestId = newId() }
      return { ...payload, requestId }
    },
    reset() { fingerprint = ''; requestId = '' },
  }
}
