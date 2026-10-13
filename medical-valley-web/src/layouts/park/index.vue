<script setup lang="ts">
import { computed, onMounted, ref, watch, provide } from 'vue'
import { useRoute } from 'vue-router'
import ParkHeader from '@/components/layout/ParkHeader.vue'
import ParkSidebar from '@/components/layout/ParkSidebar.vue'
import ChatWidget from '@/components/ai/ChatWidget.vue'
import { useMediaQuery } from '@/composables/useMediaQuery'

const route = useRoute()
const collapsed = ref(false)
const theme = ref<'light' | 'dark'>('light')
// 园区助手面板开关
const aiOpen = ref(false)
// ≥1440px 时面板作为页面右侧单独一列推挤主内容；否则为盖在页面上的抽屉
const isWide = useMediaQuery('(min-width: 1440px)')

// 用户信息
const currentUser = ref({
  name: localStorage.getItem('park-user-name') || '超级管理员',
  role: localStorage.getItem('park-user-role') || '园区运营中心',
})

provide('currentUser', currentUser)

const pageTitle = computed(() => String(route.meta.title ?? '园区运营管理平台'))

const applyTheme = (value: 'light' | 'dark') => {
  theme.value = value
  localStorage.setItem('park-theme', value)
  // 同步 Element Plus 暗色模式（html.dark）
  document.documentElement.classList.toggle('dark', value === 'dark')
}

const toggleTheme = () => {
  applyTheme(theme.value === 'light' ? 'dark' : 'light')
}

onMounted(() => {
  const savedTheme = localStorage.getItem('park-theme')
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
</script>

<template>
  <div class="app-layout" :class="[{ 'is-collapsed': collapsed }, `theme-${theme}`]">
    <!-- 侧边栏 -->
    <ParkSidebar v-model:collapsed="collapsed" />

    <!-- 主内容区 -->
    <div class="app-layout__main">
      <!-- 头部 -->
      <ParkHeader
        :title="pageTitle"
        :collapsed="collapsed"
        :theme="theme"
        @toggle-menu="collapsed = !collapsed"
        @toggle-theme="toggleTheme"
        @toggle-ai="aiOpen = !aiOpen"
      />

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
      <ChatWidget v-model:open="aiOpen" scope="park" :docked="isWide" />
    </div>
  </div>
</template>

<style>
/* CSS 变量 - 全局主题系统 */
:root,
[data-theme="light"] {
  /* 背景色 */
  --bg-primary: #f8fafc;
  --bg-secondary: #f1f5f9;
  --bg-card: rgba(255, 255, 255, 0.85);
  --bg-card-hover: rgba(255, 255, 255, 0.98);

  /* 侧边栏 */
  --sidebar-bg: #ffffff;
  --sidebar-border: rgba(226, 232, 240, 0.8);
  --sidebar-text: #475569;
  --sidebar-text-hover: #1e293b;
  --sidebar-text-active: #3b82f6;
  --sidebar-hover: rgba(59, 130, 246, 0.06);
  --sidebar-active-bg: rgba(59, 130, 246, 0.1);

  /* 文字 */
  --text-primary: #1e293b;
  --text-secondary: #64748b;
  --text-muted: #94a3b8;

  /* 强调色 */
  --accent: #3b82f6;
  --accent-hover: #2563eb;
  --accent-soft: rgba(59, 130, 246, 0.08);
  --cyan: #06b6d4;
  --orange: #f97316;
  --purple: #8b5cf6;

  /* 边框 */
  --border: rgba(226, 232, 240, 0.7);
  --border-hover: #cbd5e1;

  /* 阴影 */
  --shadow-sm: 0 1px 3px rgba(0, 0, 0, 0.04);
  --shadow-md: 0 4px 12px -2px rgba(0, 0, 0, 0.08);
  --shadow-lg: 0 12px 28px -8px rgba(0, 0, 0, 0.12);

  /* 状态色 */
  --success: #22c55e;
  --success-bg: rgba(34, 197, 94, 0.1);
  --danger: #ef4444;
  --danger-bg: rgba(239, 68, 68, 0.1);
  --warning: #f59e0b;
  --warning-bg: rgba(251, 191, 36, 0.15);

  /* 动画 */
  --ease-out: cubic-bezier(0.4, 0, 0.2, 1);
  --ease-spring: cubic-bezier(0.34, 1.56, 0.64, 1);
}

[data-theme="dark"] {
  /* 背景色 */
  --bg-primary: #0a0f1a;
  --bg-secondary: #111827;
  --bg-card: rgba(17, 24, 39, 0.85);
  --bg-card-hover: rgba(17, 24, 39, 0.98);

  /* 侧边栏 */
  --sidebar-bg: rgba(17, 24, 39, 0.95);
  --sidebar-border: rgba(51, 65, 85, 0.6);
  --sidebar-text: #94a3b8;
  --sidebar-text-hover: #f1f5f9;
  --sidebar-text-active: #60a5fa;
  --sidebar-hover: rgba(255, 255, 255, 0.04);
  --sidebar-active-bg: rgba(96, 165, 250, 0.12);

  /* 文字 */
  --text-primary: #f1f5f9;
  --text-secondary: #94a3b8;
  --text-muted: #64748b;

  /* 强调色 */
  --accent: #60a5fa;
  --accent-hover: #3b82f6;
  --accent-soft: rgba(96, 165, 250, 0.12);
  --cyan: #22d3ee;
  --orange: #fb923c;
  --purple: #a78bfa;

  /* 边框 */
  --border: rgba(51, 65, 85, 0.6);
  --border-hover: #475569;

  /* 阴影 */
  --shadow-sm: 0 1px 3px rgba(0, 0, 0, 0.3);
  --shadow-md: 0 4px 12px -2px rgba(0, 0, 0, 0.4);
  --shadow-lg: 0 12px 28px -8px rgba(0, 0, 0, 0.5);

  /* 状态色 */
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

/* Webkit 滚动条样式 - 后台管理系统风格 */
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
  transition: background 0.2s;
}

.app-layout__content::-webkit-scrollbar-thumb:hover {
  background: var(--text-muted);
}

.app-layout__content::-webkit-scrollbar-corner {
  background: transparent;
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

/* 页面切换动画 */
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
</style>
