import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import ts from 'typescript'

const source = (await readFile(new URL('../src/composables/useModelCatalog.ts', import.meta.url), 'utf8'))
  .replace("import { ref } from 'vue'", 'const ref = value => ({ value })')
const compiled = ts.transpileModule(source, {
  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS },
}).outputText
const defer = () => {
  let resolve, reject
  const promise = new Promise((ok, fail) => { resolve = ok; reject = fail })
  return { promise, resolve, reject }
}
const fixture = fetchModels => {
  const context = { exports: {}, Error }
  vm.runInNewContext(compiled, context)
  return context.exports.useModelCatalog(fetchModels)
}

test('changing provider ignores the previous model response and preserves the new selection list', async () => {
  const old = defer(), current = defer()
  let count = 0
  const catalog = fixture(() => (++count === 1 ? old.promise : current.promise))
  const first = catalog.load()
  catalog.invalidate()
  const second = catalog.load()
  current.resolve([{ id: 'new-service-model', kind: 'chat' }])
  await second
  old.resolve([{ id: 'old-service-model', kind: 'chat' }])
  assert.equal(await first, null)
  assert.equal(catalog.models.value[0].id, 'new-service-model')
  assert.equal(catalog.loading.value, false)
})

test('old failures cannot replace a newer request state or loading indicator', async () => {
  const old = defer(), current = defer()
  let count = 0
  const catalog = fixture(() => (++count === 1 ? old.promise : current.promise))
  const first = catalog.load()
  catalog.invalidate()
  const second = catalog.load()
  old.reject(new Error('old failure'))
  await first
  assert.equal(catalog.error.value, '')
  assert.equal(catalog.loading.value, true)
  current.resolve([])
  await second
  assert.equal(catalog.loaded.value, true)
})

test('closing invalidates pending models and current failure permits an explicit retry', async () => {
  const pending = defer()
  const catalog = fixture(() => pending.promise)
  const load = catalog.load()
  catalog.invalidate()
  pending.resolve([{ id: 'should-not-return' }])
  assert.equal(await load, null)
  assert.equal(catalog.models.value.length, 0)
  assert.equal(catalog.loaded.value, false)
  let attempts = 0
  const retry = fixture(async () => {
    if (++attempts === 1) throw new Error('not supported')
    return [{ id: 'retry-model' }]
  })
  await retry.load()
  assert.equal(retry.error.value, 'not supported')
  assert.equal(retry.loading.value, false)
  await retry.load()
  assert.equal(retry.error.value, '')
  assert.equal(retry.models.value[0].id, 'retry-model')
})
