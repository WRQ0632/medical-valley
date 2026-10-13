import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'

const compile = source => ts.transpileModule(source, {
  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.ESNext },
}).outputText
const csvSource = await readFile(new URL('../src/utils/exportCsv.ts', import.meta.url), 'utf8')
const { exportCsv } = await import(`data:text/javascript;base64,${Buffer.from(compile(csvSource)).toString('base64')}`)

test('CSV neutralizes formulas and control prefixes without changing numeric negatives or CSV quoting', async () => {
  const originalDocument = globalThis.document
  const originalCreate = URL.createObjectURL
  const originalRevoke = URL.revokeObjectURL
  let blob
  globalThis.document = { createElement: () => ({ click() {} }) }
  URL.createObjectURL = value => { blob = value; return 'blob:test' }
  URL.revokeObjectURL = () => {}
  try {
    exportCsv('test.csv', ['内容'], [
      ['=1+1'], ['+1+1'], ['-1+1'], ['@SUM(1)'], [' \t=1+1'], ['\ttext'], ['\rtext'],
      [-12], ['普通中文'], ['带,"引号\n换行'], [null], [undefined],
    ])
    assert.equal(await blob.text(), [
      '内容', "'=1+1", "'+1+1", "'-1+1", "'@SUM(1)", "' \t=1+1", "'\ttext", '"\'\rtext"',
      '-12', '普通中文', '"带,""引号\n换行"', '', '',
    ].join('\r\n'))
  } finally {
    globalThis.document = originalDocument
    URL.createObjectURL = originalCreate
    URL.revokeObjectURL = originalRevoke
  }
})

// Execute the page's actual search implementation with controlled API responses.
const pageSource = await readFile(new URL('../src/views/park/search/index.vue', import.meta.url), 'utf8')
const searchSource = pageSource.slice(pageSource.indexOf('let searchGeneration'), pageSource.indexOf('\nconst submit'))
function searchHarness() {
  const pending = []
  const groups = { value: [] }
  const searching = { value: false }
  const searchedKeyword = { value: '' }
  let dispose
  const runSearch = new Function('groups', 'searching', 'searchedKeyword', 'newGroups', 'fetchers', 'onScopeDispose',
    `${compile(searchSource)}; return runSearch`)(groups, searching, searchedKeyword,
    () => [{ key: 'notice', rows: [], total: 0, denied: false }],
    { notice: q => new Promise((resolve, reject) => pending.push({ q, resolve, reject })) },
    fn => { dispose = fn })
  return { runSearch, pending, groups, searching, searchedKeyword, dispose: () => dispose() }
}

test('new search wins even when previous response arrives last', async () => {
  const h = searchHarness()
  const old = h.runSearch('old')
  const latest = h.runSearch('new')
  assert.deepEqual(h.pending.map(request => request.q), ['old', 'new'])
  h.pending[1].resolve({ total: 1, rows: [{ title: 'new' }] })
  await latest
  h.pending[0].resolve({ total: 99, rows: [{ title: 'old' }] })
  await old
  assert.equal(h.searchedKeyword.value, 'new')
  assert.deepEqual(h.groups.value[0].rows, [{ title: 'new' }])
  assert.equal(h.groups.value[0].total, 1)
  assert.equal(h.searching.value, false)
})

test('stale failure cannot stop current loading or mark current results unavailable', async () => {
  const h = searchHarness()
  const old = h.runSearch('old')
  const latest = h.runSearch('new')
  h.pending[0].reject(new Error('old failure'))
  await old
  assert.equal(h.searching.value, true)
  assert.equal(h.groups.value[0].denied, false)
  h.pending[1].resolve({ total: 0, rows: [] })
  await latest
  assert.equal(h.searching.value, false)
})

test('empty keyword clears results and invalidates pending search; disposal ignores completion', async () => {
  const h = searchHarness()
  const pending = h.runSearch('old')
  await h.runSearch('')
  h.pending[0].resolve({ total: 1, rows: [{ title: 'old' }] })
  await pending
  assert.equal(h.searchedKeyword.value, '')
  assert.deepEqual(h.groups.value[0].rows, [])
  assert.equal(h.searching.value, false)
  const next = h.runSearch('next')
  h.dispose()
  h.pending[1].resolve({ total: 1, rows: [{ title: 'next' }] })
  await next
  assert.deepEqual(h.groups.value[0].rows, [])
})

test('notice search sends keyword to server and preserves filtered total beyond one page', async () => {
  const source = pageSource.slice(pageSource.indexOf('  notice: async (q)'), pageSource.indexOf('\n}\n', pageSource.indexOf('  notice: async (q)')))
  const calls = []
  const fetchers = new Function('getNoticeList', 'PAGE_SIZE', 'getDictLabel',
    `${compile(`const fetchers = {${source}\n}`)}; return fetchers`)(async query => {
    calls.push(query)
    return { total: 620, records: [{ id: 501, title: '匹配', type: 'park', status: 'published', publishDate: '2026-01-01' }] }
  }, 5, (_, code) => code)
  const result = await fetchers.notice('匹配')
  assert.deepEqual(calls, [{ keyword: '匹配', page: 1, pageSize: 5 }])
  assert.equal(result.total, 620)
  assert.equal(result.rows[0].id, 501)
})
