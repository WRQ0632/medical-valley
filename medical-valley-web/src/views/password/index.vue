<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElForm, ElFormItem, ElInput, ElButton } from 'element-plus'
import { requestData } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { useSettlementAuthStore } from '@/stores/settlementAuth'
import { clearAuthSession } from '@/services/auth'
import { clearSettlementAuthStorage } from '@/utils/settlementAuth'

const route = useRoute()
const router = useRouter()
const park = useAuthStore()
const settlement = useSettlementAuthStore()
const enterprise = computed(() => route.path.startsWith('/settlement'))
const busy = ref(false)
const form = reactive({ oldPassword: '', newPassword: '', confirm: '' })
const tokenKey = () => enterprise.value ? 'settlement-token' : 'park-token'
watch(() => route.path, () => { form.oldPassword = ''; form.newPassword = ''; form.confirm = '' })
const leave = async () => {
  if (busy.value) return
  const isEnterprise = enterprise.value
  const key = tokenKey()
  const captured = localStorage.getItem(key)
  busy.value = true
  try {
    await requestData(isEnterprise ? '/api/settlement/auth/logout' : '/api/auth/logout', { method: 'POST', tokenKey: key })
  } catch { /* 本地退出仍完成，服务端会话以撤销结果或TTL为准。 */ }
  finally {
    busy.value = false
    if (localStorage.getItem(key) === captured && enterprise.value === isEnterprise) {
      if (isEnterprise) { clearSettlementAuthStorage(); settlement.initAuth() }
      else { clearAuthSession(); park.token = null; park.userInfo = null }
      await router.replace(isEnterprise ? '/settlement/login' : '/park/login')
    }
  }
}
const submit = async () => {
  if (busy.value) return
  if (!form.oldPassword || form.newPassword !== form.confirm) {
    ElMessage.error('请填写原密码，并确认两次新密码一致')
    return
  }
  const key = tokenKey()
  const captured = localStorage.getItem(key)
  const isEnterprise = enterprise.value
  busy.value = true
  try {
    await requestData(isEnterprise ? '/api/settlement/profile/password' : '/api/auth/password', {
      method: 'PUT', tokenKey: key, body: JSON.stringify({ oldPassword: form.oldPassword, newPassword: form.newPassword }),
    })
    if (localStorage.getItem(key) !== captured || enterprise.value !== isEnterprise) return
    form.oldPassword = ''; form.newPassword = ''; form.confirm = ''
    ElMessage.success(isEnterprise ? '密码已修改' : '密码已修改，请重新登录')
    if (isEnterprise) await router.replace('/settlement/portal')
    else {
      clearAuthSession(); park.token = null; park.userInfo = null
      await router.replace('/park/login')
    }
  } catch (error) {
    if (localStorage.getItem(key) === captured && enterprise.value === isEnterprise) ElMessage.error(error instanceof Error ? error.message : '改密失败，请重试')
  } finally { busy.value = false }
}
</script>

<template>
  <main class="password-page">
    <section class="password-form" aria-labelledby="password-title">
      <h1 id="password-title">修改登录密码</h1>
      <p>首次使用或密码被重置后，请先设置自己的密码。</p>
      <el-form label-position="top" @submit.prevent="submit">
        <el-form-item label="原密码"><el-input v-model="form.oldPassword" type="password" show-password autocomplete="current-password" /></el-form-item>
        <el-form-item label="新密码"><el-input v-model="form.newPassword" type="password" show-password autocomplete="new-password" /></el-form-item>
        <p class="password-hint">15～128个字符；不要使用常见口令、账号或原密码，首尾不能有空白。</p>
        <el-form-item label="确认新密码"><el-input v-model="form.confirm" type="password" show-password autocomplete="new-password" /></el-form-item>
        <el-button type="primary" native-type="submit" :loading="busy">保存密码</el-button>
        <el-button :disabled="busy" @click="leave">退出登录</el-button>
      </el-form>
    </section>
  </main>
</template>

<style scoped>
.password-page { min-height: 100vh; display: grid; place-items: center; background: var(--el-bg-color-page); }
.password-form { width: 400px; padding: 32px; }
h1 { margin-top: 0; font-size: 24px; color: var(--el-text-color-primary); }
p { color: var(--el-text-color-secondary); line-height: 1.7; }
.password-hint { font-size: 13px; }
</style>
