import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import ts from 'typescript'

const httpSource = (await readFile(new URL('../src/api/http.ts', import.meta.url), 'utf8'))
  .replace('import.meta.env.VITE_API_BASE_URL', "'http://review.invalid'")
const applySource = (await readFile(new URL('../src/services/apply.ts', import.meta.url), 'utf8'))
  .replace('import.meta.env.VITE_API_BASE_URL', "'http://review.invalid'")
const compile = source => ts.transpileModule(source, { compilerOptions: {
  target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS,
} }).outputText

function fixture() {
  const storage = new Map([['park-token', 'park-session'], ['park-user-name', '管理员'], ['settlement-token', 'enterprise-session']])
  const calls = [], downloads = [], revoked = [], redirects = []
  let resolve
  const response = new Promise(done => { resolve = done })
  const context = {
    exports: {}, FormData, Error,
    localStorage: { getItem: key => storage.get(key) ?? null, removeItem: key => storage.delete(key) },
    window: { location: { pathname: '/park/apply', replace: value => redirects.push(value) } },
    fetch: (url, init) => { calls.push({ url, init }); return response },
    document: { createElement: () => { const link = { click: () => downloads.push({ href: link.href, name: link.download }) }; return link } },
    URL: { createObjectURL: () => 'blob:synthetic-review', revokeObjectURL: value => revoked.push(value) },
    setTimeout: callback => callback(),
    require: name => {
      if (name === 'element-plus') return { ElMessage: Object.assign(() => {}, { closeAll() {} }) }
      if (name === '@/utils/settlementAuth') return { handleSettlementUnauthorized() {} }
      throw new Error(name)
    },
  }
  vm.runInNewContext(compile(httpSource), context)
  const service = { exports: {}, require: name => {
    if (name === '@/api/http') return context.exports
    if (name === '@/composables/useServerList') return { listQueryString: () => '' }
    throw new Error(name)
  } }
  vm.runInNewContext(compile(applySource), service)
  return { storage, calls, downloads, revoked, redirects, resolve, service: service.exports }
}

const material = { id: 17, fileName: 'review.pdf' }
test('管理端原件下载携带管理员头，文件名和认证信息不放在下载URL中', async () => {
  const f = fixture()
  const pending = f.service.downloadApplyMaterialAdmin(87, material)
  f.resolve({ ok: true, status: 200, blob: async () => ({ synthetic: true }) })
  await pending
  assert.equal(f.calls[0].url, 'http://review.invalid/api/applies/87/materials/17/download')
  assert.equal(f.calls[0].init.headers.Authorization, 'Bearer park-session')
  assert.equal(f.downloads[0].name, 'review.pdf')
  assert.equal(f.downloads[0].href, 'blob:synthetic-review')
  assert.deepEqual(f.revoked, ['blob:synthetic-review'])
})
test('管理端下载401只清除对应管理会话，不下载错误JSON', async () => {
  const f = fixture()
  const pending = f.service.downloadApplyMaterialAdmin(87, material)
  f.resolve({ ok: false, status: 401 })
  await assert.rejects(pending, error => error.status === 401)
  assert.equal(f.storage.has('park-token'), false)
  assert.equal(f.storage.get('settlement-token'), 'enterprise-session')
  assert.deepEqual(f.redirects, ['/park/login'])
  assert.deepEqual(f.downloads, [])
})
test('迟到的下载401不能清除重新登录的管理会话', async () => {
  const f = fixture()
  const pending = f.service.downloadApplyMaterialAdmin(87, material)
  f.storage.set('park-token', 'new-park-session')
  f.resolve({ ok: false, status: 401 })
  await assert.rejects(pending, error => error.status === 401)
  assert.equal(f.storage.get('park-token'), 'new-park-session')
  assert.deepEqual(f.redirects, [])
  assert.deepEqual(f.downloads, [])
})
test('下载403不误注销，也不生成伪文件', async () => {
  const f = fixture()
  const pending = f.service.downloadApplyMaterialAdmin(87, material)
  f.resolve({ ok: false, status: 403 })
  await assert.rejects(pending, error => error.status === 403)
  assert.equal(f.storage.get('park-token'), 'park-session')
  assert.deepEqual(f.downloads, [])
})
