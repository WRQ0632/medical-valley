// Deterministic browser-only fixtures. No database, proxy or model dependency.
const pending = new Map()
export const chatCases = new Set(['history-late', 'sse-disabled', 'sse-forbidden', 'sse-stale', 'park-disabled'])
export const gateStatus = () => Object.fromEntries([...pending].map(([name, waiters]) => [name, waiters.length]))
export const releaseGate = (name) => {
  const waiters = pending.get(name) || []
  pending.delete(name)
  waiters.forEach(resolve => resolve())
  return waiters.length
}
const waitForRelease = (name, res) => new Promise(resolve => {
  const waiters = pending.get(name) || []
  pending.set(name, waiters)
  const done = () => {
    res.removeListener('close', done)
    const current = pending.get(name)
    if (current) {
      const index = current.indexOf(done)
      if (index >= 0) current.splice(index, 1)
      if (!current.length) pending.delete(name)
    }
    resolve()
  }
  waiters.push(done)
  res.once('close', done)
})
export async function chatFixture({ path, scenario, res, ok }) {
  if (!chatCases.has(scenario)) return false
  if (path === '/api/settlement/ai/conversations') {
    ok(res, scenario === 'history-late' ? [
      { sessionId: 'history-old', title: '旧对话：延迟申请卡', preview: '旧企业申请', updatedAt: '2026-10-20 10:00:00' },
      { sessionId: 'history-new', title: '当前对话：普通文本', preview: '当前对话保留内容', updatedAt: '2026-10-20 09:00:00' },
    ] : [])
  } else if (path === '/api/settlement/ai/conversations/history-old') {
    ok(res, [{ id: 1, role: 'user', content: '旧对话发起申请' }, { id: 2, role: 'event', eventType: 'apply:create', eventId: 'old-event', payload: { enterpriseName: '迟到旧企业', contactName: '模拟联系人', contactPhone: '13800000000', taskId: 'history-task' } }])
  } else if (path === '/api/settlement/ai/conversations/history-new') {
    ok(res, [{ id: 3, role: 'assistant', content: '当前对话保留内容' }])
  } else if (path === '/api/settlement/apply/tasks/history-task') {
    await waitForRelease(scenario, res)
    if (!res.destroyed) ok(res, { id: 'history-task', revision: 0, status: 'editing', payload: { enterpriseName: '迟到旧企业', contactName: '模拟联系人', contactPhone: '13800000000' }, materials: [], applyId: null, applyNo: null })
  } else if (path === '/api/settlement/ai/chat' || path === '/api/ai/chat') {
    if (scenario === 'sse-stale') await waitForRelease(scenario, res)
    if (res.destroyed) return true
    res.statusCode = 403
    res.setHeader('Content-Type', 'application/json')
    res.end(JSON.stringify({ success: false, message: '本地模拟：账号已停用或无权限', ...(scenario === 'sse-forbidden' ? {} : { code: 'SETTLEMENT_ACCOUNT_DISABLED' }), data: null }))
  } else return false
  return true
}
