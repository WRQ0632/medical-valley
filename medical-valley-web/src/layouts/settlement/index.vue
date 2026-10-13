<script setup lang="ts">
import { computed, onMounted, ref, watch, provide, type Component } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  OfficeBuilding,
  Document,
  Bell,
  ChatDotSquare,
  ChatLineRound,
  House,
  Service,
  User,
} from '@element-plus/icons-vue'
import ChatWidget from '@/components/ai/ChatWidget.vue'
import { useMediaQuery } from '@/composables/useMediaQuery'
import { settlementLogout } from '@/services/settlement'

const route = useRoute()
const router = useRouter()
const collapsed = ref(false)
const theme = ref<'light' | 'dark'>('light')
// 园区助手面板开关
const aiOpen = ref(false)
// ≥1440px 时面板作为页面右侧单独一列推挤主内容；否则为盖在页面上的抽屉
const isWide = useMediaQuery('(min-width: 1440px)')

// 用户信息
const currentUser = ref({
  name: localStorage.getItem('settlement-user-name') || '企业用户',
  company: localStorage.getItem('settlement-user-company') || '企业名称',
})

provide('currentUser', currentUser)

const applyTheme = (value: 'light' | 'dark') => {
  theme.value = value
  localStorage.setItem('settlement-theme', value)
  // 同步 Element Plus 暗色模式（html.dark）
  document.documentElement.classList.toggle('dark', value === 'dark')
}

onMounted(() => {
  const savedTheme = localStorage.getItem('settlement-theme')
  if (savedTheme === 'light' || savedTheme === 'dark') {
    applyTheme(savedTheme)
    return
  }
  applyTheme(window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light')
})

watch(theme, (value) => {
  document.documentElement.dataset.theme = value
  // 同步 Element Plus 暗色模式（html.dark）
  document.documentElement.classList.toggle('dark', value === 'dark')
})

// 侧边栏菜单条目：path 为空表示点击后开关园区助手面板而非路由跳转
interface SettlementMenuItem {
  label: string
  path?: string
  icon: Component
}

const menuGroups = computed<{ title: string; items: SettlementMenuItem[] }[]>(() => [
  {
    title: '工作台',
    items: [
      { label: '工作台首页', path: '/settlement/portal', icon: House },
      { label: '企业资料', path: '/settlement/profile', icon: User },
    ],
  },
  {
    title: '业务办理',
    items: [
      { label: '入驻申请', path: '/settlement/apply', icon: Document },
      { label: '我的合同', path: '/settlement/contract', icon: OfficeBuilding },
    ],
  },
  {
    title: '服务支持',
    items: [
      { label: '报修服务', path: '/settlement/repair', icon: ChatDotSquare },
      { label: '意见反馈', path: '/settlement/feedback', icon: ChatLineRound },
      { label: '公告通知', path: '/settlement/notice', icon: Bell },
      // 无 path 的条目点击后开关园区助手面板，不做路由跳转
      { label: '园区助手', icon: Service },
    ],
  },
])

const currentPath = computed(() => route.path)

const pageTitle = computed(() => String(route.meta.title ?? '企业服务平台'))

const goPage = (path?: string) => {
  if (path) {
    router.push(path)
    return
  }
  aiOpen.value = !aiOpen.value
}

const handleLogout = async () => {
  // 先撤销服务器会话；无论注销请求成败，本地会话键都必须全部清理
  try {
    await settlementLogout()
  } catch {
    // 网络失败时仍继续本地退出，避免用户被困在登录态
  } finally {
    localStorage.removeItem('settlement-token')
    localStorage.removeItem('settlement-user-name')
    localStorage.removeItem('settlement-user-company')
    localStorage.removeItem('settlement-user')
    router.push('/settlement/login')
  }
}
</script>

<template>
  <div class="app-layout" :class="[{ 'is-collapsed': collapsed }, `theme-${theme}`]">
    <!-- 侧边栏 -->
    <aside class="sidebar" :class="{ 'is-collapsed': collapsed }">
      <!-- Logo 区域 -->
      <div class="sidebar__brand">
        <div class="sidebar__brand-mark">
          <div class="sidebar__logo">
            <div class="logo-icon">
              <svg width="22" height="22" viewBox="0 0 24 24" fill="none">
                <rect x="3" y="3" width="7" height="7" rx="1.5" fill="currentColor" opacity="0.9"/>
                <rect x="14" y="3" width="7" height="7" rx="1.5" fill="currentColor" opacity="0.6"/>
                <rect x="3" y="14" width="7" height="7" rx="1.5" fill="currentColor" opacity="0.6"/>
                <rect x="14" y="14" width="7" height="7" rx="1.5" fill="currentColor" opacity="0.3"/>
              </svg>
            </div>
          </div>
        </div>
        <transition name="fade">
          <div v-if="!collapsed" class="sidebar__brand-text">
            <strong>医疗智谷产业园</strong>
            <span>企业服务平台</span>
          </div>
        </transition>
      </div>

      <!-- 菜单区域 -->
      <nav class="sidebar__nav">
        <div v-for="group in menuGroups" :key="group.title" class="sidebar__group">
          <transition name="fade">
            <p v-if="!collapsed" class="sidebar__group-title">{{ group.title }}</p>
          </transition>

          <div class="sidebar__group-items">
            <button
              v-for="item in group.items"
              :key="item.label"
              type="button"
              class="sidebar__item"
              :class="{ 'is-active': item.path && currentPath === item.path }"
              @click="goPage(item.path)"
            >
              <span class="sidebar__item-indicator"></span>
              <span class="sidebar__item-icon">
                <el-icon :size="18">
                  <component :is="item.icon" />
                </el-icon>
              </span>
              <transition name="fade">
                <span v-if="!collapsed" class="sidebar__item-label">{{ item.label }}</span>
              </transition>
            </button>
          </div>
        </div>
      </nav>

      <!-- 用户信息区域 -->
      <div v-if="!collapsed" class="sidebar__user">
        <div class="sidebar__user-info">
          <div class="sidebar__avatar">
            <span>{{ currentUser.name.charAt(0) }}</span>
          </div>
          <div class="sidebar__user-text">
            <strong>{{ currentUser.name }}</strong>
            <span>{{ currentUser.company }}</span>
          </div>
        </div>
        <button class="logout-btn" @click="handleLogout">
          退出登录
        </button>
      </div>
    </aside>

    <!-- 主内容区 -->
    <div class="app-layout__main">
      <!-- 顶栏：页面标题 + 园区助手入口 -->
      <header class="topbar">
        <h1 class="topbar__title">{{ pageTitle }}</h1>
        <button type="button" class="topbar__ai-btn" title="园区助手" @click="aiOpen = !aiOpen">
          <span class="topbar__ai-spark">✦</span>
          <span class="topbar__ai-label">园区助手</span>
        </button>
      </header>

      <!-- 页面内容 -->
      <main class="app-layout__content">
        <router-view v-slot="{ Component }">
          <transition name="page" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </div>

    <!-- 园区助手：宽屏推挤列（列容器控制宽度动画），窄屏在 ChatWidget 内部降级为抽屉 -->
    <div class="ai-dock" :class="{ 'ai-dock--open': aiOpen && isWide }">
      <ChatWidget v-model:open="aiOpen" scope="settlement" :docked="isWide" />
    </div>
  </div>
</template>

<style>
/* CSS 变量 - 蓝白主题 */
:root,
[data-theme="light"] {
  --bg-primary: #f8fafc;
  --bg-secondary: #f1f5f9;
  --bg-card: rgba(255, 255, 255, 0.85);
  --bg-card-hover: rgba(255, 255, 255, 0.98);
  --sidebar-bg: #ffffff;
  --sidebar-border: rgba(226, 232, 240, 0.8);
  --sidebar-text: #475569;
  --sidebar-text-hover: #1e293b;
  --sidebar-text-active: #3b82f6;
  --sidebar-hover: rgba(59, 130, 246, 0.06);
  --sidebar-active-bg: rgba(59, 130, 246, 0.1);
  --text-primary: #1e293b;
  --text-secondary: #64748b;
  --text-muted: #94a3b8;
  --accent: #3b82f6;
  --accent-hover: #2563eb;
  --accent-soft: rgba(59, 130, 246, 0.08);
  --cyan: #06b6d4;
  --orange: #f97316;
  --purple: #8b5cf6;
  --border: rgba(226, 232, 240, 0.7);
  --border-hover: #cbd5e1;
  --shadow-sm: 0 1px 3px rgba(0, 0, 0, 0.04);
  --shadow-md: 0 4px 12px -2px rgba(0, 0, 0, 0.08);
  --shadow-lg: 0 12px 28px -8px rgba(0, 0, 0, 0.12);
  --success: #22c55e;
  --success-bg: rgba(34, 197, 94, 0.1);
  --danger: #ef4444;
  --danger-bg: rgba(239, 68, 68, 0.1);
  --warning: #f59e0b;
  --warning-bg: rgba(251, 191, 36, 0.15);
  --ease-out: cubic-bezier(0.4, 0, 0.2, 1);
  --ease-spring: cubic-bezier(0.34, 1.56, 0.64, 1);
}

[data-theme="dark"] {
  --bg-primary: #0a0f1a;
  --bg-secondary: #111827;
  --bg-card: rgba(17, 24, 39, 0.85);
  --bg-card-hover: rgba(17, 24, 39, 0.98);
  --sidebar-bg: rgba(17, 24, 39, 0.95);
  --sidebar-border: rgba(51, 65, 85, 0.6);
  --sidebar-text: #94a3b8;
  --sidebar-text-hover: #f1f5f9;
  --sidebar-text-active: #60a5fa;
  --sidebar-hover: rgba(255, 255, 255, 0.04);
  --sidebar-active-bg: rgba(96, 165, 250, 0.12);
  --text-primary: #f1f5f9;
  --text-secondary: #94a3b8;
  --text-muted: #64748b;
  --accent: #60a5fa;
  --accent-hover: #3b82f6;
  --accent-soft: rgba(96, 165, 250, 0.12);
  --cyan: #22d3ee;
  --orange: #fb923c;
  --purple: #a78bfa;
  --border: rgba(51, 65, 85, 0.6);
  --border-hover: #475569;
  --shadow-sm: 0 1px 3px rgba(0, 0, 0, 0.3);
  --shadow-md: 0 4px 12px -2px rgba(0, 0, 0, 0.4);
  --shadow-lg: 0 12px 28px -8px rgba(0, 0, 0, 0.5);
  --success: #22c55e;
  --success-bg: rgba(34, 197, 94, 0.15);
  --danger: #ef4444;
  --danger-bg: rgba(239, 68, 68, 0.15);
  --warning: #f59e0b;
  --warning-bg: rgba(251, 191, 36, 0.15);
}
</style>

<style scoped>
:global(html),
:global(body),
:global(#app) {
  margin: 0;
  padding: 0;
  width: 100%;
  height: 100%;
  overflow: hidden;
}

.app-layout {
  display: flex;
  width: 100vw;
  height: 100vh;
  background: var(--bg-primary);
  overflow: hidden;
  transition: background-color 0.3s var(--ease-out);
}

.app-layout__main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
  height: 100vh;
  overflow: hidden;
}

/* 顶栏 */
.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  height: 52px;
  padding: 0 16px;
  background: var(--bg-card);
  border-bottom: 1px solid var(--border);
  flex-shrink: 0;
}

.topbar__title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: var(--text-primary);
}

/* 园区助手入口：主色蓝底白字文字按钮 */
.topbar__ai-btn {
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

.topbar__ai-btn:hover {
  box-shadow: 0 3px 10px rgba(59, 130, 246, 0.35);
}

.topbar__ai-spark {
  font-size: 13px;
  line-height: 1;
}

/* 手机宽度：顶栏按钮只显示 ✦ 图标 */
@media (max-width: 768px) {
  .topbar__ai-label {
    display: none;
  }

  .topbar__ai-btn {
    width: 32px;
    padding: 0;
    justify-content: center;
  }
}

/* 园区助手推挤列：宽度 0 → 480px 动画，把主内容往左挤（仅 ≥1440px 生效） */
.ai-dock {
  flex-shrink: 0;
  width: 0;
  overflow: hidden;
  transition: width 0.25s var(--ease-out);
}

.ai-dock--open {
  width: 480px;
}

.app-layout__content {
  flex: 1;
  padding: 8px 10px;
  overflow-y: auto;
  overflow-x: hidden;
  display: flex;
  flex-direction: column;
  box-sizing: border-box;
  scrollbar-width: thin;
  scrollbar-color: var(--border-hover) transparent;
}

.app-layout__content::-webkit-scrollbar {
  width: 6px;
  height: 6px;
}

.app-layout__content::-webkit-scrollbar-track {
  background: transparent;
  border-radius: 3px;
}

.app-layout__content::-webkit-scrollbar-thumb {
  background: var(--border-hover);
  border-radius: 3px;
}

.app-layout__content::-webkit-scrollbar-thumb:hover {
  background: var(--text-muted);
}

.app-layout__content::-webkit-scrollbar-corner {
  background: transparent;
}

.page-enter-active,
.page-leave-active {
  transition: all 0.3s var(--ease-out);
}

.page-enter-from {
  opacity: 0;
  transform: translateY(8px);
}

.page-leave-to {
  opacity: 0;
  transform: translateY(-8px);
}

/* 侧边栏 */
.sidebar {
  position: relative;
  display: flex;
  flex-direction: column;
  width: 228px;
  height: 100vh;
  padding: 14px 10px 12px;
  box-sizing: border-box;
  background: var(--sidebar-bg);
  border-right: 1px solid var(--sidebar-border);
  overflow: hidden;
  transition:
    width 0.35s var(--ease-out),
    background-color 0.35s var(--ease-out),
    border-color 0.35s var(--ease-out);
  flex-shrink: 0;
}

.sidebar.is-collapsed {
  width: 76px;
}

.sidebar__brand {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
  padding: 4px 10px 10px;
  margin-bottom: 8px;
}

.sidebar.is-collapsed .sidebar__brand {
  align-items: center;
  padding-inline: 0;
}

.sidebar__brand-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
}

.sidebar:not(.is-collapsed) .sidebar__brand-mark {
  justify-content: flex-start;
}

.sidebar__logo {
  width: 34px;
  height: 34px;
  border-radius: 11px;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  color: #fff;
  box-shadow: 0 2px 8px rgba(59, 130, 246, 0.3);
  transition: all 0.3s var(--ease-out);
}

.sidebar__brand:hover .sidebar__logo {
  transform: scale(1.05);
  box-shadow: 0 4px 12px rgba(59, 130, 246, 0.4);
}

.logo-icon {
  display: flex;
  align-items: center;
  justify-content: center;
}

.sidebar__brand-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
  gap: 1px;
}

.sidebar__brand-text strong {
  font-size: 13px;
  font-weight: 700;
  color: var(--text-primary);
  line-height: 1.15;
  letter-spacing: -0.02em;
  transition: color 0.3s var(--ease-out);
}

.sidebar__brand-text span {
  font-size: 10px;
  color: var(--text-muted);
  line-height: 1.2;
  transition: color 0.3s var(--ease-out);
}

/* 菜单 */
.sidebar__nav {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 4px 2px 78px;
  scrollbar-width: none;
}

.sidebar__nav::-webkit-scrollbar {
  display: none;
}

.sidebar__group {
  margin-bottom: 14px;
}

.sidebar__group-title {
  margin: 0 10px 6px;
  padding: 0;
  font-size: 11px;
  font-weight: 600;
  color: var(--text-secondary);
  letter-spacing: 0.01em;
  opacity: 0.84;
  transition: color 0.3s var(--ease-out);
  text-align: left;
}

.sidebar__group-items {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.sidebar__item {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: flex-start;
  gap: 11px;
  width: 100%;
  min-height: 42px;
  padding: 0 12px;
  border: none;
  background: transparent;
  color: var(--sidebar-text);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
  box-sizing: border-box;
  text-align: left;
  border-radius: 10px;
}

.sidebar.is-collapsed .sidebar__item {
  justify-content: center;
  padding-inline: 0;
}

.sidebar__item:hover {
  background: transparent;
  color: var(--sidebar-text-hover);
}

.sidebar__item:hover::before {
  content: '';
  position: absolute;
  inset: 3px 0;
  border-radius: 10px;
  background: var(--sidebar-hover);
  z-index: 0;
}

.sidebar__item.is-active {
  background: transparent;
  color: var(--sidebar-text-active);
}

.sidebar__item.is-active::before {
  content: '';
  position: absolute;
  inset: 2px 0;
  border-radius: 10px;
  background: var(--sidebar-active-bg);
  z-index: 0;
}

.sidebar__item-indicator {
  position: absolute;
  left: 0;
  top: 8px;
  bottom: 8px;
  width: 3px;
  border-radius: 999px;
  background: transparent;
  z-index: 1;
}

.sidebar__item.is-active .sidebar__item-indicator {
  background: currentColor;
}

.sidebar__item-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  transition: all 0.2s var(--ease-spring);
  position: relative;
  z-index: 1;
}

.sidebar__item:hover .sidebar__item-icon {
  transform: scale(1.04);
}

.sidebar__item.is-active .sidebar__item-icon {
  color: var(--accent);
}

.sidebar__item-label {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  position: relative;
  z-index: 1;
  flex: 1;
  line-height: 1;
}

/* 用户信息 */
.sidebar__user {
  position: absolute;
  bottom: 0;
  left: 0;
  right: 0;
  padding: 10px 10px 12px;
  border-top: 1px solid var(--border);
  background: var(--sidebar-bg);
  box-sizing: border-box;
}

.sidebar__user-info {
  display: flex;
  align-items: center;
  justify-content: flex-start;
  gap: 9px;
  padding: 8px 10px;
  border-radius: 12px;
}

.sidebar__avatar {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
  font-weight: 700;
  color: #fff;
  flex-shrink: 0;
  box-shadow: 0 2px 6px rgba(59, 130, 246, 0.25);
}

.sidebar__user-text {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.sidebar__user-text strong {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  transition: color 0.3s var(--ease-out);
}

.sidebar__user-text span {
  font-size: 10px;
  color: var(--text-secondary);
  margin-top: 1px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  transition: color 0.3s var(--ease-out);
}

.logout-btn {
  width: 100%;
  margin-top: 8px;
  padding: 8px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: transparent;
  color: var(--text-secondary);
  font-size: 12px;
  cursor: pointer;
  transition: all 0.2s var(--ease-out);
}

.logout-btn:hover {
  border-color: var(--danger);
  color: var(--danger);
  background: var(--danger-bg);
}

.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.2s var(--ease-out);
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>
