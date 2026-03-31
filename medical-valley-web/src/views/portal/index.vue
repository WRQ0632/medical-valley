<script setup lang="ts">
import {
  Bell,
  DataBoard,
  Document,
  Histogram,
  OfficeBuilding,
  Right,
  Setting,
} from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'

interface PortalCard {
  key: string
  title: string
  roleTag: string
  description: string
  actionText: string
  secondaryText?: string
  path: string
  secondaryPath?: string
  icon: typeof OfficeBuilding
  accent: string
  tags: string[]
  capabilities: Array<{
    text: string
    icon: typeof Document
  }>
}

const router = useRouter()

const portalCards: PortalCard[] = [
  {
    key: 'settlement',
    title: '企业入驻服务平台',
    roleTag: '企业办事入口',
    description: '在线提交入驻申请，实时跟踪审批进度，掌握园区通知动态',
    actionText: '进入平台',
    secondaryText: '申请入驻',
    path: '/settlement/login',
    secondaryPath: '/settlement/register',
    icon: OfficeBuilding,
    accent: 'is-service',
    tags: ['入驻申请', '进度跟踪', '消息通知'],
    capabilities: [
      { text: '在线填写与提交入驻资料', icon: Document },
      { text: '实时查看审批状态与结果', icon: Histogram },
      { text: '及时接收审核进度通知', icon: Bell },
    ],
  },
  {
    key: 'park',
    title: '园区运营管理平台',
    roleTag: '园区管理入口',
    description: '集中管理园区企业、合同、报修、车位与公告发布等事务',
    actionText: '管理员登录',
    secondaryText: undefined,
    path: '/park/login',
    icon: DataBoard,
    accent: 'is-manage',
    tags: ['企业管理', '协同处置', '运营发布'],
    capabilities: [
      { text: '入驻企业与合同统一管理', icon: OfficeBuilding },
      { text: '报修请求与车位协同调度', icon: Setting },
      { text: '园区公告信息发布管理', icon: Bell },
    ],
  },
]

const navigateTo = (path: string) => {
  router.push(path)
}
</script>

<template>
  <div class="portal-page">
    <div class="portal-page__backdrop"></div>

    <header class="portal-header">
      <div class="brand">
        <div class="brand__logo" aria-hidden="true">
          <span class="brand__logo-frame"></span>
          <span class="brand__logo-cross"></span>
          <span class="brand__logo-grid"></span>
        </div>

        <div class="brand__content">
          <h1 class="brand__title">医疗智谷产业园</h1>
          <p class="brand__slogan">园区企业入驻与运营服务</p>
        </div>
      </div>
    </header>

    <main class="portal-main">
      <section class="hero">
        <h2 class="hero__title">选择业务入口</h2>
        <p class="hero__subtitle">请选择要进入的业务系统，开始办理相关事务</p>
      </section>

      <section class="portal-grid">
        <article
          v-for="card in portalCards"
          :key="card.key"
          class="portal-card"
          :class="card.accent"
        >
          <div class="portal-card__glow"></div>
          <div class="portal-card__topbar"></div>

          <div class="portal-card__header">
            <div class="portal-card__icon">
              <el-icon :size="22">
                <component :is="card.icon" />
              </el-icon>
            </div>

            <div class="portal-card__meta">
              <span class="portal-card__role-tag">{{ card.roleTag }}</span>
              <h3>{{ card.title }}</h3>
            </div>
          </div>

          <p class="portal-card__description">{{ card.description }}</p>

          <ul class="portal-card__capabilities">
            <li v-for="item in card.capabilities" :key="item.text">
              <span class="portal-card__capability-icon">
                <el-icon :size="12">
                  <component :is="item.icon" />
                </el-icon>
              </span>
              <span>{{ item.text }}</span>
            </li>
          </ul>

          <div class="portal-card__actions">
            <el-button type="primary" size="large" @click="navigateTo(card.path)">
              {{ card.actionText }}
              <el-icon class="portal-card__arrow">
                <Right />
              </el-icon>
            </el-button>

            <button
              v-if="card.secondaryText"
              type="button"
              class="portal-card__secondary"
              @click="navigateTo(card.secondaryPath || card.path)"
            >
              {{ card.secondaryText }}
            </button>
          </div>
        </article>
      </section>
    </main>

    <footer class="portal-footer">
      <p>© 2026 医疗智谷产业园综合管理平台 &nbsp;·&nbsp; <router-link to="/help">帮助中心</router-link></p>
    </footer>
  </div>
</template>

<style scoped>
:global(body) {
  margin: 0;
  min-width: 1280px;
  overflow: auto;
  background:
    radial-gradient(ellipse 80% 60% at 50% -10%, rgba(59, 130, 246, 0.09) 0%, transparent 60%),
    radial-gradient(circle at 20% 80%, rgba(14, 165, 233, 0.04) 0%, transparent 40%),
    radial-gradient(circle at 80% 90%, rgba(37, 99, 235, 0.04) 0%, transparent 35%),
    linear-gradient(180deg, #f7f9fc 0%, #eff4f9 60%, #e8eef7 100%);
  color: #0f172a;
  font-family:
    'PingFang SC', 'Microsoft YaHei', 'Helvetica Neue', Helvetica, Arial, sans-serif;
}

:global(#app) {
  height: 100vh;
  overflow: auto;
}

.portal-page {
  position: relative;
  display: flex;
  flex-direction: column;
  height: 100vh;
  overflow: auto;
  box-sizing: border-box;
  padding: 12px 40px 14px;
}

.portal-page__backdrop {
  position: absolute;
  inset: 0;
  background:
    linear-gradient(135deg, rgba(255, 255, 255, 0.8) 0%, rgba(255, 255, 255, 0.4) 100%),
    url("data:image/svg+xml,%3Csvg width='60' height='60' viewBox='0 0 60 60' xmlns='http://www.w3.org/2000/svg'%3E%3Cg fill='none' fill-rule='evenodd'%3E%3Cg fill='%234973fc' fill-opacity='0.025'%3E%3Cpath d='M36 34v-4h-2v4h-4v2h4v4h2v-4h4v-2h-4zm0-30V0h-2v4h-4v2h4v4h2V6h4V4h-4zM6 34v-4H4v4H0v2h4v4h2v-4h4v-2H6zM6 4V0H4v4H0v2h4v4h2V6h4V4H6z'/%3E%3C/g%3E%3C/g%3E%3C/svg%3E");
  pointer-events: none;
}

.portal-header,
.portal-main,
.portal-footer {
  position: relative;
  z-index: 1;
}

.portal-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 48px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
}

.brand__logo {
  position: relative;
  width: 40px;
  height: 40px;
  border-radius: 12px;
  background: linear-gradient(145deg, #ffffff 0%, #edf3ff 100%);
  border: 1px solid rgba(88, 129, 245, 0.16);
  box-shadow:
    0 6px 18px rgba(31, 78, 152, 0.08),
    inset 0 1px 0 rgba(255, 255, 255, 0.94);
  overflow: hidden;
  flex-shrink: 0;
}

.brand__logo-frame,
.brand__logo-cross,
.brand__logo-grid {
  position: absolute;
  display: block;
}

.brand__logo-frame {
  inset: 7px;
  border-radius: 9px;
  border: 1px solid rgba(59, 130, 246, 0.12);
}

.brand__logo-cross {
  top: 7px;
  left: 12px;
  width: 16px;
  height: 16px;
}

.brand__logo-cross::before,
.brand__logo-cross::after {
  content: '';
  position: absolute;
  background: linear-gradient(180deg, #3b82f6 0%, #1d4ed8 100%);
  border-radius: 999px;
}

.brand__logo-cross::before {
  top: 5px;
  left: 0;
  width: 16px;
  height: 5px;
}

.brand__logo-cross::after {
  top: 0;
  left: 5px;
  width: 5px;
  height: 16px;
}

.brand__logo-grid {
  left: 10px;
  right: 10px;
  bottom: 8px;
  height: 7px;
  border-radius: 5px;
  background:
    linear-gradient(90deg, rgba(37, 99, 235, 0.18) 1px, transparent 1px),
    linear-gradient(rgba(37, 99, 235, 0.18) 1px, transparent 1px);
  background-size: 5px 5px;
}

.brand__title {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  line-height: 1.2;
  letter-spacing: 0.02em;
  color: #0f172a;
}

.brand__slogan {
  margin: 3px 0 0;
  font-size: 12px;
  line-height: 1.2;
  color: #8896ab;
  letter-spacing: 0.04em;
}

.portal-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: center;
  width: 100%;
  max-width: 1200px;
  margin: 0 auto;
  padding: 0;
}

.hero {
  margin-bottom: 18px;
  text-align: center;
}

.hero__title {
  margin: 0 0 6px;
  font-size: 28px;
  font-weight: 700;
  line-height: 1.2;
  color: #0f172a;
  letter-spacing: 0.01em;
}

.hero__subtitle {
  margin: 0;
  font-size: 14px;
  line-height: 1.5;
  color: #6b7a8f;
}

.portal-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
}

.portal-card {
  position: relative;
  display: flex;
  flex-direction: column;
  height: min(38vh, 380px);
  padding: 20px 22px 18px;
  border-radius: 20px;
  border: 1px solid rgba(148, 163, 184, 0.14);
  background:
    linear-gradient(160deg, rgba(255, 255, 255, 0.98) 0%, rgba(248, 250, 252, 0.94) 100%);
  box-shadow:
    0 8px 24px rgba(15, 23, 42, 0.05),
    inset 0 1px 0 rgba(255, 255, 255, 0.98);
  overflow: hidden;
  transition:
    transform 0.22s ease,
    box-shadow 0.22s ease,
    border-color 0.22s ease;
}

.portal-card:hover {
  transform: translateY(-3px);
  box-shadow:
    0 16px 36px rgba(30, 64, 175, 0.09),
    inset 0 1px 0 rgba(255, 255, 255, 0.99);
}

.portal-card.is-service:hover {
  border-color: rgba(14, 165, 233, 0.24);
}

.portal-card.is-manage:hover {
  border-color: rgba(59, 130, 246, 0.24);
}

.portal-card__topbar {
  position: absolute;
  top: 0;
  left: 14px;
  right: 14px;
  height: 2px;
  border-radius: 999px;
  opacity: 0.85;
}

.portal-card.is-service .portal-card__topbar {
  background: linear-gradient(90deg, rgba(6, 182, 212, 0.4), rgba(59, 130, 246, 0.2));
}

.portal-card.is-manage .portal-card__topbar {
  background: linear-gradient(90deg, rgba(59, 130, 246, 0.4), rgba(37, 99, 235, 0.2));
}

.portal-card__glow {
  position: absolute;
  top: -80px;
  right: -40px;
  width: 160px;
  height: 160px;
  border-radius: 50%;
  opacity: 0.48;
  filter: blur(2px);
}

.portal-card.is-service .portal-card__glow {
  background: radial-gradient(circle, rgba(34, 211, 238, 0.14), transparent 70%);
}

.portal-card.is-manage .portal-card__glow {
  background: radial-gradient(circle, rgba(59, 130, 246, 0.13), transparent 70%);
}

.portal-card__header {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: flex-start;
  gap: 14px;
}

.portal-card__icon {
  display: grid;
  place-items: center;
  width: 48px;
  height: 48px;
  border-radius: 14px;
  color: #fff;
  flex-shrink: 0;
  box-shadow:
    0 8px 18px rgba(37, 99, 235, 0.16),
    inset 0 1px 0 rgba(255, 255, 255, 0.18);
}

.portal-card.is-service .portal-card__icon {
  background: linear-gradient(145deg, #17b6e6 0%, #2a6beb 100%);
}

.portal-card.is-manage .portal-card__icon {
  background: linear-gradient(145deg, #356df0 0%, #1d4ed8 100%);
}

.portal-card__meta {
  flex: 1;
  min-width: 0;
}

.portal-card__role-tag {
  display: inline-flex;
  align-items: center;
  height: 24px;
  padding: 0 10px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.03em;
}

.portal-card.is-service .portal-card__role-tag {
  background: rgba(14, 165, 233, 0.1);
  color: #0891b2;
}

.portal-card.is-manage .portal-card__role-tag {
  background: rgba(59, 130, 246, 0.1);
  color: #1d4ed8;
}

.portal-card__meta h3 {
  margin: 8px 0 0;
  font-size: 20px;
  font-weight: 600;
  line-height: 1.25;
  color: #0f172a;
}

.portal-card__description {
  position: relative;
  z-index: 1;
  margin: 10px 0 0;
  color: #4a5568;
  font-size: 13px;
  line-height: 1.65;
  font-weight: 450;
}

.portal-card__capabilities {
  position: relative;
  z-index: 1;
  display: grid;
  gap: 8px;
  margin: 12px 0 0;
  padding: 12px 0 0;
  list-style: none;
  border-top: 1px solid rgba(226, 232, 240, 0.6);
}

.portal-card__capabilities li {
  display: flex;
  align-items: center;
  gap: 9px;
  color: #374151;
  font-size: 13px;
  line-height: 1.4;
}

.portal-card__capability-icon {
  display: grid;
  place-items: center;
  width: 18px;
  height: 18px;
  border-radius: 50%;
  flex-shrink: 0;
}

.portal-card.is-service .portal-card__capability-icon {
  background: rgba(14, 165, 233, 0.1);
  color: #0ea5e9;
}

.portal-card.is-manage .portal-card__capability-icon {
  background: rgba(59, 130, 246, 0.1);
  color: #2563eb;
}

.portal-card__actions {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: auto;
  padding-top: 16px;
}

.portal-card__actions :deep(.el-button) {
  min-width: 130px;
  height: 40px;
  padding: 0 18px;
  border: none;
  border-radius: 11px;
  font-size: 14px;
  font-weight: 600;
  box-shadow: 0 6px 16px rgba(37, 99, 235, 0.18);
  transition:
    transform 0.2s ease,
    box-shadow 0.2s ease,
    background 0.2s ease;
}

.portal-card__actions :deep(.el-button--primary) {
  background: linear-gradient(135deg, #2563eb 0%, #1f55d7 100%);
}

.portal-card__actions :deep(.el-button--primary:hover) {
  transform: translateY(-1px);
  background: linear-gradient(135deg, #2d6cf4 0%, #245cdf 100%);
  box-shadow: 0 8px 20px rgba(37, 99, 235, 0.22);
}

.portal-card__actions :deep(.el-button--primary:active) {
  transform: translateY(0);
  box-shadow: 0 4px 12px rgba(37, 99, 235, 0.18);
}

.portal-card__arrow {
  margin-left: 6px;
}

.portal-card__secondary {
  display: inline-flex;
  align-items: center;
  height: 38px;
  padding: 0 2px;
  border: none;
  background: transparent;
  color: #3b82f6;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  transition:
    color 0.2s ease,
    transform 0.2s ease;
}

.portal-card__secondary:hover {
  color: #1d4ed8;
  transform: translateX(2px);
}

.portal-footer {
  display: flex;
  justify-content: center;
  padding-top: 8px;
  flex-shrink: 0;
}

.portal-footer p {
  margin: 0;
  color: #9ca3af;
  font-size: 12px;
  letter-spacing: 0.01em;
}

.portal-footer a {
  color: #9ca3af;
  text-decoration: none;
  transition: color 0.2s;
}

.portal-footer a:hover {
  color: #2563eb;
}

@media (max-width: 1440px) {
  :global(body) {
    min-width: 1100px;
  }

  .hero__title {
    font-size: 26px;
  }

  .portal-card {
    height: min(40vh, 360px);
  }
}

@media (max-width: 1280px) {
  .portal-page {
    padding-left: 24px;
    padding-right: 24px;
  }

  .hero__title {
    font-size: 24px;
  }

  .portal-grid {
    gap: 16px;
  }

  .portal-card {
    height: min(42vh, 340px);
    padding: 18px 16px 16px;
  }

  .portal-card__meta h3 {
    font-size: 18px;
  }
}
</style>
