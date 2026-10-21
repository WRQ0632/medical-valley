<script setup lang="ts">
import {
  ElAlert,
  ElButton,
  ElDialog,
  ElMessage,
  ElForm,
  ElFormItem,
  ElIcon,
  ElInput,
  ElOption,
  ElPagination,
  ElSelect,
} from 'element-plus'

import { useServerList } from '@/composables/useServerList'
import { useListSummary } from '@/composables/useListSummary'

import { ref, computed, inject, onMounted } from 'vue'
import {
  Document,
  Plus,
  Clock,
  CircleCheck,
  Warning,
} from '@element-plus/icons-vue'
import { getSettlementApplyList, submitSettlementApply, type SettlementApplyItem, type SettlementApplyPayload } from '@/services/settlement'
import { APPLY_INDUSTRIES, APPLY_SCALES } from '@/constants/applyOptions'
import { getDictLabel } from '@/services/dict'

const currentUser = inject<{ name: string; company: string }>('currentUser', { name: '企业用户', company: '企业名称' })

const { records: applyRecords, total, currentPage, pageSize, loading, error: listError, reload } =
  useServerList<SettlementApplyItem>(getSettlementApplyList, () => ({}), 20)
const dialogVisible = ref(false)
const submitting = ref(false)
const applyForm = ref({
  enterpriseName: '',
  contact: '',
  phone: '',
  industry: '',
  scale: '',
  address: '',
  description: '',
})

const industries = APPLY_INDUSTRIES

const scales = APPLY_SCALES

// 颜色/图标为展示属性保留在前端；文案统一走字典，与管理端同源
const statusMeta: Record<string, { color: string; icon: typeof Clock }> = {
  pending: { color: 'var(--warning)', icon: Clock },
  processing: { color: 'var(--accent)', icon: Clock },
  approved: { color: 'var(--success)', icon: CircleCheck },
  rejected: { color: 'var(--danger)', icon: Warning },
}
const statusColor = (status: string) => statusMeta[status]?.color
const statusIcon = (status: string) => statusMeta[status]?.icon
const statusLabel = (status: string) => getDictLabel('apply_status', status)

const { summary, loading: summaryLoading, error: summaryError, reload: loadSummary } = useListSummary('apply', 'settlement')

const stats = computed(() => [
  { label: '全部申请', value: summary.value.total, color: 'var(--accent)' },
  { label: getDictLabel('apply_status', 'pending'), value: (summary.value.byStatus['pending'] ?? 0), color: 'var(--warning)' },
  { label: getDictLabel('apply_status', 'processing'), value: (summary.value.byStatus['processing'] ?? 0), color: 'var(--accent)' },
  { label: getDictLabel('apply_status', 'approved'), value: (summary.value.byStatus['approved'] ?? 0), color: 'var(--success)' },
])

const loadApplies = async () => { await Promise.all([reload(), loadSummary()]) }

const openApplyDialog = () => {
  applyForm.value = {
    enterpriseName: currentUser.company || '',
    contact: currentUser.name || '',
    phone: '',
    industry: '',
    scale: '',
    address: '',
    description: '',
  }
  dialogVisible.value = true
}

const submitApply = async () => {
  if (!applyForm.value.enterpriseName.trim() || !applyForm.value.contact.trim() || !applyForm.value.phone.trim()) {
    ElMessage({ message: '请填写必填项', type: 'warning', plain: true })
    return
  }

  submitting.value = true
  try {
    await submitSettlementApply({
      enterpriseName: applyForm.value.enterpriseName,
      contactName: applyForm.value.contact,
      contactPhone: applyForm.value.phone,
      industry: applyForm.value.industry,
      scale: applyForm.value.scale,
      address: applyForm.value.address,
      description: applyForm.value.description,
    } as SettlementApplyPayload)
    ElMessage({ message: '申请提交成功', type: 'success', plain: true })
    dialogVisible.value = false
    await loadApplies()
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '申请提交失败', type: 'error', plain: true })
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  void loadApplies()
})
</script>

<template>
  <div class="apply">
    <header class="apply-header">
      <div class="apply-header__left">
        <p>提交申请，查看审核结果</p>
      </div>
      <div class="apply-header__actions">
        <button class="btn btn--primary" @click="openApplyDialog">
          <el-icon :size="14"><Plus /></el-icon>
          提交申请
        </button>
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

    <section class="apply-list">
      <div class="list-header">
        <h3>申请记录</h3>
      </div>

      <div class="apply-table">
        <table>
          <thead>
            <tr>
              <th>申请编号</th>
              <th>企业名称</th>
              <th>联系人</th>
              <th>联系电话</th>
              <th>行业</th>
              <th>申请时间</th>
              <th>状态</th>
              <th>审核备注</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="item in applyRecords" :key="item.id">
              <td>
                <span class="apply-no">{{ item.applyNo }}</span>
              </td>
              <td>{{ item.enterpriseName }}</td>
              <td>{{ item.contactName }}</td>
              <td>{{ item.contactPhone }}</td>
              <td>{{ item.industry || '-' }}</td>
              <td>{{ item.submitTime }}</td>
              <td>
                <span class="status-tag" :style="{ '--tag-color': statusColor(item.status) }">
                  <el-icon :size="12"><component :is="statusIcon(item.status)" /></el-icon>
                  {{ statusLabel(item.status) }}
                </span>
              </td>
              <td class="reason-cell">{{ item.status === 'rejected' && item.reason ? item.reason : '-' }}</td>
            </tr>
          </tbody>
        </table>

        <div v-if="applyRecords.length === 0" class="empty-state">
          <el-icon :size="48"><Document /></el-icon>
          <p>暂无申请记录</p>
        </div>
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      title="提交入驻申请"
      width="560px"
      destroy-on-close
     align-center append-to-body>
      <el-form label-position="top" class="dialog-form-grid">
        <el-form-item label="企业名称" required label-position="top">
          <el-input v-model="applyForm.enterpriseName" placeholder="请输入企业名称" />
        </el-form-item>
        <el-form-item label="联系人" required label-position="top">
          <el-input v-model="applyForm.contact" placeholder="请输入联系人姓名" />
        </el-form-item>
        <el-form-item label="联系电话" required label-position="top">
          <el-input v-model="applyForm.phone" placeholder="请输入联系电话" />
        </el-form-item>
        <el-form-item label="所属行业" label-position="top">
          <el-select v-model="applyForm.industry" style="width: 100%">
            <el-option v-for="ind in industries" :key="ind" :label="ind" :value="ind" />
          </el-select>
        </el-form-item>
        <el-form-item label="员工人数" label-position="top">
          <el-select v-model="applyForm.scale" style="width: 100%">
            <el-option v-for="s in scales" :key="s" :label="s" :value="s" />
          </el-select>
        </el-form-item>
        <el-form-item label="园区地址" label-position="top">
          <el-input v-model="applyForm.address" placeholder="请输入拟入驻园区地址" />
        </el-form-item>
        <el-form-item label="申请说明" label-position="top">
          <el-input v-model="applyForm.description" type="textarea" :rows="3" placeholder="请输入申请说明" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitApply">提交申请</el-button>
      </template>
    </el-dialog>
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

/* slim 工具行：页面标题由顶栏 route.meta.title 提供，此处仅保留副标题与操作区 */
.apply-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 4px 2px 12px;
  flex-shrink: 0;
}

.apply-header__left p {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--text-secondary);
}

.apply-header__actions {
  display: flex;
  gap: 10px;
}

.btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 14px;
  border-radius: 10px;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out), border-color var(--motion-fast) var(--ease-out), color var(--motion-fast) var(--ease-out), box-shadow var(--motion-fast) var(--ease-out), transform var(--motion-fast) var(--ease-out);
}

.btn--primary {
  border: none;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  box-shadow: 0 3px 10px rgba(59, 130, 246, 0.3);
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

.reason-cell {
  max-width: 220px;
  white-space: normal;
  word-break: break-all;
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
  transition: background-color var(--motion-fast) var(--ease-out), color var(--motion-fast) var(--ease-out);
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
