import { test } from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import { createRequire } from 'node:module'
import ts from 'typescript'

const require = createRequire(import.meta.url)
const source = await readFile(new URL('../src/composables/useSettlementPortalData.ts', import.meta.url), 'utf8')
const compiled = ts.transpileModule(source, {
  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.CommonJS },
}).outputText

const summary = byStatus => ({ byStatus, total: 0, amount: 0, nearExpiryCount: 0, todayLoginCount: 0, byType: {} })
const applyPage = (records = []) => ({ records, total: records.length, page: 1, pageSize: 5, totalPages: 1 })
const noticePage = (records = []) => ({ records, total: records.length, page: 1, pageSize: 3, totalPages: 1 })

const createPortal = services => {
  const moduleRequire = name => {
    if (name === 'vue') return require('vue')
    if (name === '@/services/listSummary') return { getListSummary: services.getListSummary }
    if (name === '@/services/settlement') return {
      getSettlementApplyList: services.getSettlementApplyList,
      getSettlementNoticeList: services.getSettlementNoticeList,
    }
    throw new Error(`Unexpected module: ${name}`)
  }
  const context = { exports: {}, require: moduleRequire }
  vm.runInNewContext(compiled, context)
  return context.exports.useSettlementPortalData()
}

const deferred = () => {
  let resolve
  let reject
  const promise = new Promise((done, fail) => { resolve = done; reject = fail })
  return { promise, resolve, reject }
}

test('工作台部分接口失败时保留其他成功数据，并保留失败区域的旧数据', async () => {
  let feedbackCalls = 0
  let refresh = false
  const delayedFeedback = deferred()
  const portal = createPortal({
    getListSummary: async resource => {
      if (resource === 'feedback') {
        feedbackCalls++
        if (refresh) return delayedFeedback.promise
        return summary({ replied: 4 })
      }
      if (resource === 'apply') return summary(refresh ? { pending: 5, processing: 2 } : { pending: 2, processing: 1 })
      return summary({ expiring: refresh ? 6 : 3 })
    },
    getSettlementApplyList: async () => applyPage([
      { id: 1, status: 'rejected', reason: '请补充材料' },
    ]),
    getSettlementNoticeList: () => {
      if (refresh) throw new Error('公告服务暂不可用')
      return Promise.resolve(noticePage([
        { title: '公告一', publishDate: '2026-10-17' },
      ]))
    },
  })

  assert.deepEqual(Array.from(await portal.loadPortalData(), failure => failure.section), [])
  assert.equal(portal.applyPending.value, 2)
  assert.equal(portal.applyProcessing.value, 1)
  assert.equal(portal.feedbackReplied.value, 4)

  refresh = true
  const refreshing = portal.loadPortalData()
  await new Promise(resolve => setImmediate(resolve))

  // 反馈统计仍在等待时，其他成功接口应已更新。
  assert.equal(portal.applyPending.value, 5)
  assert.equal(portal.contractExpiring.value, 6)
  assert.equal(portal.rejectedApply.value.id, 1)

  delayedFeedback.reject(new Error('反馈统计服务暂不可用'))
  const failures = await refreshing

  assert.deepEqual(Array.from(failures, failure => failure.section), ['反馈统计', '公告'])
  assert.equal(portal.applyPending.value, 5)
  assert.equal(portal.applyProcessing.value, 2)
  assert.equal(portal.contractExpiring.value, 6)
  assert.equal(portal.feedbackReplied.value, 4)
  assert.equal(portal.rejectedApply.value.id, 1)
  assert.deepEqual(Array.from(portal.notices.value, item => ({ ...item })), [
    { title: '公告一', date: '2026-10-17' },
  ])
  assert.equal(feedbackCalls, 2)
})

test('较早的工作台请求迟到时不能覆盖较新的结果', async () => {
  const firstSummaries = {
    apply: deferred(),
    contract: deferred(),
    feedback: deferred(),
  }
  const callCounts = { apply: 0, contract: 0, feedback: 0 }
  let applyCalls = 0
  let noticeCalls = 0
  const portal = createPortal({
    getListSummary: resource => {
      callCounts[resource]++
      if (callCounts[resource] === 1) return firstSummaries[resource].promise
      if (resource === 'apply') return Promise.resolve(summary({ pending: 9 }))
      if (resource === 'contract') return Promise.resolve(summary({ expiring: 9 }))
      return Promise.resolve(summary({ replied: 9 }))
    },
    getSettlementApplyList: () => {
      applyCalls++
      return applyCalls === 1
        ? firstApply.promise
        : Promise.resolve(applyPage([{ id: 9, status: 'approved', reason: null }]))
    },
    getSettlementNoticeList: () => {
      noticeCalls++
      return noticeCalls === 1
        ? firstNotices.promise
        : Promise.resolve(noticePage([{ title: '新公告', publishDate: '2026-10-17' }]))
    },
  })
  const firstApply = deferred()
  const firstNotices = deferred()

  const oldRequest = portal.loadPortalData()
  await portal.loadPortalData()
  firstSummaries.apply.resolve(summary({ pending: 1 }))
  firstSummaries.contract.resolve(summary({ expiring: 1 }))
  firstSummaries.feedback.resolve(summary({ replied: 1 }))
  firstApply.resolve(applyPage([{ id: 1, status: 'rejected', reason: '旧结果' }]))
  firstNotices.resolve(noticePage([{ title: '旧公告', publishDate: '2026-10-16' }]))
  await oldRequest

  assert.equal(portal.applyPending.value, 9)
  assert.equal(portal.contractExpiring.value, 9)
  assert.equal(portal.feedbackReplied.value, 9)
  assert.equal(portal.recentApplications.value[0].id, 9)
  assert.equal(portal.notices.value[0].title, '新公告')
})
