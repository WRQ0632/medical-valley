<script setup lang="ts">
import { ElButton, ElDialog, ElAlert } from 'element-plus'
import { ref, watch, onBeforeUnmount } from 'vue'
import { getRepairHistory, type RepairHistory } from '@/services/repair'
import { getDictLabel } from '@/services/dict'
import { createHistoryLoader } from '@/utils/repairHistory'
const props = defineProps<{ repairId: number | null; scope: 'park' | 'settlement' }>()
const visible = defineModel<boolean>({ required: true })
const history = ref<RepairHistory | null>(null)
const loading = ref(false)
const error = ref('')
const loader = createHistoryLoader<RepairHistory>(() => localStorage.getItem(`${props.scope}-token`))
const statusLabel = (status: string) => getDictLabel('repair_status', status)
const actionLabel = (action: string) => ({ created: '提交报修', updated: '更新工单', timeout: '系统标记超时' }[action] ?? action)
const load = () => {
  loader.cancel()
  history.value = null
  error.value = ''
  loading.value = false
  if (!visible.value || props.repairId == null) return
  loading.value = true
  const id = props.repairId
  void loader.load(() => getRepairHistory(id, props.scope), value => { history.value = value },
    reason => { error.value = reason instanceof Error ? reason.message : '读取处理记录失败' },
    () => { loading.value = false })
}
watch(() => [visible.value, props.repairId, props.scope], load)
onBeforeUnmount(() => loader.cancel())
</script>
<template>
  <el-dialog v-model="visible" title="报修详情与处理记录" width="min(680px, 94vw)" align-center append-to-body>
    <p v-if="loading" role="status">正在读取处理记录…</p>
    <template v-else-if="error">
      <el-alert :title="error" type="error" :closable="false" />
      <el-button class="retry" @click="load">重试</el-button>
    </template>
    <template v-else-if="history">
      <dl class="repair-details">
        <div><dt>报修编号</dt><dd>{{ history.repair.repairNo }}</dd></div>
        <div><dt>报修内容</dt><dd>{{ history.repair.content }}</dd></div>
        <div><dt>报修人</dt><dd>{{ history.repair.reporter }} · {{ history.repair.phone }}</dd></div>
        <div><dt>申报时间</dt><dd>{{ history.repair.submitTime }}</dd></div>
        <div><dt>当前状态</dt><dd>{{ statusLabel(history.repair.status) }} · {{ history.repair.progress ?? 0 }}% · {{ history.repair.handler || '未分派' }}</dd></div>
        <div><dt>系统接收</dt><dd>{{ history.timing.receivedAt || '未记录' }}</dd></div>
        <div><dt>首次处理</dt><dd>{{ history.timing.firstProcessedAt || '未记录' }}</dd></div>
        <div><dt>完成时间</dt><dd>{{ history.timing.completedAt || '未记录' }}</dd></div>
      </dl>
      <h4>处理记录</h4>
      <p class="history-note">展示最近 100 条记录。历史工单未记录的时间与轨迹不作推算；直接完成的工单可能没有首次处理时间。</p>
      <ol v-if="history.events.length" class="repair-timeline">
        <li v-for="event in history.events" :key="event.id">
          <div>{{ actionLabel(event.action) }} · {{ event.occurredAt }} · {{ event.actor || '操作人未记录' }}</div>
          <p>{{ event.fromStatus ? `${statusLabel(event.fromStatus)} → ` : '' }}{{ statusLabel(event.status) }} · {{ event.fromProgress == null ? '' : `${event.fromProgress}% → ` }}{{ event.progress }}%</p>
          <p>处理人：{{ event.fromHandler || '未分派' }} → {{ event.handler || '未分派' }} · 修订 {{ event.revision }}</p>
        </li>
      </ol>
      <p v-else>暂无处理记录</p>
    </template>
    <template #footer><el-button @click="visible = false">关闭</el-button></template>
  </el-dialog>
</template>
<style scoped>
.repair-details { margin: 0; }
.repair-details > div { display: flex; gap: 16px; margin: 10px 0; line-height: 1.6; }
dt { width: 72px; flex-shrink: 0; color: var(--text-muted); }
dd { margin: 0; overflow-wrap: anywhere; white-space: pre-wrap; }
h4 { border-top: 1px solid var(--border-color, #e2e8f0); padding-top: 18px; margin-bottom: 8px; }
.history-note { color: var(--text-muted); font-size: 12px; line-height: 1.7; }
.repair-timeline { padding-left: 20px; max-height: 300px; overflow: auto; }
.repair-timeline li { padding: 8px 0; line-height: 1.7; }
.repair-timeline p { margin: 2px 0; color: var(--text-secondary); font-size: 12px; }
.retry { margin-top: 12px; }
</style>
