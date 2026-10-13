<script setup lang="ts">
import { OfficeBuilding } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import { settlementRegister } from '@/services/settlement'
import { ElMessage } from 'element-plus'

const router = useRouter()

const handleRegister = async (e: Event) => {
  e.preventDefault()
  const form = e.target as HTMLFormElement
  const account = (form.elements.namedItem('account') as HTMLInputElement).value.trim()
  const password = (form.elements.namedItem('password') as HTMLInputElement).value
  const enterpriseName = (form.elements.namedItem('enterpriseName') as HTMLInputElement).value.trim()
  const contactName = (form.elements.namedItem('contactName') as HTMLInputElement).value.trim()
  const phone = (form.elements.namedItem('phone') as HTMLInputElement).value.trim()

  if (!account || !password || !enterpriseName || !contactName || !phone) {
    ElMessage({ message: '请填写所有必填项', type: 'warning' })
    return
  }

  if (password.length < 6) {
    ElMessage({ message: '密码至少6位', type: 'warning' })
    return
  }
  if (password !== password.trim()) {
    ElMessage({ message: '密码首尾不能包含空白字符', type: 'warning' })
    return
  }

  try {
    const res = await settlementRegister({ account, password, enterpriseName, contactName, phone })
    localStorage.setItem('settlement-token', res.token)
    localStorage.setItem('settlement-user-name', res.user.account)
    localStorage.setItem('settlement-user-company', res.user.enterpriseName)
    ElMessage({ message: '注册成功，已自动登录', type: 'success' })
    router.push('/settlement/portal')
  } catch (err) {
    ElMessage({ message: err instanceof Error ? err.message : '注册失败', type: 'error' })
  }
}

const goLogin = () => {
  router.push('/settlement/login')
}
</script>

<template>
  <div class="settlement-login">
    <div class="settlement-login__card">
      <div class="settlement-login__icon">
        <el-icon :size="28"><OfficeBuilding /></el-icon>
      </div>
      <h1>企业入驻申请</h1>
      <p>填写企业信息完成注册</p>
      <form class="settlement-login__form" @submit="handleRegister">
        <input name="account" type="text" placeholder="请输入账号" autocomplete="username" />
        <input name="password" type="password" placeholder="请输入密码（至少6位）" autocomplete="new-password" />
        <input name="enterpriseName" type="text" placeholder="请输入企业名称" />
        <input name="contactName" type="text" placeholder="请输入联系人姓名" />
        <input name="phone" type="tel" placeholder="请输入手机号" />
        <button type="submit" class="btn btn--primary">立即注册</button>
      </form>
      <div class="settlement-login__actions">
        <button type="button" class="btn btn--text" @click="goLogin">已有账号？去登录</button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.settlement-login {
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
