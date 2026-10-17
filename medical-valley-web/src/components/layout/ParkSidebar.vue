<script setup lang="ts">
import {
  ElIcon,
} from 'element-plus'

import {
  Bell,
  ChatDotSquare,
  DataBoard,
  Document,
  Files,
  House,
  MagicStick,
  OfficeBuilding,
  Tools,
  User,
  Van,
} from '@element-plus/icons-vue'
import { computed, inject } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import type { RoleCode } from '@/router/routes'

defineProps<{
  collapsed: boolean
}>()

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

// 获取用户角色
const currentUserRole = computed<RoleCode>(() => {
  return (authStore.userInfo?.role as RoleCode) || 'park'
})

// 注入用户信息
const currentUser = inject<{ name: string; role: string }>('currentUser', {
  name: '总管理员',
  role: 'park',
})

const menuGroups = computed(() => {
  const role = currentUserRole.value
  const allGroups = [
    {
      title: '总览',
      items: [{ label: '园区概况', path: '/park/dashboard', icon: DataBoard, roles: ['super', 'park', 'property'] as RoleCode[] }],
    },
    {
      title: '园区管理',
      items: [
        { label: '园区企业', path: '/park/enterprise', icon: OfficeBuilding, roles: ['super', 'park'] as RoleCode[] },
        { label: '园区场地', path: '/park/space', icon: House, roles: ['super', 'park'] as RoleCode[] },
        { label: '入驻申请', path: '/park/apply', icon: Document, roles: ['super', 'park'] as RoleCode[] },
        { label: '企业合同', path: '/park/contract', icon: Files, roles: ['super', 'park'] as RoleCode[] },
      ],
    },
    {
      title: '运营服务',
      items: [
        { label: '车位管理', path: '/park/parking', icon: Van, roles: ['super', 'park', 'property'] as RoleCode[] },
        { label: '报修处理', path: '/park/repair', icon: Tools, roles: ['super', 'park', 'property'] as RoleCode[] },
        { label: '园区公告', path: '/park/notice', icon: Bell, roles: ['super', 'park', 'property'] as RoleCode[] },
        { label: '意见反馈', path: '/park/feedback', icon: ChatDotSquare, roles: ['super', 'park', 'property'] as RoleCode[] },
      ],
    },
    {
      title: '系统管理',
      items: [
        { label: '企业账号', path: '/park/enterprise-accounts', icon: User, roles: ['super', 'park', 'property'] as RoleCode[] },
        { label: '管理账号', path: '/park/admin', icon: User, roles: ['super'] as RoleCode[] },
        { label: '助手设置', path: '/park/ai-setting', icon: MagicStick, roles: ['super'] as RoleCode[] },
        { label: '助手资料', path: '/park/knowledge', icon: Files, roles: ['super'] as RoleCode[] },
      ],
    },
  ]

  // 根据角色过滤菜单
  return allGroups
    .map(group => ({
      ...group,
      items: group.items.filter(item => !item.roles || item.roles.includes(role)),
    }))
    .filter(group => group.items.length > 0)
})

const currentPath = computed(() => route.path)

const goPage = (path: string) => {
  router.push(path)
}
</script>

<template>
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
          <span>园区管理</span>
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
            :key="item.path"
            type="button"
            class="sidebar__item"
            :class="{ 'is-active': currentPath === item.path }"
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
    <transition name="fade">
      <div v-if="!collapsed" class="sidebar__user">
        <div class="sidebar__user-info">
          <div class="sidebar__avatar">
            <span>{{ currentUser.name.charAt(0) }}</span>
          </div>
          <div class="sidebar__user-text">
            <strong>{{ currentUser.name }}</strong>
            <span>{{ currentUser.role }}</span>
          </div>
        </div>
      </div>
    </transition>
  </aside>
</template>

<style scoped>
.sidebar {
  --sidebar-width-duration: 250ms;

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
    width var(--sidebar-width-duration) var(--ease-out),
    background-color var(--motion-normal) var(--ease-out),
    border-color var(--motion-normal) var(--ease-out);
  flex-shrink: 0;
}

.sidebar.is-collapsed {
  width: 76px;
}

/* 展开时先给侧栏留出宽度；收起时让文字早于侧栏完成淡出。 */
.fade-enter-active {
  transition:
    opacity var(--motion-normal) var(--ease-out) 40ms,
    transform var(--motion-normal) var(--ease-out) 40ms;
}

.fade-leave-active {
  transition:
    opacity var(--motion-fast) var(--ease-out),
    transform var(--motion-fast) var(--ease-out);
}

.fade-enter-from,
.fade-leave-to {
  opacity: 0;
  transform: translateX(-2px);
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
  transition:
    transform var(--motion-fast) var(--ease-out),
    box-shadow var(--motion-fast) var(--ease-out);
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
  transition: color var(--motion-normal) var(--ease-out);
}

.sidebar__brand-text span {
  font-size: 10px;
  color: var(--text-muted);
  line-height: 1.2;
  transition: color var(--motion-normal) var(--ease-out);
}

/* 菜单 */
.sidebar__nav {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  padding: 4px 2px 8px;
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
  transition: color var(--motion-normal) var(--ease-out);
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
  transition: background-color var(--motion-fast) var(--ease-out), color var(--motion-fast) var(--ease-out);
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
  transition: transform var(--motion-fast) var(--ease-out), color var(--motion-fast) var(--ease-out);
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
  flex-shrink: 0;
  margin: 0 -10px -12px;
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
  transition: color var(--motion-normal) var(--ease-out);
}

.sidebar__user-text span {
  font-size: 10px;
  color: var(--text-secondary);
  margin-top: 1px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  transition: color var(--motion-normal) var(--ease-out);
}
</style>
