import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import ts from 'typescript'

const source = (await readFile(new URL('../src/api/http.ts', import.meta.url), 'utf8'))
  .replace("import { ElMessage } from 'element-plus'", 'const ElMessage = Object.assign(() => {}, { closeAll() {} })')
  .replace('import.meta.env.VITE_API_BASE_URL', "'http://mock.invalid'")
const authStorageSource = await readFile(new URL('../src/utils/settlementAuth.ts', import.meta.url), 'utf8')
const authStorageCompiled = ts.transpileModule(authStorageSource, {
  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS },
}).outputText
const compiled = ts.transpileModule(source, {
  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS },
}).outputText

function fixture(tokenKey = 'park-token', token = 'old-token', requestOptions = {}) {
  const storage = new Map([
    ['park-token', 'valid-park'], ['park-user-name', '园区管理员'], ['park-user-role', 'park'],
    ['settlement-token', 'valid-settlement'], ['settlement-user-name', '企业账号'],
    ['settlement-user-company', '企业甲'], ['settlement-user', '{"account":"企业账号"}'],
  ])
  if (token) storage.set(tokenKey, token)
  else storage.delete(tokenKey)
  let release
  const response = new Promise(resolve => { release = resolve })
  let requestInit
  const redirects = []
  const localStorage = {
    getItem: key => storage.get(key) ?? null,
    setItem: (key, value) => storage.set(key, value),
    removeItem: key => storage.delete(key),
  }
  const window = { location: { pathname: '/park/contracts', replace: path => redirects.push(path) } }
  const storageContext = { exports: {}, localStorage, window }
  vm.runInNewContext(authStorageCompiled, storageContext)
  const context = { exports: {}, FormData, setTimeout,
    localStorage,
    window,
    require: name => {
      if (name === '@/utils/settlementAuth') return storageContext.exports
      throw new Error(`Unexpected import: ${name}`)
    },
    fetch: (_url, init) => { requestInit = init; return response },
  }
  vm.runInNewContext(compiled, context)
  const request = context.exports.request('/api/test', { tokenKey, ...requestOptions })
  const fail = async (status = 401, body = { message: 'expired' }) => {
    release({ ok: false, status, json: async () => body })
    await assert.rejects(request, error => error.status === status)
  }
  return { storage, redirects, context, fail, get requestInit() { return requestInit } }
}

test('late 401 preserves a newly authenticated token', async () => {
  const f = fixture()
  f.storage.set('park-token', 'new-token')
  await f.fail()
  assert.equal(f.storage.get('park-token'), 'new-token')
  assert.deepEqual(f.redirects, [])

  const settlement = fixture('settlement-token', 'old-settlement')
  settlement.context.window.location.pathname = '/settlement/contract'
  settlement.storage.set('settlement-token', 'new-settlement')
  await settlement.fail()
  assert.equal(settlement.storage.get('settlement-token'), 'new-settlement')
  assert.equal(settlement.storage.get('settlement-user-name'), '企业账号')
  assert.deepEqual(settlement.redirects, [])
})

test('401 after switching systems clears only its own session and does not redirect', async () => {
  for (const tokenKey of ['park-token', 'settlement-token']) {
    const f = fixture(tokenKey)
    f.context.window.location.pathname = tokenKey === 'park-token' ? '/settlement/repair' : '/park/repair'
    await f.fail()
    assert.equal(f.storage.has(tokenKey), false)
    assert.equal(f.storage.get(tokenKey === 'park-token' ? 'settlement-token' : 'park-token'), tokenKey === 'park-token' ? 'valid-settlement' : 'valid-park')
    assert.deepEqual(f.redirects, [])
  }
})

test('企业端 401 清理企业用户信息但保留园区认证域', async () => {
  const f = fixture('settlement-token')
  f.context.window.location.pathname = '/settlement/contract'
  await f.fail()

  for (const key of ['settlement-token', 'settlement-user-name', 'settlement-user-company', 'settlement-user']) {
    assert.equal(f.storage.has(key), false, `${key} 应随企业端会话一起清除`)
  }
  assert.equal(f.storage.get('park-token'), 'valid-park')
  assert.equal(f.storage.get('park-user-name'), '园区管理员')
  assert.equal(f.storage.get('park-user-role'), 'park')
  assert.deepEqual(f.redirects, ['/settlement/login'])
})

test('公开认证请求不发送已有 token，401 也不清理当前会话', async () => {
  const f = fixture('settlement-token', 'valid-settlement', { skipAuth: true })
  await f.fail()

  assert.equal(f.requestInit.headers.Authorization, undefined)
  assert.equal(f.storage.get('park-token'), 'valid-park')
  assert.equal(f.storage.get('settlement-token'), 'valid-settlement')
  assert.equal(f.storage.get('settlement-user-name'), '企业账号')
  assert.deepEqual(f.redirects, [])
})

test('current 401 logs out its own system; unauthenticated 401 leaves later login intact', async () => {
  const current = fixture()
  await current.fail()
  assert.equal(current.storage.has('park-token'), false)
  assert.deepEqual(current.redirects, ['/park/login'])
  const login = fixture('park-token', null)
  login.storage.set('park-token', 'new-token')
  await login.fail()
  assert.equal(login.storage.get('park-token'), 'new-token')
  assert.deepEqual(login.redirects, [])
})

test('disabled enterprise account clears only its matching session on the dedicated 403 code', async () => {
  const f = fixture('settlement-token')
  f.context.window.location.pathname = '/settlement/contract'
  await f.fail(403, { code: 'SETTLEMENT_ACCOUNT_DISABLED', message: '账号已被禁用，请重新登录' })

  for (const key of ['settlement-token', 'settlement-user-name', 'settlement-user-company', 'settlement-user']) {
    assert.equal(f.storage.has(key), false, `${key} 应随禁用账号的会话一起清除`)
  }
  assert.equal(f.storage.get('park-token'), 'valid-park')
  assert.deepEqual(f.redirects, ['/settlement/login'])
})

test('ordinary 403 does not clear session; late disabled-account response preserves a new login', async () => {
  const forbidden = fixture('settlement-token')
  forbidden.context.window.location.pathname = '/settlement/contract'
  await forbidden.fail(403, { message: '无权操作' })
  assert.equal(forbidden.storage.get('settlement-token'), 'old-token')
  assert.deepEqual(forbidden.redirects, [])

  const late = fixture('settlement-token')
  late.context.window.location.pathname = '/settlement/contract'
  late.storage.set('settlement-token', 'new-settlement')
  await late.fail(403, { code: 'SETTLEMENT_ACCOUNT_DISABLED', message: '账号已被禁用，请重新登录' })
  assert.equal(late.storage.get('settlement-token'), 'new-settlement')
  assert.equal(late.storage.get('settlement-user-name'), '企业账号')
  assert.deepEqual(late.redirects, [])
})

test('429 即使指定retry也不自动重试、不清理当前会话', async () => {
  const f = fixture('park-token', 'current-token', { retry: 3, retryDelay: 0 })
  let timers = 0
  f.context.setTimeout = () => { timers++; throw new Error('429 must not schedule retry') }
  await f.fail(429, { code: 'AUTH_ATTEMPT_LIMITED', message: '认证操作过于频繁，请稍后重试' })
  assert.equal(timers, 0)
  assert.equal(f.storage.get('park-token'), 'current-token')
  assert.deepEqual(f.redirects, [])
})

for (const key of ['park-token', 'settlement-token']) {
  test(`required password change preserves ${key} and redirects only matching current identity`, async () => {
    const f = fixture(key, 'current')
    f.context.window.location.pathname = key === 'park-token' ? '/park/dashboard' : '/settlement/portal'
    await f.fail(403, { code: 'PASSWORD_CHANGE_REQUIRED', message: 'change password' })
    assert.equal(f.storage.get(key), 'current')
    assert.deepEqual(f.redirects, [key === 'park-token' ? '/park/change-password' : '/settlement/change-password'])
    const late = fixture(key, 'old')
    late.storage.set(key, 'new')
    await late.fail(403, { code: 'PASSWORD_CHANGE_REQUIRED' })
    assert.deepEqual(late.redirects, [])
    assert.equal(late.storage.get(key), 'new')
  })
}
