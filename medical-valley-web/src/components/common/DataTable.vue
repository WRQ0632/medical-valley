<script setup lang="ts">
interface Column {
  key: string
  label: string
  width?: string
  align?: 'left' | 'center' | 'right'
}

interface Props {
  columns: Column[]
  data: Record<string, unknown>[]
  loading?: boolean
  emptyText?: string
}

withDefaults(defineProps<Props>(), {
  loading: false,
  emptyText: '暂无数据',
})
</script>

<template>
  <div class="data-table">
    <table class="data-table__table">
      <thead>
        <tr>
          <th
            v-for="col in columns"
            :key="col.key"
            :style="{ width: col.width, textAlign: col.align || 'left' }"
          >
            {{ col.label }}
          </th>
        </tr>
      </thead>
      <tbody v-if="!loading && data.length > 0">
        <tr v-for="(row, index) in data" :key="index">
          <td
            v-for="col in columns"
            :key="col.key"
            :style="{ textAlign: col.align || 'left' }"
          >
            <slot :name="`cell-${col.key}`" :row="row" :value="row[col.key]">
              {{ row[col.key] }}
            </slot>
          </td>
        </tr>
      </tbody>
    </table>

    <div v-if="loading" class="data-table__loading">
      <div class="data-table__spinner"></div>
      <span>加载中...</span>
    </div>

    <div v-else-if="data.length === 0" class="data-table__empty">
      <span>{{ emptyText }}</span>
    </div>
  </div>
</template>

<style scoped>
.data-table {
  width: 100%;
  overflow-x: auto;
}

.data-table__table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.data-table__table thead {
  position: sticky;
  top: 0;
  z-index: 1;
}

.data-table__table th {
  padding: 10px 12px;
  text-align: left;
  font-weight: 600;
  color: var(--text-secondary);
  background: var(--bg-secondary);
  border-bottom: 1px solid var(--border);
  white-space: nowrap;
}

.data-table__table td {
  padding: 12px;
  color: var(--text-primary);
  border-bottom: 1px solid var(--border);
}

.data-table__table tbody tr:hover {
  background: var(--bg-secondary);
}

.data-table__loading,
.data-table__empty {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 40px;
  color: var(--text-muted);
  font-size: 13px;
}

.data-table__spinner {
  width: 18px;
  height: 18px;
  border: 2px solid var(--border);
  border-top-color: var(--accent);
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}
</style>
