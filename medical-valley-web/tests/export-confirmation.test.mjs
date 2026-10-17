import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import ts from 'typescript'

const source = (await readFile(new URL('../src/utils/exportConfirmation.ts', import.meta.url), 'utf8'))
  .replace("import { ElMessage, ElMessageBox } from 'element-plus'", `
    const ElMessage = (...args) => events.push(['message', args])
    const ElMessageBox = { confirm: async (...args) => {
      events.push(['confirm', args])
      if (!confirmationAccepted) throw new Error('cancel')
    } }
  `)
  .replace("import { h } from 'vue'", `
    const h = (type, props, children) => ({ type, props, children })
  `)
  .replace("import type { ListQuery, ServerPage } from '@/composables/useServerList'", '')
  .replace("import { fetchAllPages } from '@/utils/exportCsv'", `
    const fetchAllPages = async (...args) => {
      events.push(['fetchAllPages', args])
      return ['all-records']
    }
  `)
const compiled = ts.transpileModule(source, {
  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS },
}).outputText

function fixture(confirmationAccepted = true) {
  const events = []
  const context = { exports: {}, events, confirmationAccepted }
  vm.runInNewContext(compiled, context)
  return { ...context, events }
}

function vnodeText(node) {
  if (typeof node === 'string') return node
  if (Array.isArray(node)) return node.map(vnodeText).join(' ')
  if (node && typeof node === 'object') return vnodeText(node.children)
  return ''
}

const details = {
  resource: '企业记录',
  scope: '当前筛选结果',
  sensitiveFields: '联系人和联系电话',
}

test('confirmed list export counts one row before confirmation and loads all rows only after', async () => {
  const f = fixture()
  const fetchPage = async query => {
    f.events.push(['count', query])
    return { total: 37, records: ['count-only-row'] }
  }
  const filters = { keyword: '医疗', status: 'active' }

  const result = await f.exports.confirmAndFetchAllPages(fetchPage, filters, details)

  assert.deepEqual(Array.from(result), ['all-records'])
  assert.deepEqual(f.events.map(([name]) => name), ['count', 'confirm', 'fetchAllPages'])
  assert.deepEqual({ ...f.events[0][1] }, { ...filters, page: 1, pageSize: 1 })
  const [content, title, options] = f.events[1][1]
  const contentText = vnodeText(content)
  assert.equal(title, '确认导出')
  assert.equal(options.customClass, 'export-confirm-message-box')
  assert.match(contentText, /37/)
  assert.match(contentText, /企业记录/)
  assert.match(contentText, /导出范围/)
  assert.match(contentText, /联系人和联系电话/)
  assert.match(contentText, /当前设备/)
  assert.match(contentText, /有权限导出/)
})

test('canceling the dialog never fetches all pages', async () => {
  const f = fixture(false)
  const fetchPage = async () => ({ total: 37, records: ['count-only-row'] })

  const result = await f.exports.confirmAndFetchAllPages(fetchPage, {}, details)

  assert.equal(result, null)
  assert.deepEqual(f.events.map(([name]) => name), ['confirm'])
})

test('empty result shows an informational message without opening a dialog or exporting', async () => {
  const f = fixture()
  const fetchPage = async () => ({ total: 0, records: [] })

  const result = await f.exports.confirmAndFetchAllPages(fetchPage, {}, details)

  assert.equal(result, null)
  assert.deepEqual(f.events.map(([name]) => name), ['message'])
})
