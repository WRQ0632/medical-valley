<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Bell } from '@element-plus/icons-vue'
import { getSettlementNoticeList, type SettlementNoticeItem } from '@/services/settlement'

const notices = ref<SettlementNoticeItem[]>([])
const loading = ref(false)

const typeMap: Record<string, string> = {
  park: '园区公告',
  activity: '活动通知',
  system: '系统公告',
  tips: '温馨提示',
}

const loadNotices = async () => {
  loading.value = true
  try {
    notices.value = (await getSettlementNoticeList()).records
  } catch (error) {
    console.error(error)
    ElMessage({ message: '加载公告数据失败', type: 'error', plain: true })
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  void loadNotices()
})
</script>

<template>
  <div class="apply">
    <header class="apply-header">
      <div class="apply-header__left">
        <h1>公告通知</h1>
        <p>查看园区发布的各类公告信息</p>
      </div>
    </header>

    <section class="notice-list" v-loading="loading">
      <div
        v-for="item in notices"
        :key="item.id"
        class="notice-card"
      >
        <div class="notice-card__header">
          <span class="notice-type">{{ typeMap[item.type] || item.type }}</span>
          <span class="notice-date">{{ item.publishDate }}</span>
        </div>
        <h3 class="notice-card__title">{{ item.title }}</h3>
        <p class="notice-card__content">{{ item.content }}</p>
        <div class="notice-card__footer">
          <span>发布人：{{ item.publisher }}</span>
          <span>浏览：{{ item.views }}</span>
        </div>
      </div>

      <div v-if="notices.length === 0" class="empty-state">
        <el-icon :size="48"><Bell /></el-icon>
        <p>暂无公告</p>
      </div>
    </section>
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

.notice-list {
  flex: 1;
  min-height: 0;
  overflow: auto;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.notice-card {
  padding: 16px;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  transition: all 0.2s var(--ease-out);
}

.notice-card:hover {
  border-color: var(--accent);
}

.notice-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.notice-type {
  padding: 3px 10px;
  border-radius: 20px;
  font-size: 11px;
  font-weight: 600;
  background: var(--accent-soft);
  color: var(--accent);
}

.notice-date {
  font-size: 12px;
  color: var(--text-muted);
}

.notice-card__title {
  margin: 0 0 8px;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
}

.notice-card__content {
  margin: 0 0 12px;
  font-size: 13px;
  color: var(--text-secondary);
  line-height: 1.6;
}

.notice-card__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 11px;
  color: var(--text-muted);
  padding-top: 10px;
  border-top: 1px solid var(--border);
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
