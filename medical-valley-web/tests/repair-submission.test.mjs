import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'
const source = await readFile(new URL('../src/utils/repairSubmission.ts', import.meta.url), 'utf8')
const compiled = ts.transpileModule(source, { compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.ESNext } }).outputText
const { createRepairSubmission, createManagedRepairSubmission } = await import(`data:text/javascript;base64,${Buffer.from(compiled).toString('base64')}`)

test('network failure retry uses original key for unchanged normalized repair draft', () => {
  let next = 0
  const submission = createRepairSubmission(() => `request-${++next}`)
  const draft = { repairType: 'ac', content: '故障', reporter: '测试', phone: '13800000000' }
  const initial = submission.prepare(draft)
  // 模拟服务器已成功但响应丢失：客户端不 reset，再次发送相同业务内容。
  const retry = submission.prepare({ ...draft, content: ' 故障 ' })
  assert.equal(initial.requestId, retry.requestId)
  assert.equal(next, 1)
  const changed = submission.prepare({ ...draft, content: '另一故障' })
  assert.notEqual(changed.requestId, retry.requestId)
  submission.reset()
  assert.notEqual(submission.prepare(draft).requestId, initial.requestId)
})

test('management form keeps its key on retry and changes key for changed business fields', () => {
  let next = 0
  const submission = createManagedRepairSubmission(() => `request-${++next}`)
  const draft = { type: 'ac', content: '故障', submitTime: '2026-10-13 10:00', expectedRevision: 0 }
  assert.equal(submission.prepare(draft).requestId, submission.prepare({ ...draft }).requestId)
  assert.notEqual(submission.prepare({ ...draft, submitTime: '2026-10-13 11:00' }).requestId, 'request-1')
  submission.reset()
  assert.equal(submission.prepare(draft).requestId, 'request-3')
})
