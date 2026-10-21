<script setup lang="ts">
import {
  ElIcon,
} from 'element-plus'

import { computed, reactive, ref, watch, provide, type Component } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  OfficeBuilding,
  Document,
  Bell,
  ChatDotSquare,
  ChatLineRound,
  Expand,
  Fold,
  House,
  User,
} from '@element-plus/icons-vue'
import ChatWidget from '@/components/ai/ChatWidget.vue'
import ThemeToggleButton from '@/components/common/ThemeToggleButton.vue'
import { useMediaQuery } from '@/composables/useMediaQuery'
import { useTheme, type ThemeTransitionOrigin } from '@/composables/useTheme'
import { useSettlementAuthStore } from '@/stores/settlementAuth'

const route = useRoute()
const router = useRouter()
const settlementAuth = useSettlementAuthStore()
settlementAuth.initAuth()
const collapsed = ref(false)
// 窄屏（≤1100px）强制图标栏，手动展开仅在宽屏生效
const narrow = useMediaQuery('(max-width: 1100px)')
// 实际折叠态 = 手动折叠 || 窄屏强制
const isCollapsed = computed(() => collapsed.value || narrow.value)
const { theme, toggleTheme } = useTheme('settlement-theme')
// 园区助手面板开关
const aiOpen = ref(false)
// ≥1440px 时面板作为页面右侧单独一列推挤主内容；否则为盖在页面上的抽屉
const isWide = useMediaQuery('(min-width: 1440px)')
// 企业首页已内嵌对话工作台，布局层不再渲染助手面板
const isPortalHome = computed(() => route.path === '/settlement/portal')
// 离开首页时若助手抽屉处于打开态则关闭，避免空推挤列残留（对话状态在 useAiChat 中共享，不丢失）
watch(isPortalHome, (value) => {
  if (value) aiOpen.value = false
})

// 为企业功能页注入稳定的展示模型；认证数据由 store 统一维护。
const currentUser = reactive({ name: '企业用户', company: '企业名称' })
watch(() => settlementAuth.user, (user) => {
  currentUser.name = user?.account || '企业用户'
  currentUser.company = user?.enterpriseName || '企业名称'
}, { immediate: true })

provide('currentUser', currentUser)

// 侧边栏菜单条目：助手入口已从菜单收口——首页内嵌对话工作台 + 其他页顶栏按钮，
// 对话状态由 useAiChat 按 scope 共享，两种入口互不丢失
interface SettlementMenuItem {
  label: string
  path: string
  icon: Component
}

const menuGroups = computed<{ title: string; items: SettlementMenuItem[] }[]>(() => [
  {
    title: '常用功能',
    items: [
      { label: '企业首页', path: '/settlement/portal', icon: House },
      { label: '企业资料', path: '/settlement/profile', icon: User },
    ],
  },
  {
    title: '入驻业务',
    items: [
      { label: '入驻申请', path: '/settlement/apply', icon: Document },
      { label: '我的合同', path: '/settlement/contract', icon: OfficeBuilding },
    ],
  },
  {
    title: '园区服务',
    items: [
      { label: '设施报修', path: '/settlement/repair', icon: ChatDotSquare },
      { label: '意见反馈', path: '/settlement/feedback', icon: ChatLineRound },
      { label: '园区公告', path: '/settlement/notice', icon: Bell },
    ],
  },
])

const currentPath = computed(() => route.path)

const pageTitle = computed(() => String(route.meta.title ?? '企业服务'))

const handleThemeToggle = (origin: ThemeTransitionOrigin) => {
  toggleTheme(origin)
}

/** 工作台首页顶栏右侧显示日期（该页隐藏园区助手按钮，问候语并入顶栏标题旁） */
const today = new Date().toLocaleDateString('zh-CN', { year: 'numeric', month: 'long', day: 'numeric' })

const goPage = (path: string) => {
  router.push(path)
}

/** 手动折叠/展开：窄屏由媒体查询强制图标栏，此操作仅在宽屏生效 */
const toggleCollapsed = () => {
  if (narrow.value) {
    return
  }
  collapsed.value = !collapsed.value
}

/** 顶栏助手按钮：与工作台首页内嵌对话互斥，首页点击无操作 */
const toggleAiPanel = () => {
  if (isPortalHome.value) {
    return
  }
  aiOpen.value = !aiOpen.value
}

const handleLogout = async () => {
  // store 会在注销请求结束后统一清理本地会话，即使服务器暂时不可用也能退出。
  try {
    await settlementAuth.logout()
  } catch {
    // 网络失败时仍继续导航到登录页。
  } finally {
    router.push('/settlement/login')
  }
}
</script>

<template>
  <div class="app-layout" :class="[{ 'is-collapsed': isCollapsed }, `theme-${theme}`]">
    <!-- 侧边栏 -->
    <aside class="sidebar" :class="{ 'is-collapsed': isCollapsed }">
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
          <div v-if="!isCollapsed" class="sidebar__brand-info">
            <div class="sidebar__brand-text">
              <strong>医疗智谷产业园</strong>
              <span>企业服务</span>
            </div>
            <button
              type="button"
              class="sidebar__collapse sidebar__collapse--brand"
              :disabled="narrow"
              :title="narrow ? '窄屏下自动收起，宽屏可手动展开' : '收起菜单'"
              :aria-label="narrow ? '窄屏下自动收起，宽屏可手动展开' : '收起菜单'"
              @click="toggleCollapsed"
            >
              <el-icon :size="16"><Fold /></el-icon>
            </button>
          </div>
        </transition>
        <button
          v-if="isCollapsed"
          type="button"
          class="sidebar__collapse sidebar__collapse--collapsed"
          :disabled="narrow"
          :title="narrow ? '窄屏下自动收起，宽屏可手动展开' : '展开菜单'"
          :aria-label="narrow ? '窄屏下自动收起，宽屏可手动展开' : '展开菜单'"
          @click="toggleCollapsed"
        >
          <el-icon :size="16"><Expand /></el-icon>
        </button>
      </div>

      <!-- 菜单区域 -->
      <nav class="sidebar__nav">
        <div v-for="group in menuGroups" :key="group.title" class="sidebar__group">
          <transition name="fade">
            <p v-if="!isCollapsed" class="sidebar__group-title">{{ group.title }}</p>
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
                <span v-if="!isCollapsed" class="sidebar__item-label">{{ item.label }}</span>
              </transition>
            </button>
          </div>
        </div>
      </nav>

      <!-- 底部只保留账号与退出登录 -->
      <div v-if="!isCollapsed" class="sidebar__bottom">
        <div class="sidebar__user">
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
      </div>
    </aside>

    <!-- 主内容区 -->
    <div class="app-layout__main">
      <!-- 顶栏含主题按钮；首页显示日期，其他页面保留园区助手入口 -->
      <header class="topbar">
        <div class="topbar__left">
          <h1 class="topbar__title">{{ pageTitle }}</h1>
          <span v-if="isPortalHome" class="topbar__greeting">欢迎回来，{{ currentUser.name }}！{{ currentUser.company }}</span>
        </div>
        <div class="topbar__actions">
          <span v-if="isPortalHome" class="topbar__date">{{ today }}</span>
          <button v-else type="button" class="topbar__ai-btn" title="园区助手" @click="toggleAiPanel">
            <span class="topbar__ai-spark">✦</span>
            <span class="topbar__ai-label">园区助手</span>
          </button>
          <ThemeToggleButton :theme="theme" @toggle="handleThemeToggle" />
        </div>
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

    <!-- 园区助手：宽屏推挤列（列容器控制宽度动画），窄屏在 ChatWidget 内部降级为抽屉；
         企业首页已内嵌对话工作台，该路由下不再渲染布局层面板 -->
    <div class="ai-dock" :class="{ 'ai-dock--open': aiOpen && isWide }">
      <ChatWidget v-if="!isPortalHome" v-model:open="aiOpen" scope="settlement" :docked="isWide" />
    </div>
  </div>
</template>


<style scoped src="./index.css"></style>
