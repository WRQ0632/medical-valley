<script setup lang="ts">
import { ArrowLeft, House, Lock, OfficeBuilding, User } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const authStore = useAuthStore()

const form = reactive({
  username: '',
  password: '',
  remember: true,
})

const loading = ref(false)
const capabilityList = ['企业管理', '合同与资产协同', '报修与运营处理']

// 「记住我」只持久化登录账号（不存密码、不延长会话），下次打开登录页自动回填
const REMEMBER_ACCOUNT_KEY = 'park-remember-account'

onMounted(() => {
  const savedAccount = localStorage.getItem(REMEMBER_ACCOUNT_KEY)
  if (savedAccount) {
    form.username = savedAccount
    form.remember = true
  }
})

const handleLogin = async () => {
  if (!form.username || !form.password) {
    ElMessage({
      message: '请输入用户名和密码',
      type: 'warning',
      plain: true,
    })
    return
  }

  loading.value = true

  try {
    const result = await authStore.login(form.username, form.password)
    if (result.success) {
      if (form.remember) {
        localStorage.setItem(REMEMBER_ACCOUNT_KEY, form.username)
      } else {
        localStorage.removeItem(REMEMBER_ACCOUNT_KEY)
      }
      ElMessage({
        message: '登录成功',
        type: 'success',
        plain: true,
      })
      router.push('/park/dashboard')
    } else {
      ElMessage({
        message: result.message || '登录失败',
        type: 'error',
        plain: true,
      })
    }
  } catch {
    ElMessage({
      message: '登录异常，请重试',
      type: 'error',
      plain: true,
    })
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <!-- 背景装饰 -->
    <div class="login-page__bg">
      <div class="login-page__bg-shape shape-1"></div>
      <div class="login-page__bg-shape shape-2"></div>
      <div class="login-page__bg-shape shape-3"></div>
      <div class="login-page__bg-grid"></div>
    </div>

    <!-- 品牌区域 -->
    <section class="login-brand">
      <div class="login-brand__inner">
        <!-- Logo -->
        <div class="login-brand__logo">
          <router-link to="/" class="back-link">
            <el-icon :size="14"><ArrowLeft /></el-icon>
            <span>返回选择门户</span>
          </router-link>
          <div class="logo-container">
            <div class="logo-ring"></div>
            <div class="logo-core">
              <svg width="24" height="24" viewBox="0 0 24 24" fill="none">
                <path
                  d="M12 2L2 7L12 12L22 7L12 2Z"
                  stroke="white"
                  stroke-width="2"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                />
                <path
                  d="M2 17L12 22L22 17"
                  stroke="white"
                  stroke-width="2"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                />
                <path
                  d="M2 12L12 17L22 12"
                  stroke="white"
                  stroke-width="2"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                />
              </svg>
            </div>
          </div>
        </div>

        <div class="login-brand__text">
          <h1>医疗智谷产业园</h1>
          <p>园区运营管理平台</p>
        </div>

        <!-- 介绍 -->
        <div class="login-brand__intro">
          <h2>统一支撑园区日常运营管理工作</h2>
          <p>面向园区管理人员，提供企业、合同、报修、车位与公告等园区运营管理能力。</p>
        </div>

        <!-- 功能列表 -->
        <ul class="login-brand__features">
          <li v-for="item in capabilityList" :key="item">
            <span class="feature-dot"></span>
            <span>{{ item }}</span>
          </li>
        </ul>

        <!-- 底部标签 -->
        <div class="login-brand__tags">
          <div class="brand-tag">
            <el-icon :size="14"><OfficeBuilding /></el-icon>
            <span>园区业务协同</span>
          </div>
          <div class="brand-tag">
            <el-icon :size="14"><House /></el-icon>
            <span>后台运营入口</span>
          </div>
        </div>
      </div>
    </section>

    <!-- 登录表单区域 -->
    <section class="login-form-section">
      <div class="login-card">
        <!-- 卡片光效 -->
        <div class="login-card__glow"></div>

        <div class="login-card__content">
          <div class="login-card__header">
            <span class="login-card__tag">授权登录</span>
            <h2>欢迎回来</h2>
            <p>请输入账号信息后进入系统</p>
          </div>

          <el-form class="login-form" @submit.prevent="handleLogin">
            <div class="form-item">
              <label>用户名</label>
              <div class="form-input" :class="{ 'has-value': form.username }">
                <el-icon :size="18"><User /></el-icon>
                <input
                  v-model="form.username"
                  type="text"
                  placeholder="请输入用户名"
                  autocomplete="username"
                />
              </div>
            </div>

            <div class="form-item">
              <label>密码</label>
              <div class="form-input" :class="{ 'has-value': form.password }">
                <el-icon :size="18"><Lock /></el-icon>
                <input
                  v-model="form.password"
                  type="password"
                  placeholder="请输入密码"
                  autocomplete="current-password"
                  show-password
                />
              </div>
            </div>

            <div class="form-options">
              <label class="checkbox">
                <input type="checkbox" v-model="form.remember" />
                <span class="checkbox__mark"></span>
                <span class="checkbox__label">记住我</span>
              </label>
              <button type="button" class="link-btn" @click="router.push('/help')">忘记密码？</button>
            </div>

            <button type="submit" class="submit-btn" :class="{ 'is-loading': loading }">
              <span v-if="!loading">登 录</span>
              <span v-else class="loading-spinner"></span>
            </button>
          </el-form>

          <div class="login-card__footer">
            <p>仅限授权园区管理人员使用</p>
            <button type="button" class="link-btn" @click="router.push('/help')">联系系统管理员</button>
          </div>
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.login-page {
  position: relative;
  display: grid;
  grid-template-columns: 1.1fr 0.9fr;
  min-height: 100vh;
  overflow: hidden;
  background: linear-gradient(135deg, #f8fafc 0%, #e2e8f0 100%);
}

/* 背景装饰 */
.login-page__bg {
  position: absolute;
  inset: 0;
  overflow: hidden;
  pointer-events: none;
}

.login-page__bg-shape {
  position: absolute;
  border-radius: 50%;
  filter: blur(80px);
  opacity: 0.5;
}

.shape-1 {
  top: -200px;
  left: -200px;
  width: 600px;
  height: 600px;
  background: radial-gradient(circle, rgba(59, 130, 246, 0.15) 0%, transparent 70%);
  animation: float1 20s ease-in-out infinite;
}

.shape-2 {
  bottom: -200px;
  right: -200px;
  width: 500px;
  height: 500px;
  background: radial-gradient(circle, rgba(139, 92, 246, 0.12) 0%, transparent 70%);
  animation: float2 18s ease-in-out infinite;
}

.shape-3 {
  top: 50%;
  left: 50%;
  transform: translate(-50%, -50%);
  width: 800px;
  height: 800px;
  background: radial-gradient(circle, rgba(34, 211, 238, 0.08) 0%, transparent 70%);
  animation: float3 25s ease-in-out infinite;
}

.login-page__bg-grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba(148, 163, 184, 0.05) 1px, transparent 1px),
    linear-gradient(90deg, rgba(148, 163, 184, 0.05) 1px, transparent 1px);
  background-size: 40px 40px;
}

@keyframes float1 {
  0%, 100% { transform: translate(0, 0); }
  50% { transform: translate(50px, 30px); }
}

@keyframes float2 {
  0%, 100% { transform: translate(0, 0); }
  50% { transform: translate(-30px, -50px); }
}

@keyframes float3 {
  0%, 100% { transform: translate(-50%, -50%) scale(1); }
  50% { transform: translate(-50%, -50%) scale(1.1); }
}

/* 品牌区域 */
.login-brand {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 60px;
}

.login-brand__inner {
  max-width: 480px;
}

.login-brand__logo {
  margin-bottom: 24px;
}

.back-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 16px;
  color: #64748b;
  font-size: 13px;
  text-decoration: none;
  transition: color 0.2s ease;
}

.back-link:hover {
  color: #3b82f6;
}

.logo-container {
  position: relative;
  width: 72px;
  height: 72px;
}

.logo-ring {
  position: absolute;
  inset: 0;
  border-radius: 20px;
  background: linear-gradient(135deg, #3b82f6 0%, #1d4ed8 100%);
  box-shadow: 0 16px 40px rgba(59, 130, 246, 0.35);
  animation: logoPulse 3s ease-in-out infinite;
}

@keyframes logoPulse {
  0%, 100% {
    box-shadow: 0 16px 40px rgba(59, 130, 246, 0.35);
  }
  50% {
    box-shadow: 0 20px 50px rgba(59, 130, 246, 0.5);
  }
}

.logo-core {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: white;
}

.login-brand__text {
  margin-bottom: 32px;
}

.login-brand__text h1 {
  margin: 0;
  font-size: 32px;
  font-weight: 700;
  color: #1e293b;
  line-height: 1.2;
}

.login-brand__text p {
  margin: 8px 0 0;
  font-size: 16px;
  color: #64748b;
}

.login-brand__intro {
  margin-bottom: 28px;
}

.login-brand__intro h2 {
  margin: 0;
  font-size: 28px;
  font-weight: 600;
  color: #1e293b;
  line-height: 1.3;
}

.login-brand__intro p {
  margin: 12px 0 0;
  font-size: 15px;
  color: #64748b;
  line-height: 1.7;
}

.login-brand__features {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.login-brand__features li {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 15px;
  color: #334155;
}

.feature-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: linear-gradient(135deg, #3b82f6 0%, #1d4ed8 100%);
  box-shadow: 0 0 0 4px rgba(59, 130, 246, 0.15);
}

.login-brand__tags {
  display: flex;
  gap: 12px;
  margin-top: 32px;
}

.brand-tag {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 8px 14px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.8);
  border: 1px solid rgba(148, 163, 184, 0.2);
  color: #64748b;
  font-size: 13px;
  backdrop-filter: blur(8px);
}

/* 表单区域 */
.login-form-section {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 40px;
}

.login-card {
  position: relative;
  width: 100%;
  max-width: 420px;
  border-radius: 24px;
  background: rgba(255, 255, 255, 0.9);
  backdrop-filter: blur(20px);
  border: 1px solid rgba(255, 255, 255, 0.8);
  box-shadow:
    0 25px 50px rgba(0, 0, 0, 0.1),
    0 0 0 1px rgba(0, 0, 0, 0.02);
  overflow: hidden;
}

.login-card__glow {
  position: absolute;
  top: -100px;
  right: -100px;
  width: 300px;
  height: 300px;
  background: radial-gradient(circle, rgba(59, 130, 246, 0.15) 0%, transparent 70%);
  pointer-events: none;
}

.login-card__content {
  position: relative;
  padding: 36px;
}

.login-card__header {
  margin-bottom: 28px;
}

.login-card__tag {
  display: inline-flex;
  align-items: center;
  height: 26px;
  padding: 0 12px;
  border-radius: 999px;
  background: linear-gradient(135deg, rgba(59, 130, 246, 0.1) 0%, rgba(59, 130, 246, 0.05) 100%);
  border: 1px solid rgba(59, 130, 246, 0.2);
  color: #3b82f6;
  font-size: 12px;
  font-weight: 600;
}

.login-card__header h2 {
  margin: 16px 0 8px;
  font-size: 26px;
  font-weight: 700;
  color: #1e293b;
}

.login-card__header p {
  margin: 0;
  font-size: 14px;
  color: #64748b;
}

/* 表单样式 */
.login-form {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.form-item {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.form-item label {
  font-size: 13px;
  font-weight: 600;
  color: #334155;
}

.form-input {
  display: flex;
  align-items: center;
  gap: 12px;
  height: 50px;
  padding: 0 16px;
  border-radius: 14px;
  background: #f8fafc;
  border: 1.5px solid #e2e8f0;
  transition: all 0.2s ease;
}

.form-input:focus-within {
  background: #fff;
  border-color: #3b82f6;
  box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.1);
}

.form-input .el-icon {
  color: #94a3b8;
  flex-shrink: 0;
}

.form-input input {
  flex: 1;
  border: none;
  outline: none;
  background: transparent;
  font-size: 14px;
  color: #1e293b;
}

.form-input input::placeholder {
  color: #94a3b8;
}

.form-options {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.checkbox {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
}

.checkbox input {
  display: none;
}

.checkbox__mark {
  width: 18px;
  height: 18px;
  border-radius: 5px;
  border: 1.5px solid #cbd5e1;
  transition: all 0.2s ease;
}

.checkbox input:checked + .checkbox__mark {
  background: #3b82f6;
  border-color: #3b82f6;
}

.checkbox input:checked + .checkbox__mark::after {
  content: '✓';
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 11px;
  font-weight: 700;
}

.checkbox__label {
  font-size: 13px;
  color: #64748b;
}

.link-btn {
  padding: 0;
  border: none;
  background: none;
  color: #3b82f6;
  font-size: 13px;
  cursor: pointer;
  transition: color 0.2s ease;
}

.link-btn:hover {
  color: #1d4ed8;
}

.submit-btn {
  height: 52px;
  border: none;
  border-radius: 14px;
  background: linear-gradient(135deg, #3b82f6 0%, #1d4ed8 100%);
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  box-shadow: 0 8px 24px rgba(59, 130, 246, 0.35);
  transition: all 0.2s ease;
}

.submit-btn:hover {
  transform: translateY(-2px);
  box-shadow: 0 12px 32px rgba(59, 130, 246, 0.45);
}

.submit-btn:active {
  transform: translateY(0);
}

.submit-btn.is-loading {
  pointer-events: none;
}

.loading-spinner {
  display: inline-block;
  width: 20px;
  height: 20px;
  border: 2px solid rgba(255, 255, 255, 0.3);
  border-top-color: #fff;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}

.login-card__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 24px;
  padding-top: 20px;
  border-top: 1px solid #e2e8f0;
}

.login-card__footer p {
  margin: 0;
  font-size: 12px;
  color: #94a3b8;
}

@media (max-width: 1024px) {
  .login-page {
    grid-template-columns: 1fr;
  }

  .login-brand {
    display: none;
  }
}
</style>
