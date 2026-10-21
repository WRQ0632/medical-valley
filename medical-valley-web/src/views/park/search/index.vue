<script setup lang="ts">
import '@/styles/park-management.css'
import {
  ElIcon,
} from 'element-plus'

import { onScopeDispose, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { OfficeBuilding, Document, ChatDotSquare, Bell, Search } from '@element-plus/icons-vue'
import { getEnterpriseList } from '@/services/enterprise'
import { getContractList } from '@/services/contract'
import { getRepairList } from '@/services/repair'
import { getNoticeList } from '@/services/notice'
import { getDictLabel } from '@/services/dict'

/** 单条搜索结果 */
interface ResultRow {
  id: number | string
  title: string
  desc: string
}

/** 按模块分组的结果 */
interface ResultGroup {
  key: string
  title: string
  icon: typeof OfficeBuilding
  path: string
  loading: boolean
  denied: boolean
  total: number
  rows: ResultRow[]
}

const route = useRoute()
const router = useRouter()
const keyword = ref('')
const searchedKeyword = ref('')
const searching = ref(false)

const newGroups = (): ResultGroup[] => [
  { key: 'enterprise', title: '企业', icon: OfficeBuilding, path: '/park/enterprise', loading: false, denied: false, total: 0, rows: [] },
  { key: 'contract', title: '合同', icon: Document, path: '/park/contract', loading: false, denied: false, total: 0, rows: [] },
  { key: 'repair', title: '报修', icon: ChatDotSquare, path: '/park/repair', loading: false, denied: false, total: 0, rows: [] },
  { key: 'notice', title: '公告', icon: Bell, path: '/park/notice', loading: false, denied: false, total: 0, rows: [] },
]

const groups = ref<ResultGroup[]>(newGroups())

const PAGE_SIZE = 5

const fetchers: Record<string, (q: string) => Promise<{ total: number; rows: ResultRow[] }>> = {
  enterprise: async (q) => {
    const res = await getEnterpriseList({ keyword: q, page: 1, pageSize: PAGE_SIZE })
    return {
      total: res.total,
      rows: res.records.map((item) => ({
        id: item.id,
        title: item.name,
        desc: `${item.industry} · ${getDictLabel('enterprise_status', item.status)}`,
      })),
    }
  },
  contract: async (q) => {
    const res = await getContractList({ keyword: q, page: 1, pageSize: PAGE_SIZE })
    return {
      total: res.total,
      rows: res.records.map((item) => ({
        id: item.id,
        title: `${item.contractNo} · ${item.enterpriseName}`,
        desc: `${getDictLabel('contract_type', item.contractType)} · 到期 ${item.expireDate} · ${getDictLabel('contract_status', item.status)}`,
      })),
    }
  },
  repair: async (q) => {
    const res = await getRepairList({ keyword: q, page: 1, pageSize: PAGE_SIZE })
    return {
      total: res.total,
      rows: res.records.map((item) => ({
        id: item.id,
        title: `${item.repairNo} · ${item.content}`,
        desc: `${getDictLabel('repair_type', item.type)} · ${getDictLabel('repair_status', item.status)} · ${item.submitTime}`,
      })),
    }
  },
  notice: async (q) => {
    const res = await getNoticeList({ keyword: q, page: 1, pageSize: PAGE_SIZE })
    return {
      total: res.total,
      rows: res.records.map((item) => ({
        id: item.id,
        title: item.title,
        desc: `${getDictLabel('notice_type', item.type)} · ${getDictLabel('notice_status', item.status)} · ${item.publishTime || item.publishDate}`,
      })),
    }
  },
}

let searchGeneration = 0
let disposed = false
onScopeDispose(() => { disposed = true; searchGeneration += 1 })

/** 四组并行；只允许最新关键词的请求更新页面。 */
const runSearch = async (q: string) => {
  const generation = ++searchGeneration
  if (disposed) return
  if (!q) {
    searchedKeyword.value = ''
    groups.value = newGroups()
    searching.value = false
    return
  }
  searching.value = true
  searchedKeyword.value = q
  groups.value = newGroups().map((group) => ({ ...group, loading: true }))
  await Promise.all(groups.value.map(async (group) => {
    try {
      const result = await fetchers[group.key]!(q)
      if (disposed || generation !== searchGeneration) return
      group.total = result.total
      group.rows = result.rows
    } catch {
      // 权限不足（403）或接口异常：该组显示不可用，不伪装为没有结果
      if (!disposed && generation === searchGeneration) group.denied = true
    } finally {
      if (!disposed && generation === searchGeneration) group.loading = false
    }
  }))
  if (!disposed && generation === searchGeneration) searching.value = false
}

const submit = () => {
  const q = keyword.value.trim()
  if (q) {
    void router.push({ path: '/park/search', query: { q } })
  }
}

watch(() => route.query.q, (value) => {
  const q = typeof value === 'string' ? value.trim() : ''
  keyword.value = q
  void runSearch(q)
}, { immediate: true })
</script>

<template>
  <div class="search-page park-management-page">
    <header class="search-page__header management-header">
      <h1>园区搜索</h1>
      <div class="search-page__box">
        <el-icon :size="16"><Search /></el-icon>
        <input
          v-model="keyword"
          type="text"
          placeholder="搜索企业、合同、公告、报修..."
          @keyup.enter="submit"
        />
        <button type="button" class="search-page__go" @click="submit">搜索</button>
      </div>
    </header>

    <p v-if="searchedKeyword" class="search-page__hint">
      “{{ searchedKeyword }}” 的搜索结果
    </p>

    <div v-if="searchedKeyword" class="search-page__groups">
      <section v-for="group in groups" :key="group.key" class="result-group">
        <header class="result-group__header">
          <span class="result-group__icon">
            <el-icon :size="15"><component :is="group.icon" /></el-icon>
          </span>
          <h2>{{ group.title }}</h2>
          <span v-if="!group.loading && !group.denied" class="result-group__total">{{ group.total }} 条</span>
          <button
            v-if="!group.loading && !group.denied && group.total > 0"
            type="button"
            class="result-group__more"
            @click="router.push(group.path)"
          >
            查看全部 →
          </button>
        </header>

        <div v-if="group.loading" class="result-group__state">搜索中...</div>
        <div v-else-if="group.denied" class="result-group__state">暂时无法查看这类数据</div>
        <div v-else-if="group.rows.length === 0" class="result-group__state">没有找到相关记录</div>
        <template v-else>
          <button
            v-for="row in group.rows"
            :key="row.id"
            type="button"
            class="result-row"
            @click="router.push(group.path)"
          >
            <strong>{{ row.title }}</strong>
            <span>{{ row.desc }}</span>
          </button>
        </template>
      </section>
    </div>

    <div v-else class="search-page__empty">
      <el-icon :size="40"><Search /></el-icon>
      <p>搜索企业、合同、公告和报修</p>
    </div>
  </div>
</template>

<style scoped>
.search-page {
  flex-shrink: 0;
  gap: 12px;
  min-height: 0;
}

.search-page__header {
  flex-wrap: wrap;
  margin-bottom: 0;
}

.search-page__header h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
  flex-shrink: 0;
}

.search-page__box {
  flex: 1;
  min-width: 220px;
  max-width: 480px;
  display: flex;
  align-items: center;
  gap: 8px;
  height: 34px;
  padding: 0 4px 0 10px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--bg-secondary);
  color: var(--text-muted);
}

.search-page__box:focus-within {
  border-color: var(--accent);
  box-shadow: 0 0 0 2px var(--accent-soft);
}

.search-page__box input {
  flex: 1;
  min-width: 0;
  border: none;
  outline: none;
  background: transparent;
  font-size: 13px;
  color: var(--text-primary);
}

.search-page__go {
  height: 28px;
  padding: 0 14px;
  border: none;
  border-radius: 8px;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}

.search-page__hint {
  margin: 0;
  font-size: 12px;
  color: var(--text-secondary);
}

.search-page__groups {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px 24px;
}

.result-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
  padding: 0 0 12px;
  border-bottom: 1px solid var(--border);
}

.result-group__header {
  display: flex;
  align-items: center;
  gap: 8px;
}

.result-group__icon {
  width: 26px;
  height: 26px;
  border-radius: 7px;
  background: var(--accent-soft);
  color: var(--accent);
  display: flex;
  align-items: center;
  justify-content: center;
}

.result-group__header h2 {
  margin: 0;
  font-size: 14px;
  font-weight: 700;
  color: var(--text-primary);
}

.result-group__total {
  font-size: 11px;
  color: var(--text-muted);
}

.result-group__more {
  margin-left: auto;
  border: none;
  background: none;
  color: var(--accent);
  font-size: 12px;
  cursor: pointer;
}

.result-group__state {
  padding: 18px 0;
  text-align: center;
  font-size: 12px;
  color: var(--text-muted);
}

.result-row {
  display: flex;
  flex-direction: column;
  gap: 3px;
  width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: 8px;
  background: transparent;
  text-align: left;
  cursor: pointer;
  transition: background 0.15s var(--ease-out);
}

.result-row:hover {
  background: var(--accent-soft);
}

.result-row strong {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.result-row span {
  font-size: 11px;
  color: var(--text-secondary);
}

.search-page__empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  min-height: 220px;
  color: var(--text-muted);
}

.search-page__empty p {
  margin: 0;
  font-size: 13px;
}

@media (max-width: 900px) {
  .search-page__groups {
    grid-template-columns: 1fr;
  }
}
</style>
