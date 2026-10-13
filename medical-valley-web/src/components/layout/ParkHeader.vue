<script setup lang="ts">
import {
  ArrowDown,
  Bell,
  Calendar,
  ChatDotSquare,
  Expand,
  Fold,
  Moon,
  Search,
  Sunny,
  User,
  Setting,
} from '@element-plus/icons-vue'
import { ref, computed, onMounted, onUnmounted, inject } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { getNoticeList, type NoticeItem } from '@/services/notice'

defineProps<{
  title: string
  collapsed: boolean
  theme: 'light' | 'dark'
}>()

defineEmits<{
  toggleMenu: []
  toggleTheme: []
  toggleAi: []
}>()

const router = useRouter()
const authStore = useAuthStore()

// 注入用户信息
const currentUser = inject<{ name: string; role: string }>('currentUser', {
  name: '超级管理员',
  role: '园区运营中心',
})

const searchFocused = ref(false)
const searchQuery = ref('')
const searchInputRef = ref<HTMLInputElement | null>(null)

/** 顶栏搜索：回车进入全局搜索结果页 */
const goSearch = () => {
  const q = searchQuery.value.trim()
  if (q) {
    void router.push({ path: '/park/search', query: { q } })
    searchInputRef.value?.blur()
  }
}

/** ⌘K / Ctrl+K 全局快捷键聚焦搜索框 */
const handleGlobalKeydown = (event: KeyboardEvent) => {
  if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
    event.preventDefault()
    searchInputRef.value?.focus()
  }
}
const noticeOpen = ref(false)
const profileOpen = ref(false)
const quickOpen = ref(false)

const toggleQuick = () => {
  quickOpen.value = !quickOpen.value
  noticeOpen.value = false
  profileOpen.value = false
}

const closeDropdowns = () => {
  noticeOpen.value = false
  profileOpen.value = false
  quickOpen.value = false
}

// 通知面板条目结构
interface HeaderNotice {
  id: number
  type: 'info' | 'warning' | 'danger'
  title: string
  desc: string
  time: string
  read: boolean
}

// 公告类型到通知点颜色的映射
const NOTICE_TYPE_DOT: Record<NoticeItem['type'], HeaderNotice['type']> = {
  park: 'info',
  activity: 'warning',
  system: 'danger',
  tips: 'info',
}

const notices = ref<HeaderNotice[]>([])

// 加载通知：优先取近一周已发布公告，为空时取最新几条已发布公告
const loadNotices = async () => {
  try {
    let data = await getNoticeList('week')
    if (data.records.length === 0) {
      data = await getNoticeList()
    }
    notices.value = data.records.slice(0, 5).map((item) => ({
      id: item.id,
      type: NOTICE_TYPE_DOT[item.type] ?? 'info',
      title: item.title,
      desc: item.content,
      time: item.publishTime || item.publishDate,
      read: false,
    }))
  } catch (error) {
    console.error(error)
  }
}

const unreadCount = computed(() => notices.value.filter((n) => !n.read).length)

const toggleNotice = () => {
  noticeOpen.value = !noticeOpen.value
  profileOpen.value = false
  quickOpen.value = false
}

const toggleProfile = () => {
  profileOpen.value = !profileOpen.value
  noticeOpen.value = false
  quickOpen.value = false
}

const handleMarkAllRead = () => {
  notices.value.forEach(n => n.read = true)
  ElMessage({ message: '已全部标记为已读', type: 'success', plain: true })
}

const handleLogout = async () => {
  await authStore.logout()
  router.push('/park/login')
  ElMessage({ message: '已退出登录', type: 'info', plain: true })
}

// 快捷新建：跳转到对应页面并自动打开新建对话框（目标页处理 create=1 参数）
const goCreate = (path: string) => {
  closeDropdowns()
  void router.push({ path, query: { create: '1' } })
}

const today = new Date()
const dateStr = `${today.getFullYear()}年${today.getMonth() + 1}月${today.getDate()}日`

const handleDocumentClick = (e: MouseEvent) => {
  const target = e.target as HTMLElement
  if (
    !target.closest('.header__notice') &&
    !target.closest('.header__profile') &&
    !target.closest('.header__quick')
  ) {
    closeDropdowns()
  }
}

onMounted(() => {
  document.addEventListener('click', handleDocumentClick)
  document.addEventListener('keydown', handleGlobalKeydown)
  void loadNotices()
})

onUnmounted(() => {
  document.removeEventListener('click', handleDocumentClick)
  document.removeEventListener('keydown', handleGlobalKeydown)
})
</script>

<template>
  <header class="header">
    <!-- 左侧区域 -->
    <div class="header__left">
      <button type="button" class="header__toggle" @click="$emit('toggleMenu')">
        <el-icon :size="18">
          <component :is="collapsed ? Expand : Fold" />
        </el-icon>
      </button>
      <div class="header__breadcrumb">
        <h1>{{ title }}</h1>
      </div>
    </div>

    <!-- 搜索区域 -->
    <div class="header__search" :class="{ 'is-focused': searchFocused }">
      <el-icon :size="15" class="header__search-icon">
        <Search />
      </el-icon>
      <input
        ref="searchInputRef"
        v-model="searchQuery"
        type="text"
        placeholder="搜索企业、合同、公告、报修..."
        @focus="searchFocused = true"
        @blur="searchFocused = false"
        @keyup.enter="goSearch"
      />
      <kbd class="header__search-kbd">⌘K</kbd>
    </div>

    <!-- 右侧用户区域 -->
    <div class="header__right">
      <!-- 园区助手入口 -->
      <button
        type="button"
        class="header__ai-btn"
        title="园区助手"
        @click="$emit('toggleAi')"
      >
        <span class="header__ai-spark">✦</span>
        <span>园区助手</span>
      </button>

      <!-- 日期显示 -->
      <div class="header__date">
        <el-icon :size="13"><Calendar /></el-icon>
        <span>{{ dateStr }}</span>
      </div>

      <!-- 通知 -->
      <div class="header__notice" :class="{ 'is-open': noticeOpen }">
        <button
          type="button"
          class="header__icon-btn"
          @click.stop="toggleNotice"
          title="消息通知"
        >
          <el-icon :size="17"><Bell /></el-icon>
          <span v-if="unreadCount > 0" class="header__notice-badge">
            {{ unreadCount > 9 ? '9+' : unreadCount }}
          </span>
        </button>

        <transition name="dropdown">
          <div v-if="noticeOpen" class="header__notice-panel">
            <div class="notice-panel__header">
              <strong>消息通知</strong>
              <button type="button" class="notice-panel__mark" @click="handleMarkAllRead">
                全部已读
              </button>
            </div>
            <div class="notice-panel__list">
              <div
                v-for="notice in notices"
                :key="notice.id"
                class="notice-panel__item"
                :class="{ 'is-unread': !notice.read }"
                @click="closeDropdowns(); router.push('/park/notice')"
              >
                <div class="notice-panel__dot" :class="'is-' + notice.type"></div>
                <div class="notice-panel__content">
                  <strong>{{ notice.title }}</strong>
                  <span>{{ notice.desc }}</span>
                  <time>{{ notice.time }}</time>
                </div>
              </div>
              <div v-if="notices.length === 0" class="notice-panel__empty">暂无通知</div>
            </div>
            <div class="notice-panel__footer">
              <button type="button" @click="closeDropdowns(); router.push('/park/notice')">查看全部通知</button>
            </div>
          </div>
        </transition>
      </div>

      <!-- 主题切换 -->
      <button
        type="button"
        class="header__icon-btn"
        @click="$emit('toggleTheme')"
        :title="theme === 'light' ? '切换深色模式' : '切换浅色模式'"
      >
        <el-icon :size="17">
          <component :is="theme === 'light' ? Moon : Sunny" />
        </el-icon>
      </button>

      <!-- 快捷操作 -->
      <div class="header__quick" :class="{ 'is-open': quickOpen }">
        <button type="button" class="header__quick-btn" @click.stop="toggleQuick">
          <el-icon :size="14"><User /></el-icon>
          <span>新建</span>
          <el-icon :size="12" class="header__quick-arrow"><ArrowDown /></el-icon>
        </button>

        <transition name="dropdown">
          <div v-if="quickOpen" class="header__quick-panel">
            <button type="button" class="quick-panel__item" @click="goCreate('/park/enterprise')">
              <el-icon :size="15"><User /></el-icon>
              新增企业
            </button>
            <button type="button" class="quick-panel__item" @click="goCreate('/park/contract')">
              <el-icon :size="15"><ChatDotSquare /></el-icon>
              新建合同
            </button>
            <button type="button" class="quick-panel__item" @click="goCreate('/park/notice')">
              <el-icon :size="15"><Bell /></el-icon>
              发布公告
            </button>
            <button type="button" class="quick-panel__item" @click="goCreate('/park/repair')">
              <el-icon :size="15"><Setting /></el-icon>
              发起报修
            </button>
          </div>
        </transition>
      </div>

      <!-- 用户头像 -->
      <div class="header__profile" :class="{ 'is-open': profileOpen }">
        <button type="button" class="header__profile-btn" @click.stop="toggleProfile">
          <div class="header__avatar">
            <span>{{ currentUser.name.charAt(0) }}</span>
          </div>
        </button>

        <transition name="dropdown">
          <div v-if="profileOpen" class="header__profile-panel">
            <div class="profile-panel__user">
              <div class="profile-panel__avatar">
                <span>{{ currentUser.name.charAt(0) }}</span>
              </div>
              <div class="profile-panel__info">
                <strong>{{ currentUser.name }}</strong>
                <span>{{ currentUser.role }}</span>
              </div>
            </div>
            <div class="profile-panel__divider"></div>
            <button type="button" class="profile-panel__item profile-panel__item--danger" @click="handleLogout">
              退出登录
            </button>
          </div>
        </transition>
      </div>
    </div>
  </header>
</template>

<style scoped>
.header {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  height: 56px;
  padding: 0 16px;
  background: var(--bg-card);
  border-bottom: 1px solid var(--border);
  flex-shrink: 0;
}

/* 左侧 */
.header__left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.header__toggle {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--text-secondary);
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
}

.header__toggle:hover {
  background: var(--sidebar-hover);
  color: var(--text-primary);
}

.header__breadcrumb h1 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: var(--text-primary);
}

/* 搜索 */
.header__search {
  flex: 1;
  max-width: 380px;
  display: flex;
  align-items: center;
  gap: 8px;
  height: 36px;
  padding: 0 12px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--bg-secondary);
  transition: all 0.2s var(--ease-out);
}

.header__search:hover {
  border-color: var(--border-hover);
}

.header__search.is-focused {
  border-color: var(--accent);
  background: var(--bg-card);
  box-shadow: 0 0 0 2px var(--accent-soft);
}

.header__search-icon {
  color: var(--text-muted);
  flex-shrink: 0;
}

.header__search.is-focused .header__search-icon {
  color: var(--accent);
}

.header__search input {
  flex: 1;
  border: none;
  outline: none;
  background: transparent;
  font-size: 13px;
  color: var(--text-primary);
}

.header__search input::placeholder {
  color: var(--text-muted);
}

.header__search-kbd {
  padding: 2px 6px;
  border-radius: 4px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  color: var(--text-muted);
  font-size: 10px;
}

/* 右侧 */
.header__right {
  display: flex;
  align-items: center;
  gap: 6px;
}

.header__date {
  display: flex;
  align-items: center;
  gap: 5px;
  padding: 5px 10px;
  border-radius: 6px;
  background: var(--bg-secondary);
  color: var(--text-secondary);
  font-size: 11px;
}

/* 园区助手入口：主色蓝底白字文字按钮 */
.header__ai-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 32px;
  padding: 0 12px;
  border: none;
  border-radius: 8px;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  box-shadow: 0 2px 6px rgba(59, 130, 246, 0.25);
  transition: all 0.2s var(--ease-out);
}

.header__ai-btn:hover {
  box-shadow: 0 3px 10px rgba(59, 130, 246, 0.35);
}

.header__ai-spark {
  font-size: 13px;
  line-height: 1;
}

/* 图标按钮通用样式 */
.header__icon-btn {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--text-secondary);
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
}

.header__icon-btn:hover {
  background: var(--sidebar-hover);
  color: var(--text-primary);
}

/* 通知 */
.header__notice {
  position: relative;
}

.header__notice-badge {
  position: absolute;
  top: 2px;
  right: 2px;
  min-width: 14px;
  height: 14px;
  padding: 0 4px;
  border-radius: 7px;
  background: var(--danger);
  color: #fff;
  font-size: 9px;
  font-weight: 600;
  line-height: 14px;
  text-align: center;
}

.header__notice-panel {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  width: 300px;
  border-radius: 12px;
  background: var(--bg-card);
  backdrop-filter: blur(12px);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-lg);
  overflow: hidden;
  z-index: 100;
}

.notice-panel__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px;
  border-bottom: 1px solid var(--border);
}

.notice-panel__header strong {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
}

.notice-panel__mark {
  border: none;
  background: none;
  color: var(--accent);
  font-size: 11px;
  cursor: pointer;
}

.notice-panel__list {
  max-height: 240px;
  overflow-y: auto;
}

.notice-panel__empty {
  padding: 24px 14px;
  text-align: center;
  font-size: 12px;
  color: var(--text-muted);
}

.notice-panel__item {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 10px 14px;
  border-bottom: 1px solid var(--border);
  cursor: pointer;
  transition: background 0.2s var(--ease-out);
}

.notice-panel__item:hover {
  background: var(--sidebar-hover);
}

.notice-panel__item:last-child {
  border-bottom: none;
}

.notice-panel__item.is-unread {
  background: var(--accent-soft);
}

.notice-panel__dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  margin-top: 5px;
  flex-shrink: 0;
}

.notice-panel__dot.is-warning { background: var(--warning); }
.notice-panel__dot.is-info { background: var(--accent); }
.notice-panel__dot.is-danger { background: var(--danger); }

.notice-panel__content {
  flex: 1;
  min-width: 0;
}

.notice-panel__content strong {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-primary);
}

.notice-panel__content span {
  display: block;
  margin-top: 2px;
  font-size: 11px;
  color: var(--text-secondary);
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.notice-panel__content time {
  display: block;
  margin-top: 3px;
  font-size: 10px;
  color: var(--text-muted);
}

.notice-panel__footer {
  padding: 8px 14px;
  border-top: 1px solid var(--border);
  text-align: center;
}

.notice-panel__footer button {
  border: none;
  background: none;
  color: var(--accent);
  font-size: 12px;
  cursor: pointer;
}

/* 快捷操作 */
.header__quick {
  position: relative;
}

.header__quick-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 32px;
  padding: 0 12px;
  border: none;
  border-radius: 8px;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  box-shadow: 0 2px 6px rgba(59, 130, 246, 0.25);
  transition: all 0.2s var(--ease-out);
}

.header__quick-btn:hover {
  box-shadow: 0 3px 10px rgba(59, 130, 246, 0.35);
}

.header__quick-arrow {
  transition: transform 0.2s var(--ease-out);
}

.header__quick.is-open .header__quick-arrow {
  transform: rotate(180deg);
}

.header__quick-panel {
  position: absolute;
  top: calc(100% + 6px);
  right: 0;
  width: 150px;
  border-radius: 10px;
  background: var(--bg-card);
  backdrop-filter: blur(12px);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-lg);
  overflow: hidden;
  z-index: 100;
}

.quick-panel__item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 9px 14px;
  border: none;
  background: none;
  color: var(--text-primary);
  font-size: 12px;
  text-align: left;
  cursor: pointer;
  transition: all 0.15s var(--ease-out);
}

.quick-panel__item:hover {
  background: var(--sidebar-hover);
  color: var(--accent);
}

.quick-panel__item:first-child {
  border-radius: 10px 10px 0 0;
}

.quick-panel__item:last-child {
  border-radius: 0 0 10px 10px;
}

/* 用户头像 */
.header__profile {
  position: relative;
}

.header__profile-btn {
  display: flex;
  align-items: center;
  padding: 3px;
  border: none;
  border-radius: 8px;
  background: transparent;
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
}

.header__profile-btn:hover,
.header__profile.is-open .header__profile-btn {
  background: var(--sidebar-hover);
}

.header__avatar {
  width: 28px;
  height: 28px;
  border-radius: 6px;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 11px;
  font-weight: 700;
  color: #fff;
}

.header__profile-panel {
  position: absolute;
  top: calc(100% + 6px);
  right: 0;
  width: 180px;
  border-radius: 10px;
  background: var(--bg-card);
  backdrop-filter: blur(12px);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-lg);
  overflow: hidden;
  z-index: 100;
}

.profile-panel__user {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
}

.profile-panel__avatar {
  width: 36px;
  height: 36px;
  border-radius: 8px;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 700;
  color: #fff;
}

.profile-panel__info strong {
  display: block;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
}

.profile-panel__info span {
  display: block;
  margin-top: 2px;
  font-size: 11px;
  color: var(--text-secondary);
}

.profile-panel__divider {
  height: 1px;
  background: var(--border);
  margin: 4px 0;
}

.profile-panel__item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 9px 14px;
  border: none;
  background: none;
  color: var(--text-primary);
  font-size: 12px;
  text-align: left;
  cursor: pointer;
  transition: all 0.15s var(--ease-out);
}

.profile-panel__item:hover {
  background: var(--sidebar-hover);
  color: var(--accent);
}

.profile-panel__item--danger {
  color: var(--danger);
}

.profile-panel__item--danger:hover {
  background: var(--danger-bg);
}

/* 下拉动画 */
.dropdown-enter-active,
.dropdown-leave-active {
  transition: all 0.15s var(--ease-out);
}

.dropdown-enter-from,
.dropdown-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}
</style>
