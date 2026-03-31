<script setup lang="ts">
import { ArrowLeft, OfficeBuilding } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import { settlementLogin } from '@/services/settlement'
import { ElMessage } from 'element-plus'

const router = useRouter()

const handleLogin = async (e: Event) => {
  e.preventDefault()
  const form = e.target as HTMLFormElement
  const account = (form.elements.namedItem('account') as HTMLInputElement).value.trim()
  const password = (form.elements.namedItem('password') as HTMLInputElement).value

  if (!account || !password) {
    ElMessage({ message: '请输入账号和密码', type: 'warning' })
    return
  }

  try {
    const res = await settlementLogin(account, password)
    localStorage.setItem('settlement-token', res.token)
    localStorage.setItem('settlement-user-name', res.user.account)
    localStorage.setItem('settlement-user-company', res.user.enterpriseName)
    localStorage.setItem('settlement-user', JSON.stringify(res.user))
    ElMessage({ message: '登录成功', type: 'success' })
    router.push('/settlement/portal')
  } catch (err: any) {
    ElMessage({ message: err.message || '登录失败', type: 'error' })
  }
}

const goBack = () => {
  router.push('/portal')
}

const goParkLogin = () => {
  router.push('/park/login')
}

const goRegister = () => {
  router.push('/settlement/register')
}
</script>

<template>
  <div class="settlement-login">
    <router-link to="/" class="back-link">
      <el-icon :size="14"><ArrowLeft /></el-icon>
      <span>返回选择门户</span>
    </router-link>

    <div class="settlement-login__card">
      <div class="settlement-login__icon">
        <el-icon :size="28"><OfficeBuilding /></el-icon>
      </div>
      <h1>企业入驻服务平台</h1>
      <p>登录后可提交入驻申请、查看合同、提交报修服务等</p>
      <form class="settlement-login__form" @submit="handleLogin">
        <input name="account" type="text" placeholder="请输入账号" autocomplete="username" />
        <input name="password" type="password" placeholder="请输入密码" autocomplete="current-password" />
        <button type="submit" class="btn btn--primary">登 录</button>
      </form>
      <div class="settlement-login__actions">
        <button type="button" class="btn btn--text" @click="goRegister">没有账号？去注册</button>
        <button type="button" class="btn btn--text" @click="goParkLogin">园区管理入口</button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.settlement-login {
  position: relative;
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  box-sizing: border-box;
  background:
    radial-gradient(circle at top left, rgba(59, 130, 246, 0.12), transparent 30%),
    linear-gradient(180deg, #f8fafc 0%, #eef4ff 100%);
}

.back-link {
  position: absolute;
  top: 24px;
  left: 24px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #64748b;
  font-size: 13px;
  text-decoration: none;
  transition: color 0.2s ease;
}

.back-link:hover {
  color: #3b82f6;
}

.settlement-login__card {
  width: min(420px, 100%);
  padding: 36px;
  border-radius: 24px;
  background: rgba(255, 255, 255, 0.95);
  border: 1px solid rgba(148, 163, 184, 0.2);
  box-shadow: 0 24px 48px -24px rgba(15, 23, 42, 0.25);
  text-align: center;
}

.settlement-login__icon {
  width: 64px;
  height: 64px;
  margin: 0 auto 16px;
  border-radius: 18px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  background: linear-gradient(135deg, #2563eb 0%, #0891b2 100%);
}

h1 {
  margin: 0;
  font-size: 22px;
  color: #0f172a;
}

p {
  margin: 8px 0 0;
  font-size: 13px;
  line-height: 1.6;
  color: #64748b;
}

.settlement-login__form {
  margin-top: 24px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.settlement-login__form input {
  height: 44px;
  padding: 0 14px;
  border-radius: 10px;
  border: 1px solid #e2e8f0;
  font-size: 14px;
  outline: none;
  transition: border-color 0.2s;
  box-sizing: border-box;
}

.settlement-login__form input:focus {
  border-color: #2563eb;
}

.settlement-login__actions {
  margin-top: 16px;
  display: flex;
  justify-content: center;
  gap: 16px;
}

.btn {
  height: 44px;
  padding: 0 18px;
  border-radius: 12px;
  border: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  box-sizing: border-box;
}

.btn--primary {
  color: #fff;
  background: linear-gradient(135deg, #2563eb 0%, #0891b2 100%);
  width: 100%;
}

.btn--primary:hover {
  opacity: 0.9;
}

.btn--text {
  background: none;
  color: #64748b;
  font-weight: 500;
  font-size: 13px;
  height: 32px;
  padding: 0 8px;
}

.btn--text:hover {
  color: #2563eb;
}
</style>
