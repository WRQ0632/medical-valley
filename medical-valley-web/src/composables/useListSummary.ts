import { onScopeDispose, ref } from 'vue'
import { emptyListSummary, getListSummary } from '@/services/listSummary'

/**
 * 加载资源全量统计，与当前页和筛选条件独立；调用方负责首次reload。
 * 较早请求和组件卸载后的响应不会覆盖当前状态。失败保留上次成功值，须结合error展示。
 */
export function useListSummary(resource: string, scope: 'park' | 'settlement' = 'park') {
  const summary = ref(emptyListSummary())
  const loading = ref(true)
  const error = ref('')
  let generation = 0
  let disposed = false
  const reload = async () => {
    const request = ++generation
    loading.value = true
    error.value = ''
    try {
      const result = await getListSummary(resource, scope)
      if (!disposed && request === generation) summary.value = result
    } catch (cause) {
      if (!disposed && request === generation) error.value = cause instanceof Error ? cause.message : '加载全量统计失败'
    } finally {
      if (!disposed && request === generation) loading.value = false
    }
  }
  onScopeDispose(() => { disposed = true; generation++ })
  return { summary, loading, error, reload }
}
