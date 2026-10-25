import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import ts from 'typescript'
const compiled = ts.transpileModule(await readFile(new URL('../src/router/index.ts', import.meta.url), 'utf8'), {
  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS },
}).outputText.replace('import.meta.env.BASE_URL', "'/'")
function fixture() {
  const storage = new Map([['park-token', 'p'], ['settlement-token', 's']])
  const park = { isLoggedIn: true, userInfo: { role: 'property' }, initAuth() {} }
  const enterprise = { isLoggedIn: true, initAuth() {} }
  let guard, response = { passwordChangeRequired: true, role: 'property' }
  const requests = []
  const context = { exports: {}, localStorage: { getItem: key => storage.get(key) ?? null },
    require: name => {
      if (name === 'vue-router') return { createWebHistory: () => null, createRouter: () => ({ beforeEach: g => { guard = g } }) }
      if (name === './routes') return { routes: [] }
      if (name === '@/stores/auth') return { useAuthStore: () => park }
      if (name === '@/stores/settlementAuth') return { useSettlementAuthStore: () => enterprise }
      if (name === '@/api/http') return { requestData: async (...args) => { requests.push(args); if (response instanceof Error) throw response; return await response } }
      throw new Error(`Unexpected import ${name}`)
    },
  }
  vm.runInNewContext(compiled, context)
  return { storage, requests, park, enterprise, set response(value) { response = value },
    async navigate(path, meta = {}) { const next = []; await guard({ path, meta }, {}, value => next.push(value)); return next } }
}
for (const domain of ['park', 'settlement']) {
  test(`${domain}: fresh me redirects required identity before mounting business routes`, async () => {
    const f = fixture()
    assert.deepEqual(await f.navigate(`/${domain}/dashboard`, { roles: ['super'] }), [`/${domain}/change-password`])
    assert.equal(f.requests[0][1].tokenKey, `${domain}-token`)
    assert.deepEqual(await f.navigate(`/${domain}/change-password`), [undefined])
  })
  test(`${domain}: missing flag or failed me never falls back to stored identity`, async () => {
    const f = fixture(); f.response = { role: 'super' }
    assert.deepEqual(await f.navigate(`/${domain}/dashboard`), [`/${domain}/login`])
    f.response = new Error('offline')
    assert.deepEqual(await f.navigate(`/${domain}/change-password`), [`/${domain}/login`])
  })
  test(`${domain}: late me cannot replace a newly logged-in identity`, async () => {
    const f = fixture(); let release
    f.response = new Promise(resolve => { release = resolve })
    const pending = f.navigate(`/${domain}/dashboard`)
    f.storage.set(`${domain}-token`, 'new')
    release({ passwordChangeRequired: false, role: 'super' })
    assert.deepEqual(await pending, [false])
    assert.equal(f.park.userInfo.role, 'property')
  })
}
