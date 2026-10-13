<script setup lang="ts">
import { useServerList } from '@/composables/useServerList'
import { useListSummary } from '@/composables/useListSummary'

import { computed, onMounted } from 'vue'
import {
  OfficeBuilding,
  Clock,
  CircleCheck,
  Warning,
} from '@element-plus/icons-vue'
import { getSettlementContractList, type SettlementContractItem } from '@/services/settlement'
import { getDictLabel } from '@/services/dict'

const { records: contractRecords, total, currentPage, pageSize, loading, error: listError, reload } =
  useServerList<SettlementContractItem>(getSettlementContractList, () => ({}), 20)

// 颜色/图标为展示属性保留在前端；文案统一走字典，与管理端同源
const statusMeta: Record<string, { color: string; icon: typeof Clock }> = {
  active: { color: 'var(--success)', icon: CircleCheck },
  expiring: { color: 'var(--warning)', icon: Clock },
  expired: { color: 'var(--danger)', icon: Warning },
}
const statusColor = (status: string) => statusMeta[status]?.color
const statusIcon = (status: string) => statusMeta[status]?.icon
const statusLabel = (status: string) => getDictLabel('contract_status', status)

const { summary, loading: summaryLoading, error: summaryError, reload: loadSummary } = useListSummary('contract', 'settlement')

const stats = computed(() => [
  { label: '全部合同', value: summary.value.total, color: 'var(--accent)' },
  { label: getDictLabel('contract_status', 'active'), value: (summary.value.byStatus['active'] ?? 0), color: 'var(--success)' },
  { label: getDictLabel('contract_status', 'expiring'), value: (summary.value.byStatus['expiring'] ?? 0), color: 'var(--warning)' },
  { label: getDictLabel('contract_status', 'expired'), value: (summary.value.byStatus['expired'] ?? 0), color: 'var(--danger)' },
])

const contractTypeLabel = (type: string) => getDictLabel('contract_type', type)

const loadContracts = async () => { await Promise.all([reload(), loadSummary()]) }

onMounted(() => {
  void loadContracts()
})
</script>

<template>
  <div class="apply">
    <header class="apply-header">
      <div class="apply-header__left">
        <h1>我的合同</h1>
        <p>查看已签署的合同及状态</p>
      </div>
    </header>

    <section v-if="!summaryLoading && !summaryError" class="stats-row">
      <div
        v-for="stat in stats"
        :key="stat.label"
        class="stat-card"
        :style="{ '--stat-color': stat.color }"
      >
        <div class="stat-card__value">{{ stat.value }}</div>
        <div class="stat-card__label">{{ stat.label }}</div>
      </div>
    </section>

    <section class="apply-list" v-loading="loading">
      <div class="list-header">
        <h3>合同记录</h3>
      </div>

      <div class="apply-table">
        <table>
          <thead>
            <tr>
              <th>合同编号</th>
              <th>企业名称</th>
              <th>合同类型</th>
              <th>签署日期</th>
              <th>到期日期</th>
              <th>合同金额</th>
              <th>状态</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in contractRecords" :key="item.id">
              <td>
                <span class="apply-no">{{ item.contractNo }}</span>
              </td>
              <td>{{ item.enterpriseName }}</td>
              <td>{{ contractTypeLabel(item.contractType) }}</td>
              <td>{{ item.signingDate }}</td>
              <td>{{ item.expireDate }}</td>
              <td>¥{{ item.amount?.toLocaleString() }}</td>
              <td>
                <span class="status-tag" :style="{ '--tag-color': statusColor(item.status) }">
                  <el-icon :size="12"><component :is="statusIcon(item.status)" /></el-icon>
                  {{ statusLabel(item.status) }}
                </span>
              </td>
            </tr>
          </tbody>
        </table>

        <div v-if="contractRecords.length === 0" class="empty-state">
          <el-icon :size="48"><OfficeBuilding /></el-icon>
          <p>暂无合同记录</p>
        </div>
      </div>
    </section>
    <el-alert v-if="listError" :title="listError" type="error" :closable="false" />
    <el-pagination v-model:current-page="currentPage" :page-size="pageSize" :total="total"
      :disabled="loading" layout="total, prev, pager, next, jumper" />
    <el-alert v-if="summaryError" :title="summaryError" type="error" :closable="false" />

  </div>
</template>

<style scoped>
.apply {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 10px;
  min-height: 0;
  box-sizing: border-box;
}

.apply-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
}

.apply-header__left h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.apply-header__left p {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--text-secondary);
}

.stats-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
  flex-shrink: 0;
}

.stat-card {
  padding: 14px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  text-align: center;
  position: relative;
  overflow: hidden;
}

.stat-card::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  right: 0;
  height: 3px;
  background: var(--stat-color);
}

.stat-card__value {
  font-size: 24px;
  font-weight: 700;
  color: var(--text-primary);
  margin-top: 6px;
}

.stat-card__label {
  font-size: 12px;
  color: var(--text-secondary);
  margin-top: 4px;
}

.apply-list {
  flex: 1;
  min-height: 0;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.list-header {
  padding: 14px 16px;
  border-bottom: 1px solid var(--border);
}

.list-header h3 {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
}

.apply-table {
  flex: 1;
  overflow: auto;
}

.apply-table table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.apply-table th,
.apply-table td {
  padding: 12px 14px;
  text-align: left;
  white-space: nowrap;
}

.apply-table th {
  font-weight: 600;
  color: var(--text-secondary);
  font-size: 12px;
  background: var(--bg-secondary);
  border-bottom: 1px solid var(--border);
  position: sticky;
  top: 0;
}

.apply-table td {
  color: var(--text-primary);
  border-bottom: 1px solid var(--border);
}

.apply-no {
  font-family: monospace;
  font-size: 12px;
  padding: 2px 6px;
  background: var(--bg-secondary);
  border-radius: 4px;
  color: var(--text-secondary);
}

.status-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 10px;
  border-radius: 20px;
  font-size: 11px;
  font-weight: 600;
  background: color-mix(in srgb, var(--tag-color) 15%, transparent);
  color: var(--tag-color);
}

.action-btn {
  width: 28px;
  height: 28px;
  border: none;
  border-radius: 6px;
  background: transparent;
  color: var(--text-secondary);
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: all 0.2s var(--ease-out);
}

.action-btn:hover {
  background: var(--accent-soft);
  color: var(--accent);
}

.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 48px 0;
  color: var(--text-muted);
  gap: 8px;
}

.empty-state p {
  margin: 0;
  font-size: 13px;
}
</style>
