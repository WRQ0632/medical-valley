import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import ts from 'typescript'

const utilitySource = await readFile(new URL('../src/utils/settlementAuth.ts', import.meta.url), 'utf8')
const storeSource = await readFile(new URL('../src/stores/settlementAuth.ts', import.meta.url), 'utf8')
const settlementServiceSource = (await readFile(new URL('../src/services/settlement.ts', import.meta.url), 'utf8'))
  .replace('import.meta.env.VITE_API_BASE_URL', "'http://mock.invalid'")
const compile = source => ts.transpileModule(source, {
  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS },
}).outputText
const utilityCode = compile(utilitySource)
const storeCode = compile(storeSource)
const settlementServiceCode = compile(settlementServiceSource)

const user = { account: 'medical-co', enterpriseName: '医疗企业', enterpriseUserId: 17 }
const session = { token: 'settlement-session', user, applyId: null }

function fixture() {
  const values = new Map([
    ['park-token', 'park-session'], ['park-user-name', '园区管理员'], ['park-user-role', 'park'],
  ])
  const localStorage = {
    getItem: key => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, value),
    removeItem: key => values.delete(key),
  }
  const storageListeners = []
  const redirects = []
  let reloads = 0
  const window = {
    location: { pathname: '/settlement/contract', replace: path => redirects.push(path), reload: () => { reloads++ } },
    addEventListener: (name, listener) => { if (name === 'storage') storageListeners.push(listener) },
  }
  const storageContext = { exports: {}, localStorage }
  vm.runInNewContext(utilityCode, storageContext)
  const storage = storageContext.exports

  const apiCalls = []
  let logoutError = false
  const api = {
    settlementLogin: async (account, password) => {
      apiCalls.push(['login', account, password])
      return session
    },
    settlementRegister: async data => {
      apiCalls.push(['register', data])
      return { ...session, token: 'registered-session' }
    },
    settlementLogout: async () => {
      apiCalls.push(['logout'])
      if (logoutError) throw new Error('网络不可用')
    },
  }
  const ref = value => ({ value })
  const computed = getter => ({ get value() { return getter() } })
  const storeContext = {
    exports: {},
    require: name => {
      if (name === 'vue') return { ref, computed }
      if (name === 'pinia') return { defineStore: (_id, setup) => () => setup() }
      if (name === '@/services/settlement') return api
      if (name === '@/utils/settlementAuth') return storage
      throw new Error(`Unexpected import: ${name}`)
    },
    localStorage,
    window,
  }
  vm.runInNewContext(storeCode, storeContext)
  return {
    auth: storeContext.exports.useSettlementAuthStore(),
    storage,
    values,
    localStorage,
    storageListeners,
    redirects,
    get reloads() { return reloads },
    apiCalls,
    setLogoutError: value => { logoutError = value },
  }
}

test('企业端认证存储支持旧会话恢复并隔离园区认证数据', () => {
  const f = fixture()
  f.values.set('settlement-token', 'legacy-session')
  f.values.set('settlement-user-name', '旧企业账号')
  f.values.set('settlement-user-company', '旧企业')
  assert.equal(JSON.stringify(f.storage.getStoredSettlementAuth()), JSON.stringify({
    token: 'legacy-session',
    user: { account: '旧企业账号', enterpriseName: '旧企业' },
  }))

  f.storage.persistSettlementAuth(session)
  assert.equal(f.values.get('settlement-token'), session.token)
  assert.equal(f.values.get('settlement-user-name'), user.account)
  assert.equal(f.values.get('settlement-user-company'), user.enterpriseName)
  assert.equal(JSON.stringify(JSON.parse(f.values.get('settlement-user'))), JSON.stringify(user))
  f.storage.clearSettlementAuthStorage()

  assert.equal(f.values.has('settlement-token'), false)
  assert.equal(f.values.get('park-token'), 'park-session')
  assert.equal(f.values.get('park-user-name'), '园区管理员')
})

test('登录和注册成功后写入统一会话并更新响应式 store 状态', async () => {
  const f = fixture()
  const loggedIn = await f.auth.login('medical-co', 'secret')
  assert.equal(loggedIn.token, 'settlement-session')
  assert.equal(f.auth.token.value, 'settlement-session')
  assert.equal(f.auth.user.value.enterpriseName, '医疗企业')
  assert.equal(f.auth.isLoggedIn.value, true)
  assert.equal(f.values.has('settlement-user'), true)

  await f.auth.register({ account: 'medical-co', password: 'secret', enterpriseName: '医疗企业', contactName: '联系人', phone: '13800000000' })
  assert.equal(f.auth.token.value, 'registered-session')
  assert.equal(f.values.get('settlement-token'), 'registered-session')
  assert.equal(JSON.parse(f.values.get('settlement-user')).enterpriseUserId, 17)
  assert.deepEqual(f.apiCalls.map(call => call[0]), ['login', 'register'])
})

test('退出请求失败也清除本地企业会话和 store 状态', async () => {
  const f = fixture()
  await f.auth.login('medical-co', 'secret')
  f.setLogoutError(true)

  await assert.rejects(f.auth.logout(), /网络不可用/)

  assert.equal(f.auth.token.value, null)
  assert.equal(f.auth.user.value, null)
  assert.equal(f.auth.isLoggedIn.value, false)
  assert.equal(f.values.has('settlement-token'), false)
  assert.equal(f.values.has('settlement-user'), false)
  assert.equal(f.values.get('park-token'), 'park-session')
})

test('路由同步时可识别 HTTP 401 或其它上下文清除的本地会话', async () => {
  const f = fixture()
  await f.auth.login('medical-co', 'secret')
  f.storage.clearSettlementAuthStorage()

  f.auth.initAuth()

  assert.equal(f.auth.token.value, null)
  assert.equal(f.auth.user.value, null)
  assert.equal(f.auth.isLoggedIn.value, false)
})

test('跨标签切换企业账号同步身份并重载受保护页面', async () => {
  const f = fixture()
  await f.auth.login('medical-co', 'secret')
  const nextUser = { account: 'next-account', enterpriseName: '另一家企业', enterpriseUserId: 18 }
  f.values.set('settlement-token', 'next-session')
  f.values.set('settlement-user', JSON.stringify(nextUser))

  f.storageListeners[0]({ key: 'settlement-token', storageArea: f.localStorage })

  assert.equal(f.auth.token.value, 'next-session')
  assert.deepEqual(JSON.parse(JSON.stringify(f.auth.user.value)), nextUser)
  assert.equal(f.reloads, 1)
  assert.deepEqual(f.redirects, [])
})

test('跨标签清除全部存储时同步退出并跳转登录页', async () => {
  const f = fixture()
  await f.auth.login('medical-co', 'secret')
  f.values.clear()

  f.storageListeners[0]({ key: null, storageArea: f.localStorage })

  assert.equal(f.auth.token.value, null)
  assert.equal(f.auth.user.value, null)
  assert.equal(f.auth.isLoggedIn.value, false)
  assert.deepEqual(f.redirects, ['/settlement/login'])
})

test('企业登录和注册不发送旧认证信息，注销使用企业端 token', async () => {
  const calls = []
  const context = {
    exports: {},
    require: name => {
      if (name === '@/composables/useServerList') return { listQueryString: () => '' }
      if (name === '@/api/http') return {
        requestData: async (path, options) => { calls.push([path, options]); return session },
      }
      if (name === '@/utils/settlementAuth') return { getSettlementToken: () => 'current-enterprise-session' }
      throw new Error(`Unexpected import: ${name}`)
    },
  }
  vm.runInNewContext(settlementServiceCode, context)
  await context.exports.settlementLogin('medical-co', 'secret')
  await context.exports.settlementRegister({
    account: 'medical-co', password: 'secret', enterpriseName: '医疗企业', contactName: '联系人', phone: '13800000000',
  })
  await context.exports.settlementLogout()

  assert.deepEqual(calls.map(([path]) => path), [
    '/api/settlement/auth/login', '/api/settlement/auth/register', '/api/settlement/auth/logout',
  ])
  assert.equal(calls[0][1].skipAuth, true)
  assert.equal(calls[0][1].tokenKey, undefined)
  assert.equal(calls[1][1].skipAuth, true)
  assert.equal(calls[1][1].tokenKey, undefined)
  assert.equal(calls[2][1].tokenKey, 'settlement-token')
})

test('材料下载 401 委托统一企业会话失效处理', async () => {
  const calls = []
  const unauthorizedTokens = []
  const context = {
    exports: {},
    fetch: async (url, init) => {
      calls.push({ url, init })
      return { ok: false, status: 401 }
    },
    require: name => {
      if (name === '@/composables/useServerList') return { listQueryString: () => '' }
      if (name === '@/api/http') return { requestData: async () => null }
      if (name === '@/utils/settlementAuth') return {
        getSettlementToken: () => 'active-enterprise-token',
        handleSettlementUnauthorized: token => unauthorizedTokens.push(token),
      }
      throw new Error(`Unexpected import: ${name}`)
    },
  }
  vm.runInNewContext(settlementServiceCode, context)

  await assert.rejects(
    context.exports.downloadTaskMaterial('task-1', { id: 8, fileName: 'license.pdf' }),
    /原件下载失败/,
  )
  assert.equal(calls[0].init.headers.Authorization, 'Bearer active-enterprise-token')
  assert.deepEqual(unauthorizedTokens, ['active-enterprise-token'])
})
