import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import ts from 'typescript'
import { computed } from 'vue'

const source = await readFile(new URL('../src/composables/useContractManagement.ts', import.meta.url), 'utf8')
const compiled = ts.transpileModule(source, {
  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS },
}).outputText

const contract = {
  id: 12,
  contractNo: 'HT-012',
  enterpriseId: 7,
  enterpriseName: '医疗智谷企业',
  contractType: 'lease',
  signingDate: '2026-01-01',
  expireDate: '2027-01-01',
  status: 'active',
  amount: 120000,
}

function fixture() {
  const calls = []
  const messages = []
  let confirmation = Promise.resolve()
  let listReloads = 0
  let summaryReloads = 0
  const ref = value => ({ value })
  const reactive = value => value
  const summary = {
    summary: ref({ total: 1, amount: 120000, byStatus: { active: 1 }, byType: { lease: 1 } }),
    loading: ref(false), error: ref(''), reload: async () => { summaryReloads++ },
  }
  const list = {
    records: ref([contract]), total: ref(1), currentPage: ref(1), pageSize: ref(10),
    loading: ref(false), error: ref(''), reload: async () => { listReloads++ },
  }
  const ElMessage = message => messages.push(message)
  ElMessage.error = message => messages.push({ message, type: 'error' })
  const ElMessageBox = { confirm: () => confirmation }
  const services = {
    createContract: async payload => calls.push(['create', JSON.parse(JSON.stringify(payload))]),
    updateContract: async (id, payload) => calls.push(['update', id, JSON.parse(JSON.stringify(payload))]),
    deleteContract: async id => calls.push(['delete', id]),
    getContractList: async () => ({ total: 0, records: [] }),
    getContractAmountTrend: async () => ({ months: [], amounts: [] }),
    getExpiringContracts: async () => ({ total: 0, records: [] }),
    getEnterpriseList: async () => ({ total: 1, records: [{ id: 7, name: '医疗智谷企业' }] }),
  }
  const context = {
    exports: {},
    require: name => {
      if (name === 'vue') return { ref, reactive, computed }
      if (name === 'element-plus') return { ElMessage, ElMessageBox }
      if (name === '@/composables/useServerList') return { useServerList: () => list }
      if (name === '@/composables/useListSummary') return { useListSummary: () => summary }
      if (name === '@/services/contract') return services
      if (name === '@/services/enterprise') return { getEnterpriseList: services.getEnterpriseList }
      if (name === '@/services/dict') return { getDictLabel: (_type, value) => value, getDictOptions: () => [] }
      if (name === '@/utils/exportCsv') return { exportCsv: () => {} }
      if (name === '@/utils/exportConfirmation') return { confirmAndFetchAllPages: async () => [] }
      if (name === '@/utils/date') return { getLocalToday: () => '2026-10-16' }
      throw new Error(`Unexpected import: ${name}`)
    },
  }
  vm.runInNewContext(compiled, context)
  return {
    page: context.exports.useContractManagement(),
    calls,
    messages,
    setConfirmation: value => { confirmation = value },
    getReloadCounts: () => ({ listReloads, summaryReloads }),
  }
}

function validForm(page) {
  Object.assign(page.contractForm, {
    contractNo: 'HT-NEW',
    enterpriseId: 7,
    contractType: 'lease',
    signingDate: '2026-01-01',
    expireDate: '2027-01-01',
    status: 'active',
    amount: 120000,
  })
}

test('合同表单校验在无效输入时阻止创建', async () => {
  const { page, calls, messages } = fixture()
  page.dialogMode.value = 'create'
  Object.assign(page.contractForm, {
    contractNo: 'HT-NEW', enterpriseId: 7, signingDate: '2026-05-01',
    expireDate: '2026-04-30', amount: 100,
  })

  assert.equal(page.validateContractForm(), '到期日期不能早于签订日期')
  await page.submitContract()

  assert.deepEqual(calls, [])
  assert.equal(messages[0].message, '到期日期不能早于签订日期')
  assert.equal(page.dialogVisible.value, false)
})

test('新建合同成功后关闭表单并刷新列表与统计', async () => {
  const { page, calls, messages, getReloadCounts } = fixture()
  page.dialogMode.value = 'create'
  page.dialogVisible.value = true
  validForm(page)

  await page.submitContract()

  assert.deepEqual(calls, [['create', {
    contractNo: 'HT-NEW', enterpriseId: 7, contractType: 'lease', signingDate: '2026-01-01',
    expireDate: '2027-01-01', status: 'active', amount: 120000,
  }]])
  assert.equal(page.dialogVisible.value, false)
  assert.equal(page.submitting.value, false)
  assert.deepEqual(getReloadCounts(), { listReloads: 1, summaryReloads: 1 })
  assert.equal(messages[0].message, '合同已添加')
})

test('编辑合同保留记录编号并提交修改后的字段', async () => {
  const { page, calls } = fixture()
  await page.openContractDialog('edit', contract)
  page.contractForm.amount = 180000

  await page.submitContract()

  assert.deepEqual(calls, [['update', 12, {
    contractNo: 'HT-012', enterpriseId: 7, contractType: 'lease', signingDate: '2026-01-01',
    expireDate: '2027-01-01', status: 'active', amount: 180000,
  }]])
  assert.equal(page.dialogVisible.value, false)
})

test('确认删除合同后调用删除并刷新；取消确认不删除', async () => {
  const confirmed = fixture()
  await confirmed.page.handleAction('删除', contract)
  assert.deepEqual(confirmed.calls, [['delete', 12]])
  assert.deepEqual(confirmed.getReloadCounts(), { listReloads: 1, summaryReloads: 1 })

  const cancelled = fixture()
  cancelled.setConfirmation(Promise.reject('cancel'))
  await cancelled.page.handleAction('删除', contract)
  assert.deepEqual(cancelled.calls, [])
  assert.deepEqual(cancelled.getReloadCounts(), { listReloads: 0, summaryReloads: 0 })
})
