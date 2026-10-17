import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import ts from 'typescript'

const source = (await readFile(new URL('../src/services/dict.ts', import.meta.url), 'utf8'))
  .replace("import { requestData } from '@/api/http'", 'const requestData = async () => response')
const compiled = ts.transpileModule(source, {
  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS },
}).outputText

function fixture(response) {
  const context = { exports: {}, response }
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

test('unknown dictionary entries and missing cache retain existing fallback behavior', async () => {
  const f = fixture({ custom: [{ type: 'custom', code: 'new', label: '自定义名称', sortOrder: 7 }] })
  assert.equal(f.getDictLabel('repair_type', 'water'), 'water')
  assert.equal(f.getDictOptions('repair_type').length, 0)
  await f.loadAllDicts()
  assert.equal(f.getDictLabel('custom', 'new'), '自定义名称')
  assert.equal(f.getDictLabel('custom', 'unknown'), 'unknown')
  assert.equal(f.getDictOptions('missing').length, 0)
})
