import { ElMessage, ElMessageBox } from 'element-plus'
import { h } from 'vue'
import type { ListQuery, ServerPage } from '@/composables/useServerList'
import { fetchAllPages } from '@/utils/exportCsv'

export interface ExportConfirmationDetails {
  resource: string
  scope: string
  sensitiveFields: string
}

const createConfirmationContent = (details: ExportConfirmationDetails & { recordCount: number }) => {
  const fields = details.sensitiveFields.split(/[、，,]/).map((field) => field.trim()).filter(Boolean)

  return h('div', { class: 'export-confirmation' }, [
    h('div', { class: 'export-confirmation__summary' }, [
      h('div', { class: 'export-confirmation__count' }, [
        h('strong', {}, details.recordCount.toLocaleString('zh-CN')),
        h('span', {}, '条'),
      ]),
      h('div', { class: 'export-confirmation__summary-copy' }, [
        h('strong', {}, details.resource),
        h('span', {}, '表格文件将下载到当前设备'),
      ]),
    ]),
    h('section', { class: 'export-confirmation__section' }, [
      h('span', { class: 'export-confirmation__label' }, '导出范围'),
      h('p', { class: 'export-confirmation__scope' }, details.scope),
    ]),
    h('section', { class: 'export-confirmation__section' }, [
      h('span', { class: 'export-confirmation__label' }, '包含信息'),
      h('div', { class: 'export-confirmation__fields' }, fields.map((field) =>
        h('span', { class: 'export-confirmation__field' }, field),
      )),
    ]),
    h('div', { class: 'export-confirmation__notice' }, [
      h('span', { class: 'export-confirmation__notice-label' }, '提醒'),
      h('span', {}, '请确认有权限导出，并妥善保管文件'),
    ]),
  ])
}

/** 确认将数据导出到当前设备；取消或关闭弹窗时返回 false。 */
export const confirmCsvExport = async (details: ExportConfirmationDetails & { recordCount: number }) => {
  if (details.recordCount <= 0) {
    ElMessage({ message: `当前范围没有可导出的${details.resource}`, type: 'info', plain: true })
    return false
  }

  try {
    await ElMessageBox.confirm(createConfirmationContent(details), '确认导出', {
      confirmButtonText: '确认导出',
      cancelButtonText: '取消',
      closeOnClickModal: false,
      distinguishCancelAndClose: true,
      customClass: 'export-confirm-message-box',
    })
    return true
  } catch {
    return false
  }
}

/** 先按导出筛选条件查询记录数，确认后才拉取所有分页数据。 */
export const confirmAndFetchAllPages = async <T>(
  fetchPage: (query: ListQuery) => Promise<ServerPage<T>>,
  filters: ListQuery,
  details: ExportConfirmationDetails,
): Promise<T[] | null> => {
  const { total } = await fetchPage({ ...filters, page: 1, pageSize: 1 })
  if (!await confirmCsvExport({ ...details, recordCount: total })) return null
  return fetchAllPages(fetchPage, filters)
}
