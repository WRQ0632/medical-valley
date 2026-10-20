import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import ts from 'typescript'

// 与 http-auth.test.mjs 同风格：读源码、替换浏览器/框架依赖、transpile 后在 vm 中加载，
// 直接拿到导出的纯函数 parseConfirmPayload 做分派校验
const source = (await readFile(new URL('../src/services/ai.ts', import.meta.url), 'utf8'))
  .replace(
    "import { ApiError, requestData } from '@/api/http'",
    'const ApiError = class extends Error { constructor(message, status) { super(message); this.status = status } }\n'
    + 'const requestData = async () => { throw new Error("requestData stub") }',
  )
  .replace(
    "import { getSettlementToken, handleSettlementUnauthorized } from '@/utils/settlementAuth'",
    'const getSettlementToken = () => localStorage.getItem("settlement-token")\nconst handleSettlementUnauthorized = token => globalThis.unauthorizedTokens.push(token)',
  )
  .replace('import.meta.env.VITE_API_BASE_URL', "'http://mock.invalid'")
const compiled = ts.transpileModule(source, {
  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS },
}).outputText

const context = { exports: {} }
vm.runInNewContext(compiled, context)
const { parseConfirmPayload } = context.exports

test('apply:create 合法七字段 payload 原样通过', () => {
  const payload = {
    enterpriseName: '甲医疗科技有限公司',
    contactName: '张三',
    contactPhone: '13800000000',
    industry: '生物医药',
    scale: '50-200人',
    address: '医疗智谷 1 号楼',
    description: '申请入驻',
  }
  assert.deepEqual(parseConfirmPayload('apply:create', payload), payload)
})

test('apply:create 缺字段允许（卡片可补）', () => {
  assert.deepEqual(parseConfirmPayload('apply:create', {}), {})
  assert.deepEqual(parseConfirmPayload('apply:create', { enterpriseName: '甲公司' }), { enterpriseName: '甲公司' })
  assert.deepEqual(parseConfirmPayload('apply:create', { industry: '其他' }), { industry: '其他' })
})

test('apply:create 非对象或字段类型错误拒绝', () => {
  assert.equal(parseConfirmPayload('apply:create', null), null)
  assert.equal(parseConfirmPayload('apply:create', 'enterpriseName'), null)
  assert.equal(parseConfirmPayload('apply:create', ['enterpriseName']), null)
  assert.equal(parseConfirmPayload('apply:create', 42), null)
  assert.equal(parseConfirmPayload('apply:create', { enterpriseName: 123 }), null)
  assert.equal(parseConfirmPayload('apply:create', { contactName: null }), null)
  assert.equal(parseConfirmPayload('apply:create', { contactPhone: true }), null)
  assert.equal(parseConfirmPayload('apply:create', { scale: {} }), null)
})

test('repair:create 维持原有必填校验（回归）', () => {
  const payload = { repairType: 'water', content: '水管漏水', reporter: '李四', phone: '13900000000' }
  assert.deepEqual(parseConfirmPayload('repair:create', payload), payload)
  // 原实现只校验 repairType/content 两个必填字段，其余字段不校验
  assert.deepEqual(parseConfirmPayload('repair:create', { repairType: 'ac', content: '空调故障' }), { repairType: 'ac', content: '空调故障' })
  assert.equal(parseConfirmPayload('repair:create', { repairType: 'water' }), null)
  assert.equal(parseConfirmPayload('repair:create', { content: '只给内容' }), null)
  assert.equal(parseConfirmPayload('repair:create', { repairType: 1, content: '类型错误' }), null)
  assert.equal(parseConfirmPayload('repair:create', null), null)
})

test('未知 action 一律忽略', () => {
  assert.equal(parseConfirmPayload('apply:delete', { enterpriseName: '甲公司' }), null)
  assert.equal(parseConfirmPayload('repair:unknown', { repairType: 'water', content: 'x' }), null)
  assert.equal(parseConfirmPayload('', { enterpriseName: '甲公司' }), null)
})

test('confirm SSE 将持久 eventId 一并交给卡片回调', async () => {
  const body = new ReadableStream({
    start(controller) {
      controller.enqueue(new TextEncoder().encode('data: {"type":"confirm","action":"apply:create","eventId":"event-123","payload":{"enterpriseName":"甲公司"}}\n\n'))
      controller.close()
    },
  })
  const isolatedContext = {
    exports: {},
    fetch: async () => ({ ok: true, body }),
    localStorage: { getItem: () => 'settlement-session' },
    unauthorizedTokens: [],
    ReadableStream,
    TextEncoder,
    TextDecoder,
  }
  vm.runInNewContext(compiled, isolatedContext)
  const received = []
  await isolatedContext.exports.streamChat('申请入驻', null, {
    onConfirm: (action, value, eventId) => received.push({ action, value, eventId }),
  }, 'settlement')
  assert.equal(received.length, 1)
  assert.equal(received[0].action, 'apply:create')
  assert.equal(received[0].eventId, 'event-123')
  assert.equal(received[0].value.enterpriseName, '甲公司')
})

test('企业端 SSE 收到 401 时调用统一会话失效处理', async () => {
  const isolatedContext = {
    exports: {},
    fetch: async () => ({ ok: false, status: 401, json: async () => ({ message: '登录已过期' }) }),
    localStorage: { getItem: () => 'settlement-session' },
    unauthorizedTokens: [],
  }
  vm.runInNewContext(compiled, isolatedContext)

  await assert.rejects(
    isolatedContext.exports.streamChat('问题', null, {}, 'settlement'),
    error => error.status === 401,
  )
  assert.deepEqual(isolatedContext.unauthorizedTokens, ['settlement-session'])
})

for (const [scope, code, clearsSession] of [
  ['settlement', 'SETTLEMENT_ACCOUNT_DISABLED', true],
  ['settlement', 'PERMISSION_DENIED', false],
  ['park', 'SETTLEMENT_ACCOUNT_DISABLED', false],
]) {
  test(`SSE 403 ${scope}/${code} 仅按企业停用码处理会话`, async () => {
    const isolatedContext = {
      exports: {},
      fetch: async () => ({ ok: false, status: 403, json: async () => ({ message: '拒绝访问', code }) }),
      localStorage: { getItem: () => 'request-session' },
      unauthorizedTokens: [],
    }
    vm.runInNewContext(compiled, isolatedContext)
    await assert.rejects(isolatedContext.exports.streamChat('问题', null, {}, scope), error => error.status === 403)
    assert.deepEqual(isolatedContext.unauthorizedTokens, clearsSession ? ['request-session'] : [])
  })
}
