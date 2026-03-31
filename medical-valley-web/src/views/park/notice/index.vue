<script setup lang="ts">
import { ref, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  Bell,
  Plus,
  Calendar,
  View as ViewIcon,
  Clock,
  Edit,
  Delete,
} from '@element-plus/icons-vue'
import { createNotice, deleteNotice, getNoticeList, updateNotice, type NoticeItem } from '@/services/notice'
import { getDictLabel } from '@/services/dict'
import { usePermission } from '@/composables/usePermission'

const { hasPermission } = usePermission()

const notices = ref<NoticeItem[]>([])
const dialogVisible = ref(false)
const submitting = ref(false)
const editingId = ref<number | null>(null)
const noticeForm = ref({
  title: '',
  type: 'park' as NoticeItem['type'],
  content: '',
  status: 'published' as NoticeItem['status'],
  publishDate: new Date().toISOString().slice(0, 10),
  publisher: '园区运营中心',
  views: 0,
})

const stats = computed(() => [
  { label: '全部公告', value: notices.value.length, gradient: 'blue', icon: Bell },
  { label: '园区通知', value: notices.value.filter(n => n.type === 'park').length, gradient: 'cyan', icon: Calendar },
  { label: '活动公告', value: notices.value.filter(n => n.type === 'activity').length, gradient: 'green', icon: Calendar },
  { label: '系统公告', value: notices.value.filter(n => n.type === 'system').length, gradient: 'purple', icon: Calendar },
])

const BRAND_COLORS = {
  blue: '#3b82f6',
  cyan: '#06b6d4',
  green: '#10b981',
  purple: '#8b5cf6',
}

// 快捷筛选
type FilterType = 'all' | 'week' | 'month' | 'older'
const activeFilter = ref<FilterType>('all')

const getWeekRange = () => {
  const now = new Date()
  const weekStart = new Date(now)
  weekStart.setDate(now.getDate() - 7)
  return weekStart
}

const filteredNotices = computed(() => {
  let list = [...notices.value]

  if (activeFilter.value === 'week') {
    const weekStart = getWeekRange()
    list = list.filter(n => new Date(n.publishDate) >= weekStart)
  } else if (activeFilter.value === 'month') {
    const now = new Date()
    const monthStart = new Date(now.getFullYear(), now.getMonth(), 1)
    list = list.filter(n => new Date(n.publishDate) >= monthStart)
  } else if (activeFilter.value === 'older') {
    const monthStart = new Date()
    monthStart.setMonth(monthStart.getMonth() - 1)
    list = list.filter(n => new Date(n.publishDate) < monthStart)
  }

  // 按时间倒序
  return list.sort((a, b) => new Date(b.publishDate).getTime() - new Date(a.publishDate).getTime())
})

const filterLabels: Record<FilterType, string> = {
  all: '全部',
  week: '本周',
  month: '本月',
  older: '更早',
}

const getTypeInfo = (type: NoticeItem['type']) => {
  const colorMap: Record<string, string> = {
    park: '#3b82f6',
    activity: '#10b981',
    system: '#8b5cf6',
    tips: '#f59e0b',
  }
  return {
    label: getDictLabel('notice_type', type),
    color: colorMap[type] ?? '#94a3b8',
  }
}

const getStatusLabel = (status: NoticeItem['status']) => {
  return getDictLabel('notice_status', status)
}

const loadNotices = async () => {
  try {
    const data = await getNoticeList()
    notices.value = data.records
  } catch (error) {
    console.error(error)
    ElMessage({ message: '加载公告数据失败', type: 'error', plain: true })
  }
}

const resetForm = () => {
  noticeForm.value = {
    title: '',
    type: 'park',
    content: '',
    status: 'published',
    publishDate: new Date().toISOString().slice(0, 10),
    publisher: '园区运营中心',
    views: 0,
  }
}

const openCreateDialog = () => {
  editingId.value = null
  resetForm()
  dialogVisible.value = true
}

const openEditDialog = (row: NoticeItem) => {
  editingId.value = row.id
  noticeForm.value = {
    title: row.title,
    type: row.type,
    content: row.content,
    status: row.status,
    publishDate: row.publishDate,
    publisher: row.publisher,
    views: row.views,
  }
  dialogVisible.value = true
}

const submitNotice = async () => {
  if (!noticeForm.value.title.trim() || !noticeForm.value.content.trim()) {
    ElMessage({ message: '公告标题和内容不能为空', type: 'warning', plain: true })
    return
  }

  submitting.value = true
  try {
    const payload = {
      ...noticeForm.value,
      title: noticeForm.value.title.trim(),
      content: noticeForm.value.content.trim(),
      publisher: noticeForm.value.publisher.trim(),
    }
    if (editingId.value === null) {
      await createNotice(payload)
      ElMessage({ message: '公告创建成功', type: 'success', plain: true })
    } else {
      await updateNotice(editingId.value, payload)
      ElMessage({ message: '公告更新成功', type: 'success', plain: true })
    }
    dialogVisible.value = false
    await loadNotices()
  } catch (error) {
    console.error(error)
    ElMessage({ message: error instanceof Error ? error.message : '公告保存失败', type: 'error', plain: true })
  } finally {
    submitting.value = false
  }
}

const handleAction = async (action: string, row?: NoticeItem) => {
  if (action === '发布公告') {
    openCreateDialog()
    return
  }
  if (!row) {
    return
  }
  if (action === '查看详情') {
    ElMessage({ message: `${row.title} · ${getStatusLabel(row.status)}`, type: 'info', plain: true })
    return
  }
  if (action === '编辑') {
    openEditDialog(row)
    return
  }
  if (action === '删除') {
    try {
      await ElMessageBox.confirm(`确认删除公告“${row.title}”吗？`, '删除确认', {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消',
      })
      await deleteNotice(row.id)
      ElMessage({ message: '公告删除成功', type: 'success', plain: true })
      await loadNotices()
    } catch (error) {
      if (error === 'cancel' || error === 'close') {
        return
      }
      console.error(error)
      ElMessage({ message: error instanceof Error ? error.message : '公告删除失败', type: 'error', plain: true })
    }
  }
}

const formatDate = (dateStr: string) => {
  const date = new Date(dateStr)
  const now = new Date()
  const diff = Math.floor((now.getTime() - date.getTime()) / (1000 * 60 * 60 * 24))

  if (diff === 0) return '今天'
  if (diff === 1) return '昨天'
  if (diff < 7) return `${diff}天前`
  return date.toLocaleDateString('zh-CN', { month: 'short', day: 'numeric' })
}

onMounted(() => {
  void loadNotices()
})
</script>

<template>
  <div class="notice">
    <!-- 页面头部 -->
    <header class="notice-header">
      <div class="notice-header__left">
        <h1>公告通知</h1>
        <p>查看园区公告通知信息，快速筛选不同时间范围的公告</p>
      </div>
      <div class="notice-header__actions">
        <button v-if="hasPermission('notice:create')" class="btn btn--primary" @click="handleAction('发布公告')">
          <el-icon :size="14"><Plus /></el-icon>
          发布公告
        </button>
      </div>
    </header>

    <!-- 快捷筛选栏 -->
    <div class="filter-bar">
      <div class="filter-bar__left">
        <button
          v-for="(label, key) in filterLabels"
          :key="key"
          class="filter-btn"
          :class="{ 'filter-btn--active': activeFilter === key }"
          @click="activeFilter = key"
        >
          {{ label }}
          <span class="filter-btn__count">
            {{ key === 'all' ? notices.length :
               key === 'week' ? notices.filter(n => new Date(n.publishDate) >= getWeekRange()).length :
               key === 'month' ? notices.filter(n => { const m = new Date(); m.setDate(1); m.setHours(0,0,0,0); return new Date(n.publishDate) >= m }).length :
               notices.filter(n => { const m = new Date(); m.setMonth(m.getMonth() - 1); return new Date(n.publishDate) < m }).length }}
          </span>
        </button>
      </div>
      <div class="filter-bar__right">
        <el-icon :size="14"><Calendar /></el-icon>
        <span class="filter-date">{{ new Date().toLocaleDateString('zh-CN', { year: 'numeric', month: 'long' }) }}</span>
      </div>
    </div>

    <!-- 统计卡片 -->
    <section class="stats-row">
      <div
        v-for="stat in stats"
        :key="stat.label"
        class="stat-card"
        :style="{ '--stat-color': BRAND_COLORS[stat.gradient as keyof typeof BRAND_COLORS] }"
      >
        <div class="stat-card__icon">
          <el-icon :size="20"><component :is="stat.icon" /></el-icon>
        </div>
        <div class="stat-card__content">
          <div class="stat-card__value">{{ stat.value }}</div>
          <div class="stat-card__label">{{ stat.label }}</div>
        </div>
      </div>
    </section>

    <!-- 公告列表 -->
    <section class="notice-list-section">
      <div class="notice-list-header">
        <h2>{{ filterLabels[activeFilter] }}公告</h2>
        <span class="notice-total">共 {{ filteredNotices.length }} 条</span>
      </div>

      <div class="notice-list">
        <div
          v-for="item in filteredNotices"
          :key="item.id"
          class="notice-card"
          @click="handleAction('查看详情', item)"
        >
          <div class="notice-card__left">
            <div class="notice-card__tags">
              <div class="notice-card__type" :style="{ '--type-color': getTypeInfo(item.type).color }">
                {{ getTypeInfo(item.type).label }}
              </div>
              <div class="notice-card__status" :class="`notice-card__status--${item.status}`">
                {{ getStatusLabel(item.status) }}
              </div>
            </div>
            <h3 class="notice-card__title">{{ item.title }}</h3>
            <p class="notice-card__content">{{ item.content }}</p>
            <div class="notice-card__footer">
              <span class="notice-card__time">
                <el-icon :size="12"><Clock /></el-icon>
                {{ item.publishTime }}
              </span>
              <span class="notice-card__views">
                <el-icon :size="12"><ViewIcon /></el-icon>
                {{ item.views }}
              </span>
              <div class="notice-card__actions" @click.stop>
                <button v-if="hasPermission('notice:update')" class="icon-btn" title="编辑" @click="handleAction('编辑', item)">
                  <el-icon :size="12"><Edit /></el-icon>
                </button>
                <button v-if="hasPermission('notice:delete')" class="icon-btn icon-btn--danger" title="删除" @click="handleAction('删除', item)">
                  <el-icon :size="12"><Delete /></el-icon>
                </button>
              </div>
            </div>
          </div>
          <div class="notice-card__date">
            {{ formatDate(item.publishDate) }}
          </div>
        </div>

        <div v-if="filteredNotices.length === 0" class="empty-state">
          <el-icon :size="48"><Bell /></el-icon>
          <p>暂无公告</p>
        </div>
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="editingId === null ? '发布公告' : '编辑公告'"
      width="560px"
      destroy-on-close
    >
      <el-form label-width="88px">
        <el-form-item label="公告标题">
          <el-input v-model="noticeForm.title" maxlength="80" />
        </el-form-item>
        <el-form-item label="公告类型">
          <el-select v-model="noticeForm.type" class="dialog-select">
            <el-option label="园区通知" value="park" />
            <el-option label="活动公告" value="activity" />
            <el-option label="系统公告" value="system" />
            <el-option label="温馨提示" value="tips" />
          </el-select>
        </el-form-item>
        <el-form-item label="公告状态">
          <el-select v-model="noticeForm.status" class="dialog-select">
            <el-option label="已发布" value="published" />
            <el-option label="草稿" value="draft" />
            <el-option label="已下线" value="offline" />
          </el-select>
        </el-form-item>
        <el-form-item label="发布日期">
          <el-date-picker v-model="noticeForm.publishDate" type="date" value-format="YYYY-MM-DD" class="dialog-select" />
        </el-form-item>
        <el-form-item label="发布人">
          <el-input v-model="noticeForm.publisher" maxlength="32" />
        </el-form-item>
        <el-form-item label="浏览量">
          <el-input-number v-model="noticeForm.views" :min="0" :step="10" style="width: 100%" />
        </el-form-item>
        <el-form-item label="公告内容">
          <el-input v-model="noticeForm.content" type="textarea" :rows="5" maxlength="300" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitNotice">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.notice {
  display: flex;
  flex-direction: column;
  gap: 12px;
  min-height: 0;
  box-sizing: border-box;
}

/* 页面头部 */
.notice-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 16px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
}

.notice-header__left h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.notice-header__left p {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--text-secondary);
}

.notice-header__actions {
  display: flex;
  gap: 10px;
  flex-shrink: 0;
}

/* 按钮 */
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
  transition: all 0.2s var(--ease-out);
}

.btn--primary {
  border: none;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  box-shadow: 0 3px 10px rgba(59, 130, 246, 0.3);
}

.btn--primary:hover {
  box-shadow: 0 4px 14px rgba(59, 130, 246, 0.4);
}

/* 快捷筛选栏 */
.filter-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 16px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
}

.filter-bar__left {
  display: flex;
  gap: 8px;
}

.filter-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 32px;
  padding: 0 14px;
  border-radius: 8px;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
  border: 1px solid var(--border);
  background: var(--bg-secondary);
  color: var(--text-secondary);
}

.filter-btn:hover {
  border-color: var(--accent);
  color: var(--accent);
}

.filter-btn--active {
  background: var(--accent);
  border-color: var(--accent);
  color: #fff;
}

.filter-btn__count {
  font-size: 11px;
  padding: 1px 6px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.2);
}

.filter-btn:not(.filter-btn--active) .filter-btn__count {
  background: var(--bg-primary);
}

.filter-bar__right {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--text-muted);
}

/* 统计卡片 */
.stats-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
  flex-shrink: 0;
}

.stat-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 16px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  position: relative;
  overflow: hidden;
}

.stat-card::before {
  content: '';
  position: absolute;
  top: 0;
  left: 0;
  width: 4px;
  height: 100%;
  background: var(--stat-color);
}

.stat-card__icon {
  width: 40px;
  height: 40px;
  border-radius: 10px;
  background: color-mix(in srgb, var(--stat-color) 15%, transparent);
  color: var(--stat-color);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.stat-card__value {
  font-size: 22px;
  font-weight: 700;
  color: var(--text-primary);
  line-height: 1.2;
}

.stat-card__label {
  font-size: 11px;
  color: var(--text-secondary);
  margin-top: 2px;
}

/* 公告列表区域 */
.notice-list-section {
  flex: 1;
  min-height: 0;
  background: var(--bg-card);
  border: 1px solid var(--border);
  border-radius: 12px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.notice-list-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  border-bottom: 1px solid var(--border);
  flex-shrink: 0;
}

.notice-list-header h2 {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
}

.notice-total {
  font-size: 11px;
  color: var(--text-muted);
}

.notice-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.notice-card {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  padding: 14px;
  border-radius: 10px;
  background: var(--bg-secondary);
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
  border: 1px solid transparent;
}

.notice-card:hover {
  background: var(--bg-card);
  border-color: var(--accent);
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.06);
}

.notice-card__left {
  flex: 1;
  min-width: 0;
}

.notice-card__type {
  display: inline-block;
  padding: 2px 8px;
  border-radius: 4px;
  font-size: 10px;
  font-weight: 600;
  background: color-mix(in srgb, var(--type-color) 15%, transparent);
  color: var(--type-color);
  margin-bottom: 8px;
}

.notice-card__tags {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.notice-card__status {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 10px;
  font-weight: 600;
}

.notice-card__status--published {
  background: rgba(34, 197, 94, 0.12);
  color: #16a34a;
}

.notice-card__status--draft {
  background: rgba(245, 158, 11, 0.12);
  color: #d97706;
}

.notice-card__status--offline {
  background: rgba(148, 163, 184, 0.16);
  color: #64748b;
}

.notice-card__title {
  margin: 0 0 6px;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
  line-height: 1.4;
}

.notice-card__content {
  margin: 0 0 10px;
  font-size: 11px;
  color: var(--text-secondary);
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.notice-card__footer {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
}

.notice-card__time,
.notice-card__views {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 10px;
  color: var(--text-muted);
}

.notice-card__actions {
  display: inline-flex;
  gap: 6px;
  margin-left: auto;
}

.icon-btn {
  width: 24px;
  height: 24px;
  border: 1px solid var(--border);
  border-radius: 6px;
  background: var(--bg-card);
  color: var(--text-secondary);
  cursor: pointer;
}

.icon-btn--danger {
  color: var(--danger);
}

.dialog-select {
  width: 100%;
}

.notice-card__date {
  flex-shrink: 0;
  padding: 4px 10px;
  border-radius: 6px;
  background: var(--bg-primary);
  font-size: 11px;
  color: var(--text-muted);
  margin-left: 12px;
}

/* 空状态 */
.empty-state {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  color: var(--text-muted);
  padding: 40px;
}

.empty-state p {
  margin: 0;
  font-size: 14px;
}
</style>
