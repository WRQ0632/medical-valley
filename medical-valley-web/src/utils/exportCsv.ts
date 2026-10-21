import type { ListQuery, ServerPage } from '@/composables/useServerList'

/** 循环拉取当前筛选条件下的全部记录（每页 500 条，与服务端分页边界一致），供导出使用 */
export const fetchAllPages = async <T>(
  fetchPage: (query: ListQuery) => Promise<ServerPage<T>>,
  filters: ListQuery,
): Promise<T[]> => {
  const all: T[] = []
  let page = 1
  for (;;) {
    const result = await fetchPage({ ...filters, page, pageSize: 500 })
    all.push(...result.records)
    if (all.length >= result.total || result.records.length === 0) {
      break
    }
    page += 1
  }
  return all
}

/**
 * CSV 导出：生成带 BOM 的 UTF-8 CSV（Excel 打开中文不乱码）并触发浏览器下载。
 * 数据全部来自当前列表筛选条件下的服务端全量结果，不包含界面未展示的数据。
 */
export const exportCsv = (
  filename: string,
  headers: string[],
  rows: (string | number | null | undefined)[][],
) => {
  const escapeCell = (value: string | number | null | undefined) => {
    let text = value === null || value === undefined ? '' : String(value)
    // 用户文本不能被电子表格解释成公式；数值（含负数）保持数值语义。
    let prefix = 0
    while (prefix < text.length && (text.charCodeAt(prefix) <= 32 || /\s/.test(text[prefix]!))) prefix += 1
    if (typeof value === 'string' && (/^[=+@-]/.test(text.slice(prefix)) || /^[\t\r\n]/.test(text))) {
      text = `'${text}`
    }
    return /[",\n\r]/.test(text) ? `"${text.replace(/"/g, '""')}"` : text
  }
  const lines = [headers, ...rows].map((row) => row.map(escapeCell).join(','))
  const blob = new Blob(['﻿' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  link.click()
  URL.revokeObjectURL(url)
}
