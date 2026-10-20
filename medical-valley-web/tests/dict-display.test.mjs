import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import ts from 'typescript'
import * as vue from 'vue'

const source = (await readFile(new URL('../src/services/dict.ts', import.meta.url), 'utf8'))
  .replace("import { requestData } from '@/api/http'", 'const requestData = () => mockRequest()')
const compiled = ts.transpileModule(source, {
  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS },
}).outputText

function fixture(response, mockRequest = async () => response) {
  const context = { exports: {}, mockRequest, require: name => {
    if (name === 'vue') return vue
    throw new Error(`Unexpected import: ${name}`)
  } }
  vm.runInNewContext(compiled, context)
  return context.exports
}

test('old dictionary labels display consistently without changing cached payload or codes', async () => {
  const response = {
    repair_type: [{ type: 'repair_type', code: 'water', label: '水管维修', sortOrder: 1 }],
    feedback_type: [{ type: 'feedback_type', code: 'facility', label: '设施问题', sortOrder: 1 }],
    space_status: [{ type: 'space_status', code: 'reserved', label: '已预约', sortOrder: 2 }],
  }
  const f = fixture(response)
  await f.loadAllDicts()
  for (const [type, code, label] of [
    ['repair_type', 'water', '水电维修'],
    ['feedback_type', 'facility', '设施建议'],
    ['space_status', 'reserved', '已预留'],
  ]) {
    const option = f.getDictOptions(type)[0]
    assert.equal(f.getDictLabel(type, code), label)
    assert.equal(option.label, label)
    assert.equal(option.code, code)
    assert.equal(option.sortOrder, response[type][0].sortOrder)
    assert.notEqual(option, response[type][0])
  }
  assert.equal(response.repair_type[0].label, '水管维修')
  assert.equal(response.feedback_type[0].label, '设施问题')
  f.getDictOptions('repair_type')[0].label = '临时文字'
  assert.equal(f.getDictLabel('repair_type', 'water'), '水电维修')
})

const dictionaryPages = [
  'views/settlement/repair/index.vue', 'views/settlement/feedback/index.vue',
  'views/park/enterprise/index.vue', 'views/park/repair/index.vue', 'views/park/feedback/index.vue',
  'composables/useContractManagement.ts',
]

for (const page of dictionaryPages) {
  test(`slow dictionary response updates existing options in ${page}`, async () => {
    let resolve
    const pending = new Promise(done => { resolve = done })
    const f = fixture(null, () => pending)
    const loading = f.loadAllDicts()
    const source = await readFile(new URL(`../src/${page}`, import.meta.url), 'utf8')
    const script = page.endsWith('.vue') ? source.match(/<script[^>]*>([\s\S]*?)<\/script>/)[1] : source
    const ast = ts.createSourceFile(page, script, ts.ScriptTarget.Latest, true, ts.ScriptKind.TS)
    const statements = []
    const names = []
    const visit = node => {
      if (ts.isVariableStatement(node) && node.declarationList.declarations.some(d =>
        ['statusOptions', 'typeOptions'].includes(d.name.getText(ast)))) {
        statements.push(node.getText(ast))
        names.push(...node.declarationList.declarations.map(d => d.name.getText(ast)))
      }
      ts.forEachChild(node, visit)
    }
    visit(ast)
    assert.ok(names.length, 'execute the actual page option declarations')
    const context = { computed: vue.computed, getDictOptions: f.getDictOptions }
    vm.runInNewContext(`${statements.join('\n')}\nglobalThis.options = {${names.join(',')}}`, context)
    for (const options of Object.values(context.options)) {
      assert.equal(vue.unref(options).some(item => item.value === 'loaded'), false)
    }
    const types = ['repair_status', 'repair_type', 'feedback_status', 'feedback_type', 'enterprise_status', 'contract_status', 'contract_type']
    resolve(Object.fromEntries(types.map(type => [type, [{ type, code: 'loaded', label: '已加载', sortOrder: 1 }]])))
    await loading
    for (const [name, options] of Object.entries(context.options)) {
      assert.equal(vue.unref(options).some(item => item.value === 'loaded'), true, `${name} must recover without remounting`)
    }
  })
}

test('concurrent loads share one request and failures can be retried', async () => {
  let calls = 0
  let reject
  const failed = new Promise((_resolve, fail) => { reject = fail })
  const f = fixture(null, () => ++calls === 1 ? failed : Promise.resolve({
    repair_type: [{ type: 'repair_type', code: 'water', label: '水电维修', sortOrder: 1 }],
  }))
  const first = f.loadAllDicts()
  const second = f.loadAllDicts()
  const settled = Promise.allSettled([first, second])
  assert.equal(calls, 1)
  assert.equal(f.dictLoading.value, true)
  reject(new Error('test unavailable'))
  assert.equal((await settled).every(result => result.status === 'rejected'), true)
  assert.equal(f.dictLoading.value, false)
  assert.ok(f.dictError.value)
  await f.loadAllDicts()
  assert.equal(calls, 2)
  assert.equal(f.dictLoading.value, false)
  assert.equal(f.dictError.value, '')
  assert.equal(f.getDictOptions('repair_type').length, 1)
  await f.loadAllDicts()
  assert.equal(calls, 2, 'successful cache is reused')
})

test('dictionary labels already consumed by computed state update when loading finishes', async () => {
  let resolve
  const f = fixture(null, () => new Promise(done => { resolve = done }))
  const label = vue.computed(() => f.getDictLabel('repair_type', 'water'))
  assert.equal(label.value, 'water')
  const loading = f.loadAllDicts()
  resolve({ repair_type: [{ type: 'repair_type', code: 'water', label: '水管维修', sortOrder: 1 }] })
  await loading
  assert.equal(label.value, '水电维修')
})

test('unknown dictionary entries and missing cache retain existing fallback behavior', async () => {
  const f = fixture({ custom: [{ type: 'custom', code: 'new', label: '自定义名称', sortOrder: 7 }] })
  assert.equal(f.getDictLabel('repair_type', 'water'), 'water')
  assert.equal(f.getDictOptions('repair_type').length, 0)
  await f.loadAllDicts()
  assert.equal(f.getDictLabel('custom', 'new'), '自定义名称')
  assert.equal(f.getDictLabel('custom', 'unknown'), 'unknown')
  assert.equal(f.getDictOptions('missing').length, 0)
})
