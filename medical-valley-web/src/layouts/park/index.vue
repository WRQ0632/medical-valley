<script setup lang="ts">
import { computed, ref, provide } from 'vue'
import { useRoute } from 'vue-router'
import ParkHeader from '@/components/layout/ParkHeader.vue'
import ParkSidebar from '@/components/layout/ParkSidebar.vue'
import ChatWidget from '@/components/ai/ChatWidget.vue'
import { useMediaQuery } from '@/composables/useMediaQuery'
import { useTheme } from '@/composables/useTheme'

const route = useRoute()
const collapsed = ref(false)
const { theme, toggleTheme } = useTheme('park-theme')
// 园区助手面板开关
const aiOpen = ref(false)
// ≥1440px 时面板作为页面右侧单独一列推挤主内容；否则为盖在页面上的抽屉
const isWide = useMediaQuery('(min-width: 1440px)')

// 用户信息
const currentUser = ref({
  name: localStorage.getItem('park-user-name') || '总管理员',
  role: ({ super: '总管理员', park: '园区管理', property: '物业管理' } as Record<string, string>)[localStorage.getItem('park-user-role') ?? ''] ?? '园区管理',
})

provide('currentUser', currentUser)

const pageTitle = computed(() => String(route.meta.title ?? '园区管理'))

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
  transition: background-color var(--motion-normal) var(--ease-out);
}

.app-layout__main {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
  height: 100vh;
  overflow: hidden;
  container: park-main / inline-size;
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
  transition: background-color var(--motion-fast) var(--ease-out);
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
  transition: width var(--motion-panel) var(--ease-out);
}

.ai-dock--open {
  width: 480px;
}

/* 页面切换动画 */
.page-enter-active,
.page-leave-active {
  transition:
    opacity var(--motion-normal) var(--ease-out),
    transform var(--motion-normal) var(--ease-out);
}

.page-enter-from {
  opacity: 0;
  transform: translateY(4px);
}

.page-leave-to {
  opacity: 0;
  transform: translateY(-4px);
}
</style>
