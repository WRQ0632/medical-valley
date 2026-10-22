import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'
const source = await readFile(new URL('../src/utils/passwordPolicy.ts', import.meta.url), 'utf8')
const compiled = ts.transpileModule(source, { compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.ES2022 } }).outputText
const { newPasswordError } = await import(`data:text/javascript;base64,${Buffer.from(compiled).toString('base64')}`)

test('新密码按code point计数，支持内部空格及Unicode，不截断补充平面字符', () => {
  for (const length of [15, 128]) assert.equal(newPasswordError('🙂'.repeat(length)), null)
  for (const length of [14, 129]) assert.ok(newPasswordError('🙂'.repeat(length)))
  assert.equal(newPasswordError('A long pass phrase'), null)
  assert.ok(newPasswordError(' A long pass phrase'))
  for (const space of ['\u2003', '\u00a0', '\ufeff', '\u0001']) {
    assert.ok(newPasswordError(`A long pass phrase${space}`))
  }
  assert.ok(newPasswordError('account-is-long-enough', 'ACCOUNT-IS-LONG-ENOUGH'))
})
