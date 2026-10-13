import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import { glob } from 'node:fs/promises'
import { fileURLToPath } from 'node:url'

// 字典契约：前端引用的字典 type/code 必须与 sql/mysql_bootstrap.sql 的 mv_dict 种子数据一致，
// 防止双端字典漂移（前端按 type 拉取选项、按 code 取标签，缺失时静默回退为原始 code）。

const webRoot = fileURLToPath(new URL('..', import.meta.url))
const repoRoot = fileURLToPath(new URL('../..', import.meta.url))

const sql = await readFile(new URL('../../medical-valley-server/sql/mysql_bootstrap.sql', import.meta.url), 'utf8')
const dictRows = new Map() // type -> Set(code)
for (const statement of sql.split(';')) {
  if (!statement.includes('INSERT INTO mv_dict')) continue
  for (const [, type, code] of statement.matchAll(/\(\s*'([^']+)'\s*,\s*'([^']+)'\s*,\s*'[^']*'\s*,\s*\d+\s*\)/g)) {
    if (!dictRows.has(type)) dictRows.set(type, new Set())
    dictRows.get(type).add(code)
  }
}
assert.ok(dictRows.size > 10, `应从建库脚本解析出字典数据，实际 ${dictRows.size} 类`)

const sources = []
for await (const path of glob(['src/**/*.vue', 'src/**/*.ts'], { cwd: webRoot })) {
  sources.push(await readFile(new URL(`../${path}`, import.meta.url), 'utf8'))
}
const text = sources.join('\n')

const usedTypes = new Set([...text.matchAll(/getDict(?:Options|Label)\(\s*'([a-z_]+)'/g)].map(m => m[1]))
const usedPairs = [...text.matchAll(/getDictLabel\(\s*'([a-z_]+)'\s*,\s*'([a-z_]+)'\s*\)/g)].map(m => [m[1], m[2]])

test('every dict type referenced by the frontend exists in mv_dict seed data', () => {
  assert.ok(usedTypes.size > 5, '前端应引用多个字典类型')
  for (const type of usedTypes) {
    assert.ok(dictRows.has(type), `字典类型 ${type} 在 mv_dict 种子数据中不存在`)
  }
})

test('every literal dict (type, code) label lookup exists in mv_dict seed data', () => {
  assert.ok(usedPairs.length > 10, '前端应有多处字面量字典标签查询')
  for (const [type, code] of usedPairs) {
    assert.ok(dictRows.get(type)?.has(code), `字典 ${type}/${code} 在 mv_dict 种子数据中不存在`)
  }
})

// 后端枚举类状态字段的字面量比较（模板/脚本中的 status === 'xxx'）也依赖同一套 code
const STATUS_COMPARISONS = [
  ['apply_status', ['pending', 'processing', 'approved', 'rejected']],
  ['repair_status', ['pending', 'processing', 'completed', 'timeout']],
  ['notice_status', ['published', 'draft', 'offline']],
  ['parking_status', ['occupied', 'idle', 'reserved']],
]

test('status codes compared literally in pages exist in mv_dict seed data', () => {
  for (const [type, codes] of STATUS_COMPARISONS) {
    for (const code of codes) {
      assert.ok(dictRows.get(type)?.has(code), `字典 ${type}/${code} 在 mv_dict 种子数据中不存在`)
    }
  }
})
