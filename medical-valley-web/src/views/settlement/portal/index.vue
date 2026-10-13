<script setup lang="ts">
import { getListSummary } from '@/services/listSummary'
import { ref, computed, inject, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  OfficeBuilding,
  Document,
  Bell,
  ChatDotSquare,
  Clock,
  CircleCheck,
  ArrowRight,
} from '@element-plus/icons-vue'
import { getSettlementNoticeList } from '@/services/settlement'
import { getDictLabel } from '@/services/dict'

const router = useRouter()

// 注入用户信息
const currentUser = inject<{ name: string; company: string }>('currentUser', { name: '企业用户', company: '企业名称' })

interface QuickAction {
  title: string
  desc: string
  icon: typeof OfficeBuilding
  color: string
  path: string
}

const quickActions: QuickAction[] = [
  { title: '入驻申请', desc: '提交入驻申请', icon: Document, color: 'var(--accent)', path: '/settlement/apply' },
  { title: '我的合同', desc: '查看签署合同', icon: OfficeBuilding, color: 'var(--cyan)', path: '/settlement/contract' },
  { title: '报修服务', desc: '提交设施报修', icon: ChatDotSquare, color: 'var(--orange)', path: '/settlement/repair' },
  { title: '公告通知', desc: '园区公告信息', icon: Bell, color: 'var(--purple)', path: '/settlement/notice' },
]

interface NoticeItem {
  title: string
  date: string
}

const notices = ref<NoticeItem[]>([])

const applyCounts = ref({ pending: 0, processing: 0, approved: 0 })

interface ApplyStatus {
  label: string
  value: number
  color: string
}

const applyStatuses = computed<ApplyStatus[]>(() => [
  { label: getDictLabel('apply_status', 'pending'), value: applyCounts.value.pending, color: 'var(--warning)' },
  { label: getDictLabel('apply_status', 'processing'), value: applyCounts.value.processing, color: 'var(--accent)' },
  { label: getDictLabel('apply_status', 'approved'), value: applyCounts.value.approved, color: 'var(--success)' },
])

const loadPortalData = async () => {
  try {
    const [applyPage, noticePage] = await Promise.all([
      getListSummary('apply', 'settlement'),
      getSettlementNoticeList({ page: 1, pageSize: 3 }),
    ])
    applyCounts.value = {
      pending: applyPage.byStatus.pending ?? 0,
      processing: applyPage.byStatus.processing ?? 0,
      approved: applyPage.byStatus.approved ?? 0,
    }
    notices.value = noticePage.records.slice(0, 3).map(n => ({ title: n.title, date: n.publishDate }))
  } catch (error) {
    console.error(error)
    ElMessage({ message: error instanceof Error ? error.message : '工作台数据加载失败', type: 'error', plain: true })
  }
}

const goPage = (path: string) => {
  void router.push(path)
}

onMounted(() => {
  void loadPortalData()
})
</script>

<template>
  <div class="portal">
    <!-- 页面头部 -->
    <header class="portal-header">
      <div class="portal-header__left">
        <h1>工作台首页</h1>
        <p>欢迎回来，{{ currentUser.name }}！{{ currentUser.company }}</p>
      </div>
      <div class="portal-header__right">
        <span class="date">{{ new Date().toLocaleDateString('zh-CN', { year: 'numeric', month: 'long', day: 'numeric' }) }}</span>
      </div>
    </header>

    <!-- 欢迎卡片 -->
    <section class="welcome-card">
      <div class="welcome-card__content">
        <h2>欢迎使用医疗智谷产业园企业服务平台</h2>
        <p>在这里您可以提交入驻申请、查看合同、享受园区服务等</p>
      </div>
      <div class="welcome-card__decoration">
        <div class="decoration-circle"></div>
        <div class="decoration-circle"></div>
        <div class="decoration-circle"></div>
      </div>
    </section>

    <!-- 快捷操作 -->
    <section class="quick-actions">
      <h3 class="section-title">快捷操作</h3>
      <div class="quick-grid">
        <button
          v-for="action in quickActions"
          :key="action.title"
          class="quick-card"
          @click="goPage(action.path)"
        >
          <div class="quick-card__icon" :style="{ background: action.color }">
            <el-icon :size="24"><component :is="action.icon" /></el-icon>
          </div>
          <div class="quick-card__content">
            <strong>{{ action.title }}</strong>
            <span>{{ action.desc }}</span>
          </div>
          <el-icon :size="16" class="quick-card__arrow"><ArrowRight /></el-icon>
        </button>
      </div>
    </section>

    <!-- 申请状态 + 公告 -->
    <section class="bottom-row">
      <!-- 申请状态 -->
      <div class="panel">
        <div class="panel__header">
          <h3>入驻申请状态</h3>
        </div>
        <div class="status-list">
          <div
            v-for="status in applyStatuses"
            :key="status.label"
            class="status-item"
          >
            <div class="status-item__icon" :style="{ background: status.color }">
              <el-icon v-if="status.label === '已通过'" :size="16"><CircleCheck /></el-icon>
              <el-icon v-else :size="16"><Clock /></el-icon>
            </div>
            <span class="status-item__label">{{ status.label }}</span>
            <b class="status-item__value">{{ status.value }}</b>
          </div>
        </div>
      </div>

      <!-- 最新公告 -->
      <div class="panel panel--notice">
        <div class="panel__header">
          <h3>最新公告</h3>
          <button class="more-btn" @click="goPage('/settlement/notice')">查看更多</button>
        </div>
        <div class="notice-list">
          <div
            v-for="notice in notices"
            :key="notice.title"
            class="notice-item"
          >
            <div class="notice-item__dot"></div>
            <div class="notice-item__content">
              <strong>{{ notice.title }}</strong>
              <span>{{ notice.date }}</span>
            </div>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.portal {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 10px;
  min-height: 0;
  box-sizing: border-box;
}

/* 页面头部 */
.portal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  flex-shrink: 0;
}

.portal-header__left h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: var(--text-primary);
}

.portal-header__left p {
  margin: 2px 0 0;
  font-size: 11px;
  color: var(--text-secondary);
}

.portal-header__right .date {
  font-size: 12px;
  color: var(--text-muted);
}

/* 欢迎卡片 */
.welcome-card {
  position: relative;
  padding: 20px 24px;
  border-radius: 12px;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  overflow: hidden;
  flex-shrink: 0;
}

.welcome-card__content {
  position: relative;
  z-index: 1;
}

.welcome-card__content h2 {
  margin: 0 0 4px;
  font-size: 15px;
  font-weight: 700;
}

.welcome-card__content p {
  margin: 0;
  font-size: 12px;
  opacity: 0.9;
}

.welcome-card__decoration {
  position: absolute;
  right: -20px;
  top: -20px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.decoration-circle {
  width: 60px;
  height: 60px;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.1);
}

.decoration-circle:nth-child(2) {
  width: 40px;
  height: 40px;
}

.decoration-circle:nth-child(3) {
  width: 25px;
  height: 25px;
}

/* 快捷操作 */
.section-title {
  margin: 0 0 10px;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
}

.quick-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 16px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
  text-align: left;
}

.quick-card:hover {
  border-color: var(--accent);
  transform: translateY(-2px);
  box-shadow: var(--shadow-md);
}

.quick-card__icon {
  width: 44px;
  height: 44px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  flex-shrink: 0;
}

.quick-card__content {
  flex: 1;
  min-width: 0;
}

.quick-card__content strong {
  display: block;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
  margin-bottom: 2px;
}

.quick-card__content span {
  font-size: 11px;
  color: var(--text-secondary);
}

.quick-card__arrow {
  color: var(--text-muted);
  flex-shrink: 0;
  transition: transform 0.2s var(--ease-out);
}

.quick-card:hover .quick-card__arrow {
  transform: translateX(2px);
  color: var(--accent);
}

/* 下方面板 */
.bottom-row {
  display: grid;
  grid-template-columns: 1fr 2fr;
  gap: 10px;
  flex: 1;
  min-height: 0;
}

.panel {
  padding: 14px 16px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  overflow: hidden;
}

.panel__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
}

.panel__header h3 {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
}

.more-btn {
  border: none;
  background: transparent;
  color: var(--accent);
  font-size: 12px;
  cursor: pointer;
  padding: 0;
}

.more-btn:hover {
  text-decoration: underline;
}

/* 申请状态 */
.status-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.status-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 8px;
  background: var(--bg-secondary);
}

.status-item__icon {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
}

.status-item__label {
  flex: 1;
  font-size: 12px;
  color: var(--text-secondary);
}

.status-item__value {
  font-size: 18px;
  font-weight: 700;
  color: var(--text-primary);
}

/* 公告列表 */
.notice-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.notice-item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 8px 0;
  border-bottom: 1px solid var(--border);
}

.notice-item:last-child {
  border-bottom: none;
}

.notice-item__dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--accent);
  margin-top: 6px;
  flex-shrink: 0;
}

.notice-item__content {
  flex: 1;
  min-width: 0;
}

.notice-item__content strong {
  display: block;
  font-size: 12px;
  font-weight: 500;
  color: var(--text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  margin-bottom: 2px;
}

.notice-item__content span {
  font-size: 10px;
  color: var(--text-muted);
}
</style>
