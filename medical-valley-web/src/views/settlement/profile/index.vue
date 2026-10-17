<script setup lang="ts">
import {
  ElButton,
  ElMessage,
  ElForm,
  ElFormItem,
  ElIcon,
  ElInput,
} from 'element-plus'

import { ref, computed, onMounted } from 'vue'
import { User, Phone, Clock, Lock, Edit } from '@element-plus/icons-vue'
import {
  getSettlementProfile,
  updateSettlementProfile,
  changeSettlementPassword,
  type SettlementProfile,
} from '@/services/settlement'

const profile = ref<SettlementProfile | null>(null)
const loading = ref(false)

const profileForm = ref({ contactName: '', phone: '' })
const savingProfile = ref(false)

const passwordForm = ref({ oldPassword: '', newPassword: '', confirmPassword: '' })
const savingPassword = ref(false)

const activeSection = ref<'profile' | 'security'>('profile')

const statusInfo = computed(() => {
  if (profile.value && !profile.value.enterpriseVerified) return { label: '待核验', color: '#f97316' }
  const map: Record<string, { label: string; color: string }> = {
    active: { label: '正常', color: 'var(--success)' },
    pending: { label: '待审核', color: 'var(--warning)' },
  }
  return map[profile.value?.status ?? ''] ?? { label: profile.value?.status ?? '-', color: 'var(--text-muted)' }
})

const loadProfile = async () => {
  loading.value = true
  try {
    profile.value = await getSettlementProfile()
    profileForm.value = {
      contactName: profile.value.contactName,
      phone: profile.value.phone,
    }
  } catch (error) {
    console.error(error)
    ElMessage({ message: '加载企业资料失败', type: 'error', plain: true })
  } finally {
    loading.value = false
  }
}

const saveProfile = async () => {
  if (!profileForm.value.contactName.trim() || !profileForm.value.phone.trim()) {
    ElMessage({ message: '请填写必填项', type: 'warning', plain: true })
    return
  }
  if (!/^1\d{10}$/.test(profileForm.value.phone.trim())) {
    ElMessage({ message: '联系电话格式不正确', type: 'warning', plain: true })
    return
  }

  savingProfile.value = true
  try {
    profile.value = await updateSettlementProfile({
      contactName: profileForm.value.contactName.trim(),
      phone: profileForm.value.phone.trim(),
    })
    ElMessage({ message: '资料保存成功', type: 'success', plain: true })
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '保存失败', type: 'error', plain: true })
  } finally {
    savingProfile.value = false
  }
}

const savePassword = async () => {
  if (!passwordForm.value.oldPassword || !passwordForm.value.newPassword) {
    ElMessage({ message: '请填写原密码和新密码', type: 'warning', plain: true })
    return
  }
  if (passwordForm.value.newPassword.length < 6) {
    ElMessage({ message: '新密码至少6位', type: 'warning', plain: true })
    return
  }
  if (passwordForm.value.newPassword !== passwordForm.value.newPassword.trim()) {
    ElMessage({ message: '新密码首尾不能包含空白字符', type: 'warning', plain: true })
    return
  }
  if (passwordForm.value.newPassword !== passwordForm.value.confirmPassword) {
    ElMessage({ message: '两次输入的新密码不一致', type: 'warning', plain: true })
    return
  }

  savingPassword.value = true
  try {
    await changeSettlementPassword({
      oldPassword: passwordForm.value.oldPassword,
      newPassword: passwordForm.value.newPassword,
    })
    ElMessage({ message: '密码修改成功', type: 'success', plain: true })
    passwordForm.value = { oldPassword: '', newPassword: '', confirmPassword: '' }
  } catch (error) {
    ElMessage({ message: error instanceof Error ? error.message : '密码修改失败', type: 'error', plain: true })
  } finally {
    savingPassword.value = false
  }
}

onMounted(() => {
  void loadProfile()
})
</script>

<template>
  <div class="profile">
      <!-- 档案头（页面身份由 hero 卡承担，标题在顶栏；v-loading 与 v-if 拆开，否则加载态不可见） -->
      <div class="hero-wrapper" :class="{ 'hero-wrapper--loading': loading && !profile }" v-loading="loading">
        <section class="hero" v-if="profile">
        <div class="hero__avatar">{{ profile.enterpriseName.charAt(0) }}</div>
        <div class="hero__main">
          <div class="hero__name-row">
            <h2 class="hero__name">{{ profile.enterpriseName }}</h2>
            <span class="hero__status" :style="{ '--status-color': statusInfo.color }">
              {{ statusInfo.label }}
            </span>
          </div>
          <ul class="hero__meta">
            <li>
              <el-icon :size="13"><User /></el-icon>
              <span class="meta-label">登录账号</span>
              <b class="meta-value">{{ profile.account }}</b>
            </li>
            <li>
              <el-icon :size="13"><Phone /></el-icon>
              <span class="meta-label">联系电话</span>
              <b class="meta-value">{{ profile.phone || '-' }}</b>
            </li>
            <li>
              <el-icon :size="13"><Clock /></el-icon>
              <span class="meta-label">最近登录</span>
              <b class="meta-value">{{ profile.lastLogin || '-' }}</b>
            </li>
          </ul>
          <p class="hero__tip">修改账号或企业名称，请联系园区</p>
        </div>
        </section>
      </div>

      <!-- 设置区：左导航 + 右内容 -->
      <div class="settings-body">
        <nav class="settings-nav">
          <button
            class="settings-nav__item"
            :class="{ 'is-active': activeSection === 'profile' }"
            @click="activeSection = 'profile'"
          >
            <el-icon :size="15"><Edit /></el-icon>
            联系信息
          </button>
          <button
            class="settings-nav__item"
            :class="{ 'is-active': activeSection === 'security' }"
            @click="activeSection = 'security'"
          >
            <el-icon :size="15"><Lock /></el-icon>
            修改密码
          </button>
        </nav>

        <section class="settings-content">
          <template v-if="activeSection === 'profile'">
            <div class="settings-content__header">
              <h3>联系信息</h3>
              <p>园区将通过以下信息与您联系</p>
            </div>
            <el-form label-width="80px" class="settings-form">
              <el-form-item label="联系人" required>
                <el-input v-model="profileForm.contactName" placeholder="请输入联系人姓名" />
              </el-form-item>
              <el-form-item label="联系电话" required>
                <el-input v-model="profileForm.phone" placeholder="请输入联系电话" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :loading="savingProfile" @click="saveProfile">保存资料</el-button>
              </el-form-item>
            </el-form>
          </template>

          <template v-else>
            <div class="settings-content__header">
              <h3>修改密码</h3>
              <p>输入原密码和新密码，保存修改</p>
            </div>
            <el-form label-width="80px" class="settings-form">
              <el-form-item label="原密码" required>
                <el-input v-model="passwordForm.oldPassword" type="password" show-password placeholder="请输入原密码" />
              </el-form-item>
              <el-form-item label="新密码" required>
                <el-input v-model="passwordForm.newPassword" type="password" show-password placeholder="至少6位" />
              </el-form-item>
              <el-form-item label="确认密码" required>
                <el-input v-model="passwordForm.confirmPassword" type="password" show-password placeholder="再次输入新密码" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :loading="savingPassword" @click="savePassword">修改密码</el-button>
              </el-form-item>
            </el-form>
          </template>
        </section>
      </div>
  </div>
</template>

<style scoped>
.profile {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 10px;
  min-height: 0;
  overflow: auto;
  box-sizing: border-box;
}

/* 档案头 */
.hero-wrapper {
  min-height: 0;
}

.hero-wrapper--loading {
  /* 资料加载前保留遮罩的可见高度，加载完成后由卡片自身撑开 */
  min-height: 160px;
}

.hero {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 20px 22px;
  border-radius: 12px;
  background:
    radial-gradient(600px 140px at 100% 0%, color-mix(in srgb, var(--accent) 10%, transparent), transparent),
    var(--bg-card);
  border: 1px solid var(--border);
}

.hero__avatar {
  width: 60px;
  height: 60px;
  border-radius: 16px;
  background: linear-gradient(135deg, var(--accent) 0%, var(--accent-hover) 100%);
  color: #fff;
  font-size: 24px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  box-shadow: 0 4px 12px rgba(59, 130, 246, 0.25);
}

.hero__main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.hero__name-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.hero__name {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
  color: var(--text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.hero__status {
  padding: 3px 12px;
  border-radius: 20px;
  font-size: 11px;
  font-weight: 600;
  flex-shrink: 0;
  background: color-mix(in srgb, var(--status-color) 15%, transparent);
  color: var(--status-color);
}

.hero__meta {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  gap: 28px;
  flex-wrap: wrap;
}

.hero__meta li {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--text-secondary);
}

.meta-label {
  color: var(--text-muted);
}

.meta-value {
  font-weight: 600;
  color: var(--text-primary);
}

.hero__tip {
  margin: 0;
  font-size: 11px;
  color: var(--text-muted);
}

/* 设置区 */
.settings-body {
  display: flex;
  gap: 14px;
  align-items: flex-start;
}

.settings-nav {
  width: 200px;
  flex-shrink: 0;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  padding: 8px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.settings-nav__item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 10px 12px;
  border: none;
  border-radius: 8px;
  background: transparent;
  font-size: 13px;
  color: var(--text-secondary);
  cursor: pointer;
  text-align: left;
  transition: background-color var(--motion-fast) var(--ease-out), color var(--motion-fast) var(--ease-out);
}

.settings-nav__item:hover {
  background: var(--bg-secondary);
  color: var(--text-primary);
}

.settings-nav__item.is-active {
  background: var(--accent-soft);
  color: var(--accent);
  font-weight: 600;
}

.settings-content {
  flex: 1;
  min-width: 0;
  border-radius: 12px;
  background: var(--bg-card);
  border: 1px solid var(--border);
  padding: 18px 22px 14px;
}

.settings-content__header {
  padding-bottom: 14px;
  border-bottom: 1px solid var(--border);
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.settings-content__header h3 {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
}

.settings-content__header p {
  margin: 0;
  font-size: 11px;
  color: var(--text-muted);
}

.settings-form {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  column-gap: 18px;
  align-items: start;
  padding-top: 16px;
  max-width: 1080px;
}

.settings-form :deep(.el-form-item:last-child) {
  grid-column: 1 / -1;
  margin-bottom: 0;
}

@media (max-width: 900px) {
  .settings-form {
    grid-template-columns: minmax(0, 1fr);
    max-width: 100%;
  }
}
</style>
