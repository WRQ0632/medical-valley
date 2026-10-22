<script setup lang="ts">
import {
  ElMessage,
  ElIcon,
} from 'element-plus'

import {
  ArrowDown,
  Bell,
  Calendar,
  ChatDotSquare,
  Expand,
  Fold,
  Search,
  User,
  Setting,
} from '@element-plus/icons-vue'
import { ref, computed, onMounted, onUnmounted, inject } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { getNotificationInbox, markAllNotificationsRead, type NoticeInboxItem } from '@/services/notice'
import ThemeToggleButton from '@/components/common/ThemeToggleButton.vue'
import type { ThemeTransitionOrigin } from '@/composables/useTheme'

defineProps<{
  title: string
  collapsed: boolean
  theme: 'light' | 'dark'
}>()

defineEmits<{
  toggleMenu: []
  toggleTheme: [origin: ThemeTransitionOrigin]
  toggleAi: []
}>()

const router = useRouter()
const authStore = useAuthStore()

// 注入用户信息
const currentUser = inject<{ name: string; role: string }>('currentUser', {
  name: '总管理员',
  role: '园区运营中心',
})

const searchFocused = ref(false)
const searchQuery = ref('')
const searchInputRef = ref<HTMLInputElement | null>(null)

/** 顶栏搜索：回车进入园区搜索结果页 */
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
const NOTICE_TYPE_DOT: Record<NoticeInboxItem['type'], HeaderNotice['type']> = {
  park: 'info',
  activity: 'warning',
  system: 'danger',
  tips: 'info',
}

const notices = ref<HeaderNotice[]>([])

// 通知与已读状态由服务端按当前用户返回
const loadNotices = async () => {
  try {
    const data = await getNotificationInbox()
    notices.value = data.map((item) => ({
      id: item.id,
      type: NOTICE_TYPE_DOT[item.type] ?? 'info',
      title: item.title,
      desc: item.content,
      time: item.publishTime,
      read: item.hasRead,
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

const handleMarkAllRead = async () => {
  try {
    await markAllNotificationsRead()
    notices.value.forEach(n => n.read = true)
    ElMessage({ message: '已全部标记为已读', type: 'success', plain: true })
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '标记已读失败', type: 'error', plain: true })
  }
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
              <button type="button" @click="closeDropdowns(); router.push('/park/notice')">查看公告</button>
            </div>
          </div>
        </transition>
      </div>

      <!-- 主题切换 -->
      <ThemeToggleButton :theme="theme" @toggle="$emit('toggleTheme', $event)" />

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
              添加企业
            </button>
            <button type="button" class="quick-panel__item" @click="goCreate('/park/contract')">
              <el-icon :size="15"><ChatDotSquare /></el-icon>
              添加合同
            </button>
            <button type="button" class="quick-panel__item" @click="goCreate('/park/notice')">
              <el-icon :size="15"><Bell /></el-icon>
              编写公告
            </button>
            <button type="button" class="quick-panel__item" @click="goCreate('/park/repair')">
              <el-icon :size="15"><Setting /></el-icon>
              添加报修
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
            <button type="button" class="profile-panel__item" @click="router.push('/park/change-password')">
              修改密码
            </button>
            <button type="button" class="profile-panel__item profile-panel__item--danger" @click="handleLogout">
              退出登录
            </button>
          </div>
        </transition>
      </div>
    </div>
  </header>
</template>

<style scoped src="./ParkHeader.css"></style>
