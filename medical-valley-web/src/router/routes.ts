import type { RouteRecordRaw } from 'vue-router'

// 角色定义
export type RoleCode = 'super' | 'park' | 'property'

// 路由元信息
export interface RouteMeta {
  title: string
  roles?: RoleCode[]
}

export const routes: RouteRecordRaw[] = [
  {
    path: '/',
    redirect: '/portal',
  },
  {
    path: '/portal',
    name: 'portal',
    component: () => import('../views/portal/index.vue'),
  },
  {
    path: '/help',
    name: 'help',
    component: () => import('../views/help/index.vue'),
  },
  {
    path: '/park/login',
    name: 'park-login',
    component: () => import('../views/park/login/index.vue'),
  },
  {
    path: '/settlement/login',
    name: 'settlement-login',
    component: () => import('../views/settlement/login/index.vue'),
  },
  {
    path: '/settlement/register',
    name: 'settlement-register',
    component: () => import('../views/settlement/register/index.vue'),
  },
  {
    path: '/settlement',
    component: () => import('../layouts/settlement/index.vue'),
    redirect: '/settlement/portal',
    children: [
      {
        path: 'portal',
        name: 'settlement-portal',
        component: () => import('../views/settlement/portal/index.vue'),
      },
      {
        path: 'apply',
        name: 'settlement-apply',
        component: () => import('../views/settlement/apply/index.vue'),
      },
      {
        path: 'contract',
        name: 'settlement-contract',
        component: () => import('../views/settlement/contract/index.vue'),
      },
      {
        path: 'repair',
        name: 'settlement-repair',
        component: () => import('../views/settlement/repair/index.vue'),
      },
      {
        path: 'notice',
        name: 'settlement-notice',
        component: () => import('../views/settlement/notice/index.vue'),
      },
    ],
  },
  {
    path: '/park',
    component: () => import('../layouts/park/index.vue'),
    redirect: '/park/dashboard',
    children: [
      // 总览 - 所有人可见
      {
        path: 'dashboard',
        name: 'park-dashboard',
        meta: { title: '仪表盘', roles: ['super', 'park', 'property'] } as RouteMeta,
        component: () => import('../views/park/dashboard/index.vue'),
      },
      // 园区管理 - 运营可见
      {
        path: 'enterprise',
        name: 'park-enterprise',
        meta: { title: '企业管理', roles: ['super', 'park'] } as RouteMeta,
        component: () => import('../views/park/enterprise/index.vue'),
      },
      {
        path: 'space',
        name: 'park-space',
        meta: { title: '场地管理', roles: ['super', 'park'] } as RouteMeta,
        component: () => import('../views/park/space/index.vue'),
      },
      {
        path: 'apply',
        name: 'park-apply',
        meta: { title: '入驻申请', roles: ['super', 'park'] } as RouteMeta,
        component: () => import('../views/park/apply/index.vue'),
      },
      {
        path: 'contract',
        name: 'park-contract',
        meta: { title: '合同管理', roles: ['super', 'park'] } as RouteMeta,
        component: () => import('../views/park/contract/index.vue'),
      },
      // 运营服务 - 全部可见，但权限不同
      {
        path: 'parking',
        name: 'park-parking',
        meta: { title: '车位管理', roles: ['super', 'park', 'property'] } as RouteMeta,
        component: () => import('../views/park/parking/index.vue'),
      },
      {
        path: 'repair',
        name: 'park-repair',
        meta: { title: '报修管理', roles: ['super', 'park', 'property'] } as RouteMeta,
        component: () => import('../views/park/repair/index.vue'),
      },
      {
        path: 'notice',
        name: 'park-notice',
        meta: { title: '公告通知', roles: ['super', 'park', 'property'] } as RouteMeta,
        component: () => import('../views/park/notice/index.vue'),
      },
      {
        path: 'feedback',
        name: 'park-feedback',
        meta: { title: '建议与意见', roles: ['super', 'park', 'property'] } as RouteMeta,
        component: () => import('../views/park/feedback/index.vue'),
      },
      // 系统管理 - 只有超级管理员可见
      {
        path: 'admin',
        name: 'park-admin',
        meta: { title: '管理员管理', roles: ['super'] } as RouteMeta,
        component: () => import('../views/park/admin/index.vue'),
      },
    ],
  },
]
