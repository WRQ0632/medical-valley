import { computed, onScopeDispose, ref, shallowRef, watch } from 'vue'

export interface ListQuery {
  page?: number
  pageSize?: number
  keyword?: string
  status?: string
  type?: string
  role?: string
  department?: string
  range?: string
  building?: string
  area?: string
}
export interface ServerPage<T> { total: number; records: T[] }

/** 筛选与分页交给服务器，records仅代表当前页，不能用它计算全量统计。
 * 以请求序号和作用域销毁标记丢弃旧结果（不取消底层网络请求）。
 * 删除后页码越界时改到末页，由页码watch重新取数；调用方负责首次reload。
 */
export function useServerList<T>(fetchPage: (query: ListQuery) => Promise<ServerPage<T>>,
  filters: () => ListQuery = () => ({}), pageSize = 20) {
  const records = shallowRef<T[]>([])
  const total = ref(0)
  const currentPage = ref(1)
  const loading = ref(false)
  const error = ref('')
  const totalPages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))
  let generation = 0
  let disposed = false
  const reload = async () => {
    const request = ++generation
    records.value = []
    loading.value = true
    error.value = ''
    try {
      const page = await fetchPage({ ...filters(), page: currentPage.value, pageSize })
      if (disposed || request !== generation) return
      total.value = page.total
      const lastPage = Math.max(1, Math.ceil(page.total / pageSize))
      if (currentPage.value > lastPage) { currentPage.value = lastPage; return }
      records.value = page.records
    } catch (cause) {
      if (disposed || request !== generation) return
      total.value = 0
      error.value = cause instanceof Error ? cause.message : '加载列表失败'
    } finally {
      if (!disposed && request === generation) loading.value = false
    }
  }
  watch(currentPage, () => { void reload() }, { flush: 'sync' })
  watch(() => JSON.stringify(filters()), () => {
    if (currentPage.value !== 1) currentPage.value = 1
    else void reload()
  }, { flush: 'sync' })
  onScopeDispose(() => { disposed = true; generation++ })
  return { records, total, currentPage, totalPages, loading, error, reload, pageSize }
}

export function listQueryString(query: ListQuery = {}): string {
  const params = new URLSearchParams()
  for (const [name, value] of Object.entries(query)) {
    // status='all' 需透传：公告等接口以后端缺省值表示“仅已发布”，全部状态必须显式传 all
    if (value !== undefined && value !== '' && (value !== 'all' || name === 'keyword' || name === 'status')) params.set(name, String(value))
  }
  const encoded = params.toString()
  return encoded ? `?${encoded}` : ''
}
