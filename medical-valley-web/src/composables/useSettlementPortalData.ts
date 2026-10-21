import { ref } from 'vue'
import { getListSummary } from '@/services/listSummary'
import { getSettlementApplyList, getSettlementNoticeList, type SettlementApplyItem } from '@/services/settlement'

export interface SettlementPortalNotice {
  title: string
  date: string
}

export interface SettlementPortalLoadFailure {
  section: string
  error: unknown
}

const asPromise = <T>(request: () => Promise<T>): Promise<T> => Promise.resolve().then(request)

/** 企业工作台汇总卡片、待办和公告数据；各接口独立更新，单项失败不丢弃其他成功结果。 */
export function useSettlementPortalData() {
  const recentApplications = ref<SettlementApplyItem[]>([])
  const notices = ref<SettlementPortalNotice[]>([])
  const applyPending = ref(0)
  const applyProcessing = ref(0)
  const rejectedApply = ref<SettlementApplyItem | null>(null)
  const contractExpiring = ref(0)
  const feedbackReplied = ref(0)
  let requestId = 0

  const loadPortalData = async (): Promise<SettlementPortalLoadFailure[]> => {
    const request = ++requestId
    const loadSection = async <T>(
      section: string,
      load: () => Promise<T>,
      update: (value: T) => void,
    ): Promise<SettlementPortalLoadFailure | null> => {
      try {
        const value = await asPromise(load)
        if (request === requestId) update(value)
        return null
      } catch (error) {
        return { section, error }
      }
    }

    const failures = await Promise.all([
      loadSection('入驻统计', () => getListSummary('apply', 'settlement'), summary => {
        applyPending.value = summary.byStatus.pending ?? 0
        applyProcessing.value = summary.byStatus.processing ?? 0
      }),
      loadSection('合同统计', () => getListSummary('contract', 'settlement'), summary => {
        contractExpiring.value = summary.byStatus.expiring ?? 0
      }),
      loadSection('反馈统计', () => getListSummary('feedback', 'settlement'), summary => {
        feedbackReplied.value = summary.byStatus.replied ?? 0
      }),
      loadSection('申请列表', () => getSettlementApplyList({ page: 1, pageSize: 5 }), page => {
        recentApplications.value = page.records
        rejectedApply.value = page.records.find(item => item.status === 'rejected') ?? null
      }),
      loadSection('公告', () => getSettlementNoticeList({ page: 1, pageSize: 3 }), page => {
        notices.value = page.records.slice(0, 3).map(notice => ({
          title: notice.title,
          date: notice.publishDate,
        }))
      }),
    ])

    if (request !== requestId) return []
    return failures.filter((failure): failure is SettlementPortalLoadFailure => failure !== null)
  }

  return {
    recentApplications,
    notices,
    applyPending,
    applyProcessing,
    rejectedApply,
    contractExpiring,
    feedbackReplied,
    loadPortalData,
  }
}
