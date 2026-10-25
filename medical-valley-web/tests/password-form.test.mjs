import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import ts from 'typescript'
const source = (await readFile(new URL('../src/views/password/index.vue', import.meta.url), 'utf8')).match(/<script setup lang="ts">([\s\S]*?)<\/script>/)[1]
const compiled = ts.transpileModule(source + '\nexport const actions = { submit, leave, form }', {
  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS },
}).outputText
function fixture(domain) {
  const storage = new Map([['park-token', 'p'], ['settlement-token', 's']])
  const park = { token: 'p', userInfo: {} }, settlement = { initAuth() {} }
  const redirects = [], requests = [], errors = []
  const route = { path: `/${domain}/change-password` }
  let release
  const pending = new Promise(resolve => { release = resolve })
  const context = { exports: {}, localStorage: { getItem: key => storage.get(key) ?? null },
    require: name => {
      if (name === 'vue') return { computed: fn => ({ get value() { return fn() } }), reactive: value => value, ref: value => ({ value }), watch() {} }
      if (name === 'vue-router') return { useRoute: () => route, useRouter: () => ({ replace: async path => redirects.push(path) }) }
      if (name === 'element-plus') return { ElMessage: { error: msg => errors.push(msg), success() {} } }
      if (name === '@/stores/auth') return { useAuthStore: () => park }
      if (name === '@/stores/settlementAuth') return { useSettlementAuthStore: () => settlement }
      if (name === '@/services/auth') return { clearAuthSession: () => storage.delete('park-token') }
      if (name === '@/utils/settlementAuth') return { clearSettlementAuthStorage: () => storage.delete('settlement-token') }
      if (name === '@/api/http') return { requestData: async (...args) => { requests.push(args); await pending } }
      throw new Error(`Unexpected import ${name}`)
    },
  }
  vm.runInNewContext(compiled, context)
  Object.assign(context.exports.actions.form, { oldPassword: 'legacy', newPassword: 'Synthetic new passphrase', confirm: 'Synthetic new passphrase' })
  return { ...context.exports.actions, storage, redirects, requests, errors, release, route }
}
for (const domain of ['park', 'settlement']) {
  test(`${domain}: successful change preserves only the intended domain semantics`, async () => {
    const f = fixture(domain), pending = f.submit(); f.release(); await pending
    assert.equal(f.storage.get('settlement-token'), 's')
    assert.equal(f.storage.get('park-token'), domain === 'park' ? undefined : 'p')
    assert.deepEqual(f.redirects, [domain === 'park' ? '/park/login' : '/settlement/portal'])
    assert.equal(f.form.oldPassword, '')
  })
  for (const action of ['submit', 'leave']) {
    test(`${domain}: late ${action} does not clear or redirect a replacement session`, async () => {
      const f = fixture(domain), pending = f[action]()
      f.storage.set(`${domain}-token`, 'replacement'); f.release(); await pending
      assert.equal(f.storage.get(`${domain}-token`), 'replacement')
      assert.deepEqual(f.redirects, [])
    })
  }
}
test('mismatched confirmation performs no request', async () => {
  const f = fixture('park'); f.form.confirm = 'different'; await f.submit()
  assert.equal(f.requests.length, 0); assert.equal(f.errors.length, 1)
})
