import { test } from 'node:test'
import assert from 'node:assert/strict'
import { effectScope, ref } from 'vue'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'
const source = await readFile(new URL('../src/composables/useServerList.ts', import.meta.url), 'utf8')
const compiled = ts.transpileModule(source, { compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.ESNext } }).outputText
  .replace("from 'vue'", `from '${import.meta.resolve('vue')}'`)
const { useServerList, listQueryString } = await import(`data:text/javascript;base64,${Buffer.from(compiled).toString('base64')}`)
const settle = async () => { await new Promise(resolve => setImmediate(resolve)) }

test('620 records: server paging reaches beyond 500, remote filter resets to first page', async () => {
  const all = Array.from({ length: 620 }, (_, i) => ({ id: i + 1, label: `record-${i + 1}` }))
  const calls = []
  const search = ref('')
  const scope = effectScope()
  const list = scope.run(() => useServerList(async query => {
    calls.push(query)
    const matched = all.filter(row => !query.keyword || row.label === query.keyword)
    const start = (query.page - 1) * query.pageSize
    return { total: matched.length, records: matched.slice(start, start + query.pageSize) }
  }, () => ({ keyword: search.value }), 10))
  try {
    await list.reload()
    assert.equal(list.total.value, 620)
    list.currentPage.value = 51
    await settle()
    assert.equal(list.records.value[0].id, 501)
    search.value = 'record-606'
    await settle()
    assert.equal(list.currentPage.value, 1)
    assert.equal(list.total.value, 1)
    assert.equal(list.records.value[0].id, 606)
    assert.equal(calls.at(-1).keyword, 'record-606')
  } finally { scope.stop() }
})

test('late requests and failures cannot replace the current filter results', async () => {
  const pending = []
  const keyword = ref('')
  const scope = effectScope()
  const list = scope.run(() => useServerList(query => new Promise((resolve, reject) => pending.push({ query, resolve, reject })),
    () => ({ keyword: keyword.value }), 10))
  try {
    const old = list.reload()
    keyword.value = 'new'
    pending[1].resolve({ total: 1, records: [{ id: 606 }] })
    await settle()
    pending[0].reject(new Error('old request failed'))
    await old
    assert.deepEqual(list.records.value, [{ id: 606 }])
    assert.equal(list.error.value, '')
    assert.equal(list.loading.value, false)
  } finally { scope.stop() }
})

test('deleting the final row on a last page returns to a valid server page', async () => {
  let count = 601
  const scope = effectScope()
  const list = scope.run(() => useServerList(async query => ({ total: count,
    records: Array.from({ length: Math.max(0, Math.min(10, count - (query.page - 1) * 10)) }, (_, i) => ({ id: (query.page - 1) * 10 + i + 1 }))
  }), () => ({}), 10))
  try {
    await list.reload()
    list.currentPage.value = 61
    await settle()
    assert.equal(list.records.value[0].id, 601)
    count = 600
    await list.reload()
    await settle()
    assert.equal(list.currentPage.value, 60)
    assert.equal(list.records.value[0].id, 591)
    assert.equal(list.total.value, 600)
  } finally { scope.stop() }
})

test('current failure clears stale rows and scope disposal ignores pending results', async () => {
  let resolve
  const scope = effectScope()
  const list = scope.run(() => useServerList(() => new Promise(r => { resolve = r })))
  const pending = list.reload()
  scope.stop()
  resolve({ total: 1, records: [{ id: 1 }] })
  await pending
  assert.deepEqual(list.records.value, [])
  assert.equal(list.total.value, 0)
  const secondScope = effectScope()
  const second = secondScope.run(() => useServerList(async () => { throw new Error('unavailable') }))
  try { await second.reload(); assert.equal(second.error.value, 'unavailable'); assert.equal(second.total.value, 0) }
  finally { secondScope.stop() }
})

test('query encoding retains page, filters and Unicode while omitting all/empty', () => {
  const encoded = new URLSearchParams(listQueryString({ page: 51, pageSize: 10, keyword: '园区 & A', status: 'all', type: '' }).slice(1))
  assert.equal(encoded.get('page'), '51')
  assert.equal(encoded.get('keyword'), '园区 & A')
  // status='all' 必须透传：公告等接口以缺省表示“仅已发布”，全部状态需显式传 all
  assert.equal(encoded.get('status'), 'all')
  // 其余筛选键的 'all' 仍被省略（后端将其视为不筛选）
  assert.equal(new URLSearchParams(listQueryString({ type: 'all' }).slice(1)).has('type'), false)
  assert.equal(new URLSearchParams(listQueryString({ keyword: 'all' }).slice(1)).get('keyword'), 'all')
})

test('summary errors are distinct from zero and outdated summaries cannot overwrite newer results', async () => {
  const requests = []
  const fixture = `export const emptyListSummary=()=>({total:0,amount:0,nearExpiryCount:0,todayLoginCount:0,byStatus:{},byType:{}});
    export const getListSummary=resource=>globalThis.__listSummaryTest(resource);`
  const fixtureUrl = `data:text/javascript;base64,${Buffer.from(fixture).toString('base64')}`
  const summarySource = await readFile(new URL('../src/composables/useListSummary.ts', import.meta.url), 'utf8')
  const compiledSummary = ts.transpileModule(summarySource, { compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.ESNext } }).outputText
    .replace("from 'vue'", `from '${import.meta.resolve('vue')}'`)
    .replace("from '@/services/listSummary'", `from '${fixtureUrl}'`)
  const { useListSummary } = await import(`data:text/javascript;base64,${Buffer.from(compiledSummary).toString('base64')}`)
  globalThis.__listSummaryTest = () => new Promise((resolve, reject) => requests.push({ resolve, reject }))
  const scope = effectScope()
  const stats = scope.run(() => useListSummary('contract'))
  try {
    const first = stats.reload()
    const newer = stats.reload()
    requests[1].resolve({ total: 620, amount: 62000, byStatus: { active: 620 }, byType: {} })
    await newer
    requests[0].resolve({ total: 500, amount: 50000, byStatus: {}, byType: {} })
    await first
    assert.equal(stats.summary.value.total, 620)
    const failed = stats.reload()
    requests[2].reject(new Error('statistics unavailable'))
    await failed
    assert.equal(stats.error.value, 'statistics unavailable')
    assert.equal(stats.summary.value.total, 620) // 错误不伪装为全量为零。
    assert.equal(stats.loading.value, false)
  } finally { scope.stop(); delete globalThis.__listSummaryTest }
})
