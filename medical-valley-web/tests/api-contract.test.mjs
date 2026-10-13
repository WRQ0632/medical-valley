import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'

// 响应字段契约：前端 services/*.ts 中消费接口的 interface 字段，
// 必须逐个存在于后端对应 record 的组件中（后端多出的字段允许，前端消费的不能缺）。
// 防止类似「后端查询少返回一个字段，前端类型却声称存在」的双端漂移。

const MODULES = new URL('../../medical-valley-server/src/main/java/com/medicalvalley/server/modules/', import.meta.url)
const SERVICES = new URL('../src/services/', import.meta.url)

/** 提取 Java record 的组件名（本项目 record 每行一个组件） */
const recordFields = async (path) => {
  const source = await readFile(new URL(path, MODULES), 'utf8')
  const match = source.match(/public record \w+\(\s*([\s\S]*?)\n\s*\)/)
  assert.ok(match, `${path} 应包含 record 定义`)
  return match[1]
    .split('\n')
    .map(line => line.replace(/\/\/.*$/, '').trim().replace(/,$/, ''))
    .filter(line => line.length > 0)
    .map(line => line.split(/\s+/).pop())
}

/** 提取 TS interface 的字段名（忽略注释与可选标记） */
const interfaceFields = async (file, name) => {
  const source = await readFile(new URL(file, SERVICES), 'utf8')
  const match = source.match(new RegExp(`export interface ${name} \\{([\\s\\S]*?)\\n\\}`))
  assert.ok(match, `${file} 应包含 interface ${name}`)
  return [...match[1].matchAll(/^\s*(\w+)\??:/gm)].map(m => m[1])
}

const PAIRS = [
  ['notice.ts', 'NoticeItem', 'notice/NoticeItem.java'],
  ['parking.ts', 'ParkingSpaceItem', 'parking/ParkingSpaceItem.java'],
  ['repair.ts', 'RepairItem', 'repair/RepairItem.java'],
  ['contract.ts', 'ContractItem', 'contract/ContractItem.java'],
  ['apply.ts', 'ApplyItem', 'apply/ApplyItem.java'],
  ['enterprise.ts', 'EnterpriseItem', 'enterprise/EnterpriseItem.java'],
  ['feedback.ts', 'FeedbackItem', 'feedback/FeedbackItem.java'],
  ['admin.ts', 'AdminItem', 'admin/AdminItem.java'],
  ['space.ts', 'SpaceItem', 'space/SpaceItem.java'],
  ['dashboard.ts', 'DashboardOverview', 'dashboard/DashboardOverviewResponse.java'],
  ['dashboard.ts', 'DashboardChartData', 'dashboard/DashboardChartDataResponse.java'],
  ['settlement.ts', 'SettlementApplyItem', 'settlement/SettlementApplyItem.java'],
  ['settlement.ts', 'SettlementContractItem', 'settlement/SettlementContractItem.java'],
  ['settlement.ts', 'SettlementRepairItem', 'settlement/SettlementRepairItem.java'],
  ['settlement.ts', 'SettlementFeedbackItem', 'settlement/SettlementFeedbackItem.java'],
  ['settlement.ts', 'SettlementNoticeItem', 'settlement/SettlementNoticeItem.java'],
  ['settlement.ts', 'SettlementProfile', 'settlement/SettlementProfileItem.java'],
  ['dict.ts', 'DictItem', 'dict/DictItem.java'],
]

test('every field consumed by the frontend exists in the backend record', async () => {
  for (const [file, interfaceName, recordPath] of PAIRS) {
    const tsFields = await interfaceFields(file, interfaceName)
    const javaFields = await recordFields(recordPath)
    assert.ok(tsFields.length > 0, `${file} ${interfaceName} 应解析出字段`)
    for (const field of tsFields) {
      assert.ok(javaFields.includes(field),
        `${file} 的 ${interfaceName}.${field} 在后端 ${recordPath} 中不存在（后端字段：${javaFields.join(', ')}）`)
    }
  }
})
