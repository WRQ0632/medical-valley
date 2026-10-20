import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import { createRequire } from 'node:module'
import ts from 'typescript'
const require = createRequire(import.meta.url)
const source = await readFile(new URL('../src/composables/useAiChat.ts', import.meta.url), 'utf8')
const compiled = ts.transpileModule(source, { compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS } }).outputText
const applyTaskSource = await readFile(new URL('../src/composables/useAiApplyTask.ts', import.meta.url), 'utf8')
const compiledApplyTask = ts.transpileModule(applyTaskSource, { compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS } }).outputText
const payload = { enterpriseName: '测试企业', contactName: '测试联系人', contactPhone: '13800000000', industry: '', scale: '', address: '', description: '' }
const base = () => ({ id: 'task-1', revision: 0, status: 'editing', payload: { ...payload }, materials: [], applyId: null, applyNo: null })
const fixture = (overrides = {}, { scope = 'settlement', streamChat = async () => {} } = {}) => {
  let token = 'first-session'
  const calls = []
  const { ai: aiOverrides = {}, ...serviceOverrides } = overrides
  const service = {
    getLatestApplyTask: async () => base(), createApplyTask: async () => base(),
    getApplyTask: async () => base(),
    deleteApplyTask: async () => { calls.push('delete') },
    saveApplyTask: async (id, rev, data) => { calls.push('save'); return { ...base(), revision: rev + 1, payload: data } },
    submitApplyTask: async (id, rev) => { calls.push('submit'); return { ...base(), revision: rev + 1, status: 'submitted', applyId: 100, applyNo: 'SQ-TEST' } },
    uploadTaskMaterial: async () => { calls.push('upload'); throw new Error('上传失败') }, ...serviceOverrides,
  }
  const aiService = {
    streamChat,
    listSettlementConversations: async () => [],
    getSettlementConversation: async () => [],
    linkApplyTaskToConversation: async () => {},
    updateRepairConversationEvent: async () => {},
    parseConfirmPayload: (action, value) => action === 'apply:create' && value && typeof value === 'object'
      ? value
      : action === 'repair:create' && value && typeof value.repairType === 'string' && typeof value.content === 'string' ? value : null,
    ...aiOverrides,
  }
  let applyTaskModule
  const moduleRequire = name => {
    if (name === 'vue') return require('vue')
    if (name === 'element-plus') return { ElMessage: () => {} }
    if (name === '@/services/ai') return aiService
    if (name === '@/services/settlement') return service
    if (name === '@/utils/settlementAuth') return { getSettlementToken: () => token }
    if (name === '@/composables/useAiApplyTask') {
      if (!applyTaskModule) {
        const applyTaskContext = { exports: {}, require: moduleRequire, Error }
        vm.runInNewContext(compiledApplyTask, applyTaskContext)
        applyTaskModule = applyTaskContext.exports
      }
      return applyTaskModule
    }
    throw new Error(name)
  }
  const context = { exports: {}, console, Error, AbortController, DOMException, crypto: { randomUUID: () => 'test-uuid' }, localStorage: { getItem: () => token }, require: moduleRequire }
  vm.runInNewContext(compiled, context)
  return { chat: context.exports.useAiChat(scope), getChat: () => context.exports.useAiChat(scope), calls, setToken: value => { token = value } }
}
test('会话列表切换可恢复文本和 Agent 申请卡，新对话保留旧列表', async () => {
  const sessionId = '0f0b8140-15b4-40cb-9e43-76138997acde'
  const { chat } = fixture({ ai: {
    listSettlementConversations: async () => [{ sessionId, title: '我想申请入驻园区', preview: '继续申请', updatedAt: '2026-10-15 10:30:00' }],
    getSettlementConversation: async () => [
      { id: 1, role: 'user', content: '我想申请入驻园区' },
      { id: 2, role: 'assistant', content: '我先帮你核对入驻要求。' },
      { id: 3, role: 'event', eventType: 'apply:create', eventId: 'event-1', payload: { ...payload, taskId: 'task-1' } },
      { id: 4, role: 'event', eventType: 'repair:create', eventId: 'event-2', payload: {
        repairType: 'ac', content: '空调故障', reporter: '王先生', phone: '13800000000', status: 'submitted', repairNo: 'BX-TEST',
      } },
    ],
  }, getApplyTask: async () => base() })

  await chat.restoreConversations()
  assert.equal(chat.sessionId.value, sessionId)
  assert.equal(chat.messages.value.map(message => message.role).join(','), 'user,assistant,apply-card,repair-card')
  assert.equal(chat.messages.value[2].applyCard.taskId, 'task-1')
  assert.equal(chat.messages.value[2].applyCard.conversationEventId, 'event-1')
  assert.equal(chat.messages.value[3].repairCard.requestId, 'event-2')
  assert.equal(chat.messages.value[3].repairCard.status, 'submitted')
  assert.equal(chat.messages.value[3].repairCard.repairNo, 'BX-TEST')

  chat.startNewConversation()
  assert.equal(chat.sessionId.value, 'test-uuid')
  assert.equal(chat.messages.value.length, 0)
  assert.equal(chat.conversations.value[0].sessionId, sessionId)
})

test('刷新恢复服务器字段与材料，新对话保留办理任务', async () => {
  const material = { id: 7, fileName: '材料.pdf', sizeBytes: 123, category: 'business_license', recognitionStatus: 'manual_required' }
  const { chat } = fixture({ getLatestApplyTask: async () => ({ ...base(), revision: 3, materials: [material] }) })
  await chat.restoreApply()
  assert.equal(chat.activeApply.value.taskRevision, 3)
  assert.equal(chat.activeApply.value.materials[0].stored.id, 7)
  assert.equal(chat.messages.value.length, 0)
  chat.continueApply()
  assert.equal(chat.messages.value.length, 1)
  chat.resetChat()
  assert.equal(chat.activeApply.value.taskId, 'task-1')
  assert.equal(chat.messages.value.length, 0)
  chat.continueApply()
  assert.equal(chat.messages.value[0].applyCard.materials[0].stored.id, 7)
})
test('修改后先保存再提交，已提交任务不能重复提交', async () => {
  const { chat, calls } = fixture()
  await chat.restoreApply()
  const card = chat.activeApply.value
  card.payload.contactName = '新联系人'; card.confirmed = true
  await chat.confirmApply(card)
  assert.deepEqual(calls, ['save', 'submit'])
  assert.equal(card.status, 'submitted')
  await chat.confirmApply(card)
  assert.deepEqual(calls, ['save', 'submit'])
  assert.equal(chat.taskChange.value, 1)
})
test('未核对确认不能提交', async () => {
  const { chat, calls } = fixture(); await chat.restoreApply()
  await chat.confirmApply(chat.activeApply.value)
  assert.deepEqual(calls, [])
})
test('保存冲突阻止提交并保留本地编辑', async () => {
  const { chat, calls } = fixture({ saveApplyTask: async () => { throw new Error('版本冲突') } })
  await chat.restoreApply()
  const card = chat.activeApply.value
  card.payload.contactName = '未保存联系人'; card.confirmed = true
  await chat.confirmApply(card)
  assert.equal(chat.taskError.value, '版本冲突')
  assert.equal(card.payload.contactName, '未保存联系人')
  assert.equal(card.status, 'editing'); assert.deepEqual(calls, [])
})
test('材料上传失败不创建申请、不伪装为材料已保存', async () => {
  const { chat, calls } = fixture(); await chat.restoreApply()
  await chat.addApplyMaterial(chat.activeApply.value, { name: '材料.pdf', size: 10 }, 'business_license')
  assert.deepEqual(calls, ['upload']); assert.equal(chat.taskError.value, '上传失败')
  assert.equal(chat.activeApply.value.status, 'editing'); assert.equal(chat.activeApply.value.materials.length, 0)
})
test('账号切换后迟到响应不能恢复旧账号任务或发起写入', async () => {
  let resolve
  const { chat, setToken, calls } = fixture({ getLatestApplyTask: () => new Promise(ok => { resolve = ok }) })
  const restoring = chat.restoreApply(); setToken('new-session'); resolve(base()); await restoring
  assert.equal(chat.activeApply.value, undefined)
  await chat.startApply(); assert.deepEqual(calls, [])
})

test('删除成功移除草稿卡片，开启新对话不会恢复已删草稿', async () => {
  const { chat, calls } = fixture(); await chat.restoreApply()
  await chat.deleteApply(chat.activeApply.value)
  assert.deepEqual(calls, ['delete']); assert.equal(chat.activeApply.value, undefined)
  chat.resetChat(); assert.equal(chat.activeApply.value, undefined)
  assert.equal(chat.taskChange.value, 1)
})
test('删除失败保留草稿字段和材料，允许重新加载后重试', async () => {
  const { chat } = fixture({ deleteApplyTask: async () => { throw new Error('任务已更新') } })
  await chat.restoreApply(); const card = chat.activeApply.value
  card.payload.contactName = '本地修改'
  await chat.deleteApply(card)
  assert.equal(chat.activeApply.value.payload.contactName, '本地修改')
  assert.equal(chat.taskError.value, '任务已更新'); assert.equal(chat.taskChange.value, 0)
})
test('已提交任务不可调用删除接口', async () => {
  const { chat, calls } = fixture({ getLatestApplyTask: async () => ({ ...base(), status: 'submitted' }) })
  await chat.restoreApply(); await chat.deleteApply(chat.activeApply.value)
  assert.deepEqual(calls, []); assert.equal(chat.activeApply.value.status, 'submitted')
})

test('删除请求结果不确定时，重新加载空任务能清除过期卡片', async () => {
  let first = true
  const { chat } = fixture({ getLatestApplyTask: async () => { if (first) { first = false; return base() } return null } })
  await chat.restoreApply(); assert.equal(chat.activeApply.value.taskId, 'task-1')
  await chat.reloadApply(); assert.equal(chat.activeApply.value, undefined)
})

const deferred = () => {
  let resolve, reject
  const promise = new Promise((yes, no) => { resolve = yes; reject = no })
  return { promise, resolve, reject }
}
const flush = () => new Promise(resolve => setImmediate(resolve))
test('任务跨组件共享，新对话空态，继续办理保留编辑且不重复插入', async () => {
  const { chat, getChat } = fixture(); await chat.restoreApply(); chat.continueApply()
  chat.activeApply.value.payload.contactName = '未保存编辑'; chat.resetChat()
  const other = getChat()
  assert.equal(other.messages.value.length, 0)
  assert.equal(other.activeApply.value.payload.contactName, '未保存编辑')
  other.continueApply(); other.continueApply()
  assert.equal(chat.messages.value.length, 1)
  assert.equal(chat.messages.value[0].applyCard.payload.contactName, '未保存编辑')
})
test('恢复任务迟到响应只更新独立任务，不打断新对话空态', async () => {
  const pending = deferred()
  const { chat } = fixture({ getLatestApplyTask: () => pending.promise })
  const restoring = chat.restoreApply(); chat.resetChat(); pending.resolve(base()); await restoring
  assert.equal(chat.messages.value.length, 0)
  assert.equal(chat.activeApply.value.taskId, 'task-1')
  chat.continueApply(); assert.equal(chat.messages.value.length, 1)
})
for (const scope of ['settlement', 'park']) {
  test(`${scope}: 新对话隔离旧流事件及 finally，下一轮使用空会话`, async () => {
    const streams = []; let drafts = 0
    const { chat } = fixture({ createApplyTask: async () => { drafts++; return base() } }, {
      scope, streamChat: (text, sessionId, callbacks, requestScope, signal) => {
        const result = deferred(); streams.push({ ...result, sessionId, callbacks, signal, requestScope }); return result.promise
      },
    })
    await chat.send('旧问题'); const old = streams[0]
    old.callbacks.onDelta('旧回答'); old.callbacks.onDone('old-session'); chat.resetChat()
    assert.equal(old.signal.aborted, true); assert.equal(chat.sessionId.value, null)
    assert.equal(chat.streaming.value, false); assert.equal(chat.messages.value.length, 0)
    await chat.send('新问题'); const current = streams[1]
    assert.equal(current.sessionId, scope === 'settlement' ? 'test-uuid' : null); assert.equal(current.requestScope, scope)
    old.callbacks.onSources([{ title: '过期来源' }]); old.callbacks.onDelta('迟到片段')
    old.callbacks.onConfirm('repair:create', { repairType: 'ac', content: '旧报修' })
    old.callbacks.onConfirm('apply:create', payload)
    old.callbacks.onError('迟到错误'); old.callbacks.onDone('stale-session')
    old.reject(new Error('迟到异常')); await flush()
    assert.equal(chat.sessionId.value, scope === 'settlement' ? 'test-uuid' : null); assert.equal(chat.streaming.value, true)
    assert.equal(chat.messages.value.length, 2); assert.equal(chat.messages.value[1].content, '')
    assert.equal(chat.messages.value[1].sources, undefined); assert.equal(drafts, 0)
    current.callbacks.onDelta('新回答'); current.callbacks.onDone('new-session'); current.resolve(); await flush()
    assert.equal(chat.messages.value[1].content, '新回答'); assert.equal(chat.sessionId.value, 'new-session')
    assert.equal(chat.streaming.value, false)
  })
}
test('停止后立即开启下一轮，旧 done 和 finally 不结束新流', async () => {
  const streams = []
  const { chat } = fixture({}, { streamChat: (text, session, callbacks, scope, signal) => {
    const result = deferred(); streams.push({ ...result, callbacks, signal }); return result.promise
  } })
  await chat.send('先输出'); streams[0].callbacks.onDelta('部分回答'); chat.stopStreaming()
  assert.equal(streams[0].signal.aborted, true)
  await chat.send('再提问'); streams[0].callbacks.onDone('stale'); streams[0].resolve(); await flush()
  assert.equal(chat.streaming.value, true); assert.equal(chat.messages.value[1].content, '部分回答')
  streams[1].callbacks.onDelta('有效回复'); streams[1].resolve(); await flush()
  assert.equal(chat.messages.value[3].content, '有效回复')
})
test('保存等待期间新建对话，不会继续发送旧问题', async () => {
  const saving = deferred(); let sent = 0
  const { chat } = fixture({ saveApplyTask: () => saving.promise }, { streamChat: async () => { sent++ } })
  await chat.restoreApply(); chat.activeApply.value.payload.contactName = '新联系人'
  const sending = chat.send('旧问题'); chat.resetChat(); saving.resolve({ ...base(), revision: 1 }); await sending
  assert.equal(sent, 0); assert.equal(chat.messages.value.length, 0)
})
test('异步起草完成保留任务，但不能把卡片带回新对话', async () => {
  const creating = deferred()
  const { chat } = fixture({ getLatestApplyTask: async () => null, createApplyTask: () => creating.promise })
  const starting = chat.startApply(payload); await flush(); chat.resetChat(); creating.resolve(base()); await starting
  assert.equal(chat.messages.value.length, 0); assert.equal(chat.activeApply.value.taskId, 'task-1')
  chat.continueApply(); assert.equal(chat.applyVisible.value, true)
})

test('有效的本轮申请起草仍展示卡片，报修确认仍可生成', async () => {
  let callbacks
  const stream = deferred()
  const { chat } = fixture({}, { streamChat: (text, session, events) => { callbacks = events; return stream.promise } })
  await chat.send('请帮我起草')
  callbacks.onConfirm('apply:create', payload); callbacks.onDone('current-session')
  stream.resolve(); await flush()
  assert.equal(chat.activeApply.value.taskId, 'task-1')
  assert.equal(chat.applyVisible.value, true)
  const repairStream = deferred()
  let repairEvents
  const repairFixture = fixture({}, { streamChat: (text, session, events) => { repairEvents = events; return repairStream.promise } })
  await repairFixture.chat.send('请帮我报修')
  repairEvents.onConfirm('repair:create', { repairType: 'ac', content: '空调故障' })
  repairEvents.onDone('repair-session'); repairStream.resolve(); await flush()
  assert.equal(repairFixture.chat.messages.value.at(-1).role, 'repair-card')
})

test('普通对话按顺序追加用户消息、来源和流式回复，并保存服务端会话号', async () => {
  let stream
  const pending = deferred()
  const { chat } = fixture({}, {
    streamChat: (text, sessionId, callbacks, scope) => {
      stream = { text, sessionId, callbacks, scope }
      return pending.promise
    },
  })
  chat.resetChat()

  await chat.send('  30天内哪些合同到期？  ')
  assert.equal(stream.text, '30天内哪些合同到期？')
  assert.equal(stream.sessionId, 'test-uuid')
  assert.equal(stream.scope, 'settlement')
  assert.equal(JSON.stringify(chat.messages.value.map(message => [message.role, message.content])), JSON.stringify([
    ['user', '30天内哪些合同到期？'],
    ['assistant', ''],
  ]))
  assert.equal(chat.streaming.value, true)

  stream.callbacks.onSources([{ title: '合同规则', sourceId: 'contract-guide' }])
  stream.callbacks.onDelta('最近到期的合同有')
  stream.callbacks.onDelta('两份。')
  stream.callbacks.onDone('saved-session')
  pending.resolve()
  await flush()

  assert.equal(chat.messages.value[1].content, '最近到期的合同有两份。')
  assert.deepEqual(chat.messages.value[1].sources, [{ title: '合同规则', sourceId: 'contract-guide' }])
  assert.equal(chat.sessionId.value, 'saved-session')
  assert.equal(chat.streaming.value, false)
})

test('服务端流错误移除空回复；已有部分回复时保留内容并追加错误提示', async () => {
  const streams = []
  const { chat } = fixture({}, {
    streamChat: (text, sessionId, callbacks) => {
      const pending = deferred()
      streams.push({ callbacks, pending })
      return pending.promise
    },
  })
  chat.resetChat()

  await chat.send('第一次提问')
  streams[0].callbacks.onError('服务暂时不可用')
  streams[0].pending.resolve()
  await flush()
  assert.equal(JSON.stringify(chat.messages.value.map(message => [message.role, message.content])), JSON.stringify([
    ['user', '第一次提问'],
    ['system', '服务暂时不可用'],
  ]))
  assert.equal(chat.streaming.value, false)

  await chat.send('第二次提问')
  streams[1].callbacks.onDelta('已生成的部分内容')
  streams[1].callbacks.onError('回答保存失败')
  streams[1].pending.resolve()
  await flush()
  assert.equal(JSON.stringify(chat.messages.value.slice(-3).map(message => [message.role, message.content])), JSON.stringify([
    ['user', '第二次提问'],
    ['assistant', '已生成的部分内容'],
    ['system', '回答保存失败'],
  ]))
  assert.equal(chat.streaming.value, false)
})

test('历史恢复失败显示错误且结束加载状态', async () => {
  const sessionId = 'history-failure-session'
  const { chat } = fixture({ ai: {
    listSettlementConversations: async () => [{ sessionId, title: '历史会话', preview: '', updatedAt: '' }],
    getSettlementConversation: async () => { throw new Error('历史读取失败') },
  } })
  chat.resetChat()

  await chat.restoreConversations()

  assert.equal(chat.sessionId.value, sessionId)
  assert.equal(JSON.stringify(chat.messages.value.map(message => [message.role, message.content])), JSON.stringify([
    ['system', '历史读取失败'],
  ]))
  assert.equal(chat.historyLoading.value, false)
})

test('申请及已保存材料提交成功后，不保留早先选错文件的错误提示', async () => {
  const stored = { id: 19, fileName: 'review.pdf', sizeBytes: 600, category: 'business_license', recognitionStatus: 'text_extracted' }
  const { chat } = fixture({
    getLatestApplyTask: async () => ({ ...base(), materials: [stored] }),
    submitApplyTask: async () => ({ ...base(), revision: 1, status: 'submitted', applyId: 100, applyNo: 'SQ-TEST', materials: [stored] }),
  })
  await chat.restoreApply()
  const card = chat.activeApply.value
  card.materialError = '「wrong.docx」格式不支持，仅支持 PDF/JPG/PNG'
  card.confirmed = true
  await chat.confirmApply(card)
  assert.equal(card.status, 'submitted')
  assert.equal(card.materials[0].stored.fileName, 'review.pdf')
  assert.equal(card.materialError, undefined, 'successful server state must replace transient upload validation errors')
})

test('提交失败仍保留材料错误与草稿内容，供用户纠正或重试', async () => {
  const { chat } = fixture({ submitApplyTask: async () => { throw new Error('提交暂时不可用') } })
  await chat.restoreApply()
  const card = chat.activeApply.value
  card.materialError = '文件格式不支持'
  card.confirmed = true
  await chat.confirmApply(card)
  assert.equal(card.status, 'editing')
  assert.equal(card.materialError, '文件格式不支持')
  assert.equal(card.payload.enterpriseName, payload.enterpriseName)
  assert.equal(chat.taskError.value, '提交暂时不可用')
})

for (const action of ['new-conversation', 'select-other', 'account-change']) {
  test(`历史申请卡片加载期间 ${action} 后，迟到任务不能追加到当前对话`, async () => {
    const task = deferred()
    const { chat, setToken } = fixture({
      getApplyTask: () => task.promise,
      ai: {
        listSettlementConversations: async () => [{ sessionId: 'old' }, { sessionId: 'other' }],
        getSettlementConversation: async id => id === 'old'
          ? [{ id: 1, role: 'event', eventType: 'apply:create', eventId: 'old-event', payload: { ...payload, taskId: 'task-1' } }]
          : [{ id: 2, role: 'user', content: '当前对话' }],
      },
    })
    await chat.refreshConversations()
    const previous = chat.selectConversation('old')
    await flush()
    if (action === 'new-conversation') chat.startNewConversation()
    else if (action === 'select-other') await chat.selectConversation('other')
    else setToken('replacement-session')
    const expected = JSON.stringify(chat.messages.value)
    task.resolve(base())
    await previous
    assert.equal(JSON.stringify(chat.messages.value), expected)
    assert.equal(chat.messages.value.some(message => message.applyCard?.conversationEventId === 'old-event'), false)
  })
}
