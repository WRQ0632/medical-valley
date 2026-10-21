import { test } from 'node:test'
import assert from 'node:assert/strict'
import { EventEmitter } from 'node:events'
import { chatFixture, gateStatus, releaseGate } from './browser/chat-fixtures.mjs'
import { seedReviewAuth } from './browser/review-auth.mjs'
const response = () => Object.assign(new EventEmitter(), {
  headers: {}, destroyed: false,
  setHeader(name, value) { this.headers[name] = value },
  end(value) { this.body = JSON.parse(value) },
})
const invoke = (path, scenario, res = response()) => ({ res, result: chatFixture({ path, scenario, res, ok: (target, data) => target.end(JSON.stringify({ data })) }) })

test('浏览器测试工具在登录跳转后不得重建企业会话或园区会话', () => {
  for (const path of ['/settlement/login', '/settlement/register', '/park/login', '/login']) {
    const values = new Map([['park-token', 'retained-park']])
    seedReviewAuth({ setItem: (k, v) => values.set(k, v) }, path, 'super', 'light')
    assert.equal(values.get('park-token'), 'retained-park')
    for (const key of ['settlement-token', 'settlement-user-name', 'settlement-user-company', 'settlement-user']) assert.equal(values.has(key), false)
    const empty = new Map()
    seedReviewAuth({ setItem: (k, v) => empty.set(k, v) }, path, 'super', 'light')
    assert.equal(empty.has('park-token'), false)
  }
})
test('受保护页面初始化可丢弃的双域模拟会话', () => {
  const values = new Map()
  seedReviewAuth({ setItem: (k, v) => values.set(k, v) }, '/settlement/portal', 'property', 'dark')
  assert.equal(values.get('park-token'), 'mock-park-property')
  assert.equal(values.get('settlement-token'), 'mock-settlement')
  assert.equal(JSON.parse(values.get('settlement-user')).enterpriseUserId, 1)
  assert.equal(values.get('settlement-theme'), 'dark')
})
test('历史卡片必须由控制台显式释放，连续两轮互不提前放行', async () => {
  for (let i = 0; i < 2; i++) {
    const { res, result } = invoke('/api/settlement/apply/tasks/history-task', 'history-late')
    assert.equal(gateStatus()['history-late'], 1)
    assert.equal(res.body, undefined)
    assert.equal(releaseGate('history-late'), 1)
    assert.equal(await result, true)
    assert.equal(res.body.data.payload.enterpriseName, '迟到旧企业')
    assert.equal(gateStatus()['history-late'], undefined)
  }
})
test('浏览器断开挂起请求会清理闸门且不写已销毁响应', async () => {
  const { res, result } = invoke('/api/settlement/apply/tasks/history-task', 'history-late')
  res.destroyed = true
  res.emit('close')
  assert.equal(await result, true)
  assert.equal(releaseGate('history-late'), 0)
  assert.equal(res.body, undefined)
})
test('停用403携带专用错误码，普通403不携带；管理域保持独立路径', async () => {
  for (const [scenario, path] of [['sse-disabled', '/api/settlement/ai/chat'], ['sse-forbidden', '/api/settlement/ai/chat'], ['park-disabled', '/api/ai/chat']]) {
    const { res, result } = invoke(path, scenario)
    assert.equal(await result, true)
    assert.equal(res.statusCode, 403)
    assert.equal(res.body.code, scenario === 'sse-forbidden' ? undefined : 'SETTLEMENT_ACCOUNT_DISABLED')
  }
})
test('迟到停用响应在切换账号前不会先返回', async () => {
  const { res, result } = invoke('/api/settlement/ai/chat', 'sse-stale')
  assert.equal(gateStatus()['sse-stale'], 1)
  assert.equal(res.body, undefined)
  releaseGate('sse-stale')
  assert.equal(await result, true)
  assert.equal(res.body.code, 'SETTLEMENT_ACCOUNT_DISABLED')
})
test('普通场景与不相关接口不被聊天专项fixture拦截', async () => {
  assert.equal(await invoke('/api/settlement/ai/chat', 'normal').result, false)
  assert.equal(await invoke('/api/settlement/profile', 'sse-disabled').result, false)
})
