/**
 * 路由配置模块
 * 定义应用的所有路由规则和权限控制
 */
import type { RouteRecordRaw } from 'vue-router'

/** 角色代码类型 */
export type RoleCode = 'super' | 'park' | 'property'

/**
 * 路由元信息接口
 */
export interface RouteMeta {
  title: string            // 路由标题（用于显示和权限控制）
  roles?: RoleCode[]       // 允许访问该路由的角色列表
}

// 扩展 vue-router 的路由元信息类型，使 to.meta.roles 获得类型推导
declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    roles?: RoleCode[]
  }
}

/**
 * 应用路由配置
 * 包含首页、帮助页、登录注册、企业端和园区管理端的路由
 */
export const routes: RouteRecordRaw[] = [
  { path: '/park/change-password', name: 'park-change-password', component: () => import('../views/password/index.vue') },
  { path: '/settlement/change-password', name: 'settlement-change-password', component: () => import('../views/password/index.vue') },
  // 首页重定向
  {
    path: '/',
    redirect: '/portal',
  },
  // 门户首页
  {
    path: '/portal',
    name: 'portal',
    component: () => import('../views/portal/index.vue'),
  },
  // 帮助页面
  {
    path: '/help',
    name: 'help',
    component: () => import('../views/help/index.vue'),
  },
  // 园区管理端登录页
  {
    path: '/park/login',
    name: 'park-login',
    component: () => import('../views/park/login/index.vue'),
  },
  // 企业端登录页
  {
    path: '/settlement/login',
    name: 'settlement-login',
    component: () => import('../views/settlement/login/index.vue'),
  },
  // 企业端注册页
  {
    path: '/settlement/register',
    name: 'settlement-register',
    component: () => import('../views/settlement/register/index.vue'),
  },
  // 企业端布局及子路由
  {
    path: '/settlement',
    component: () => import('../layouts/settlement/index.vue'),
    redirect: '/settlement/portal',
    children: [
      {
        path: 'portal',
        name: 'settlement-portal',
        meta: { title: '企业首页' },
        component: () => import('../views/settlement/portal/index.vue'),
      },
      {
        path: 'apply',
        name: 'settlement-apply',
        meta: { title: '入驻申请' },
        component: () => import('../views/settlement/apply/index.vue'),
      },
      {
        path: 'contract',
        name: 'settlement-contract',
        meta: { title: '我的合同' },
        component: () => import('../views/settlement/contract/index.vue'),
      },
      {
        path: 'repair',
        name: 'settlement-repair',
        meta: { title: '设施报修' },
        component: () => import('../views/settlement/repair/index.vue'),
      },
      {
        path: 'feedback',
        name: 'settlement-feedback',
        meta: { title: '意见反馈' },
        component: () => import('../views/settlement/feedback/index.vue'),
      },
      {
        path: 'profile',
        name: 'settlement-profile',
        meta: { title: '企业资料' },
        component: () => import('../views/settlement/profile/index.vue'),
      },
      {
        path: 'notice',
        name: 'settlement-notice',
        meta: { title: '园区公告' },
        component: () => import('../views/settlement/notice/index.vue'),
      },
    ],
  },
  // 园区管理端布局及子路由
  {
    path: '/park',
    component: () => import('../layouts/park/index.vue'),
    redirect: '/park/dashboard',
    children: [
      // 总览 - 所有人可见
      {
        path: 'dashboard',
        name: 'park-dashboard',
        meta: { title: '园区概况', roles: ['super', 'park', 'property'] },
        component: () => import('../views/park/dashboard/index.vue'),
      },
      {
        path: 'search',
        name: 'park-search',
        meta: { title: '园区搜索', roles: ['super', 'park', 'property'] },
        component: () => import('../views/park/search/index.vue'),
      },
      // 园区管理 - 运营可见
      {
        path: 'enterprise',
        name: 'park-enterprise',
        meta: { title: '园区企业', roles: ['super', 'park'] },
        component: () => import('../views/park/enterprise/index.vue'),
      },
      {
        path: 'space',
        name: 'park-space',
        meta: { title: '园区场地', roles: ['super', 'park'] },
        component: () => import('../views/park/space/index.vue'),
      },
      {
        path: 'apply',
        name: 'park-apply',
        meta: { title: '入驻申请', roles: ['super', 'park'] },
        component: () => import('../views/park/apply/index.vue'),
      },
      {
        path: 'contract',
        name: 'park-contract',
        meta: { title: '企业合同', roles: ['super', 'park'] },
        component: () => import('../views/park/contract/index.vue'),
      },
      // 运营服务 - 全部可见，但权限不同
      {
        path: 'parking',
        name: 'park-parking',
        meta: { title: '车位管理', roles: ['super', 'park', 'property'] },
        component: () => import('../views/park/parking/index.vue'),
      },
      {
        path: 'repair',
        name: 'park-repair',
        meta: { title: '报修处理', roles: ['super', 'park', 'property'] },
        component: () => import('../views/park/repair/index.vue'),
      },
      {
        path: 'notice',
        name: 'park-notice',
        meta: { title: '园区公告', roles: ['super', 'park', 'property'] },
        component: () => import('../views/park/notice/index.vue'),
      },
      {
        path: 'feedback',
        name: 'park-feedback',
        meta: { title: '意见反馈', roles: ['super', 'park', 'property'] },
        component: () => import('../views/park/feedback/index.vue'),
      },
      // 系统管理 - 只有超级管理员可见
      {
        path: 'admin',
        name: 'park-admin',
        meta: { title: '管理账号', roles: ['super'] },
        component: () => import('../views/park/admin/index.vue'),
      },
      {
        path: 'ai-setting',
        name: 'park-ai-setting',
        meta: { title: '助手设置', roles: ['super'] },
        component: () => import('../views/park/ai-setting/index.vue'),
      },
      {
        path: 'enterprise-accounts',
        name: 'park-enterprise-accounts',
        meta: { title: '企业账号', roles: ['super', 'park', 'property'] },
        component: () => import('../views/park/enterprise-accounts/index.vue'),
      },
      {
        path: 'knowledge',
        name: 'park-knowledge',
        meta: { title: '助手资料', roles: ['super'] },
        component: () => import('../views/park/knowledge/index.vue'),
      },
    ],
  },
]
