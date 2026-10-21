<script setup lang="ts">
import {
  ElAlert,
  ElIcon,
  ElPagination,
} from 'element-plus'

import { useServerList } from '@/composables/useServerList'

import { onMounted } from 'vue'
import { Bell } from '@element-plus/icons-vue'
import { getSettlementNoticeList, type SettlementNoticeItem } from '@/services/settlement'
import { getDictLabel } from '@/services/dict'

const { records: notices, total, currentPage, pageSize, loading, error: listError, reload } =
  useServerList<SettlementNoticeItem>(getSettlementNoticeList, () => ({}), 20)

// 公告类型文案统一走字典，与管理端同源
const typeLabel = (type: string) => getDictLabel('notice_type', type)

const loadNotices = async () => { await reload() }

onMounted(() => {
  void loadNotices()
})
</script>

<template>
  <div class="apply">
    <header class="apply-header">
      <div class="apply-header__left">
        <p>查看园区发布的公告</p>
      </div>
    </header>

    <section class="notice-list" v-loading="loading">
      <div
        v-for="item in notices"
        :key="item.id"
        class="notice-card"
      >
        <div class="notice-card__header">
          <span class="notice-type">{{ typeLabel(item.type) }}</span>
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
    <el-alert v-if="listError" :title="listError" type="error" :closable="false" />
    <el-pagination v-model:current-page="currentPage" :page-size="pageSize" :total="total"
      :disabled="loading" layout="total, prev, pager, next, jumper" />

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
  transition: background-color var(--motion-fast) var(--ease-out), border-color var(--motion-fast) var(--ease-out), box-shadow var(--motion-fast) var(--ease-out);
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
