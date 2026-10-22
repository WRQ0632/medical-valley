<script setup lang="ts">
import { newPasswordError } from '@/utils/passwordPolicy'
import '@/styles/park-management.css'
import {
  ElAlert,
  ElButton,
  ElDialog,
  ElMessage,
  ElForm,
  ElFormItem,
  ElIcon,
  ElInput,
  ElOption,
  ElPagination,
  ElSelect,
  ElTable,
  ElTableColumn,
  ElTag,
  ElTooltip,
} from 'element-plus'

import { computed, onMounted, ref } from 'vue'
import { QuestionFilled } from '@element-plus/icons-vue'
import { useRouter } from 'vue-router'
import {
  listEnterpriseAccounts, listVerificationAudits, revokeEnterpriseVerification, searchVerificationTargets, verifyEnterpriseAccount,
  resetEnterpriseAccountPassword,
  type EnterpriseAccount, type VerificationAudit, type VerificationTarget,
} from '@/services/enterpriseVerification'
const router = useRouter()
const canManage = computed(() => ['super', 'park'].includes(localStorage.getItem('park-user-role') ?? ''))
const rows = ref<EnterpriseAccount[]>([]), total = ref(0), page = ref(1), keyword = ref(''), verified = ref(''), loading = ref(false)
const listError = ref('')
const current = ref<EnterpriseAccount | null>(null), mode = ref<'verify' | 'revoke'>('verify'), dialog = ref(false), saving = ref(false)
const targetId = ref<number>(), evidence = ref(''), targets = ref<VerificationTarget[]>([]), searching = ref(false)
const auditVisible = ref(false), auditAccount = ref<EnterpriseAccount | null>(null), audits = ref<VerificationAudit[]>([]), auditPage = ref(1), auditTotal = ref(0), auditLoading = ref(false)
const passwordDialog = ref(false), passwordAccount = ref<EnterpriseAccount | null>(null), newPassword = ref(''), confirmPassword = ref(''), passwordSaving = ref(false)
let listSequence = 0, targetSequence = 0, auditSequence = 0
const error = (e: unknown) => ElMessage.error(e instanceof Error ? e.message : '操作失败')
const load = async () => {
  const sequence = ++listSequence; loading.value = true
  try { const result = await listEnterpriseAccounts(keyword.value.trim(), verified.value, page.value); if (sequence === listSequence) { rows.value = result.records; total.value = result.total; listError.value = '' } }
  catch (e) { if (sequence === listSequence) listError.value = e instanceof Error ? e.message : '加载企业账号失败' }
  finally { if (sequence === listSequence) loading.value = false }
}
const search = () => { page.value = 1; void load() }
const pending = (row: EnterpriseAccount) => row.applyOwnerId === row.id && ['pending', 'processing'].includes(row.applyStatus ?? '')
const searchTargets = async (value: string) => {
  const sequence = ++targetSequence; searching.value = true
  try { const result = await searchVerificationTargets(value); if (sequence === targetSequence) targets.value = result }
  catch (e) { if (sequence === targetSequence) error(e) }
  finally { if (sequence === targetSequence) searching.value = false }
}
const open = (row: EnterpriseAccount, action: 'verify' | 'revoke') => {
  current.value = { ...row }; mode.value = action; targetId.value = undefined; evidence.value = ''; targets.value = []; dialog.value = true
  if (action === 'verify') void searchTargets('')
}
const save = async () => {
  if (!current.value || saving.value) return
  if (!evidence.value.trim() || evidence.value.trim().length > 1000) { ElMessage.warning('请填写不超过 1000 字的操作依据'); return }
  if (mode.value === 'verify' && !targetId.value) { ElMessage.warning('请选择明确的目标企业'); return }
  saving.value = true
  try {
    if (mode.value === 'verify') await verifyEnterpriseAccount(current.value, targetId.value!, evidence.value.trim())
    else await revokeEnterpriseVerification(current.value, evidence.value.trim())
    ElMessage.success(mode.value === 'verify' ? '已核验授权，依据已保存' : '已撤销核验，记录已保存')
    dialog.value = false; await load()
  } catch (e) { error(e) }
  finally { saving.value = false }
}
const loadAudits = async () => {
  if (!auditAccount.value) return
  const sequence = ++auditSequence; auditLoading.value = true
  try { const result = await listVerificationAudits(auditAccount.value.id, auditPage.value); if (sequence === auditSequence) { audits.value = result.records; auditTotal.value = result.total } }
  catch (e) { if (sequence === auditSequence) error(e) }
  finally { if (sequence === auditSequence) auditLoading.value = false }
}
const history = (row: EnterpriseAccount) => { auditAccount.value = row; audits.value = []; auditPage.value = 1; auditTotal.value = 0; auditVisible.value = true; void loadAudits() }
const openPasswordReset = (row: EnterpriseAccount) => {
  passwordAccount.value = row
  newPassword.value = ''
  confirmPassword.value = ''
  passwordDialog.value = true
}
const resetPassword = async () => {
  if (!passwordAccount.value || passwordSaving.value) return
  const policyError = newPasswordError(newPassword.value, passwordAccount.value.account)
  if (policyError) { ElMessage.warning(policyError); return }
  if (newPassword.value !== confirmPassword.value) { ElMessage.warning('两次输入的密码不一致'); return }
  passwordSaving.value = true
  try {
    await resetEnterpriseAccountPassword(passwordAccount.value.id, newPassword.value)
    ElMessage.success('密码已重置，该账号需重新登录')
    passwordDialog.value = false
    newPassword.value = ''
    confirmPassword.value = ''
  } catch (e) { error(e) }
  finally { passwordSaving.value = false }
}
onMounted(load)
</script>

<template>
  <section class="accounts-page park-management-page">
    <header class="management-header"><div><div class="management-title"><h1>企业账号</h1><span v-if="!listError" class="management-count">{{ total }} 个账号</span></div><p>核验企业身份，管理账号密码</p></div></header>
    <section class="management-panel">
      <el-alert class="verification-notice" type="info" :closable="false">
        <template #title>
          历史账号默认待核验。管理员请核实企业身份与联系人授权后确认归属。
          <el-tooltip content="企业名称不能作为身份凭证。更换企业前请先撤销原核验；有待审申请时请通过申请审核核验。" placement="top">
            <el-icon tabindex="0" aria-label="核验说明"><QuestionFilled /></el-icon>
          </el-tooltip>
        </template>
      </el-alert>
      <div class="filters">
        <el-input v-model="keyword" placeholder="搜索账号、申报或所属企业" clearable maxlength="100" @keyup.enter="search" />
        <el-select v-model="verified" placeholder="全部核验状态" @change="search"><el-option label="全部" value="" /><el-option label="待核验" value="false" /><el-option label="已核验" value="true" /></el-select>
        <el-button class="management-action" @click="search">查询</el-button>
      </div>
      <el-alert v-if="listError" class="management-error" :title="listError" type="error" :closable="false" show-icon>
        <el-button :loading="loading" @click="load">重新加载</el-button>
      </el-alert>
      <el-table v-if="!listError || rows.length" class="management-table" v-loading="loading" :data="rows" empty-text="暂无匹配的企业账号">
        <el-table-column label="账号" min-width="130"><template #default="{ row }">{{ row.account }}<small>账号编号：{{ row.id }}</small></template></el-table-column>
        <el-table-column prop="enterpriseName" label="申报企业" min-width="160" />
        <el-table-column label="所属企业" min-width="160"><template #default="{ row }">{{ row.boundEnterpriseName || '未绑定' }}<small v-if="row.enterpriseId">企业编号：{{ row.enterpriseId }}</small></template></el-table-column>
        <el-table-column label="核验状态" width="110"><template #default="{ row }"><el-tag :type="row.enterpriseVerified ? 'success' : 'warning'">{{ row.enterpriseVerified ? '已核验' : '待核验' }}</el-tag></template></el-table-column>
        <el-table-column label="账号状态" width="100"><template #default="{ row }">{{ row.status === 'active' ? '正常' : row.status === 'pending' ? '待审核' : '已停用' }}</template></el-table-column>
        <el-table-column label="当前申请" min-width="150"><template #default="{ row }"><span v-if="row.applyId">申请编号：{{ row.applyId }}</span><span v-else>无</span><el-button v-if="pending(row)" link @click="router.push('/park/apply')">审核申请</el-button></template></el-table-column>
        <el-table-column label="操作" min-width="260"><template #default="{ row }">
          <el-button v-if="canManage && !row.enterpriseVerified" link type="primary" :disabled="pending(row) || !['active', 'pending'].includes(row.status)" @click="open(row, 'verify')">核验授权</el-button>
          <el-button v-if="canManage && row.enterpriseVerified" link type="danger" @click="open(row, 'revoke')">撤销核验</el-button>
          <el-button v-if="canManage && ['active', 'pending'].includes(row.status)" link type="warning" @click="openPasswordReset(row)">重置密码</el-button>
          <el-button link @click="history(row)">核验记录</el-button>
        </template></el-table-column>
      </el-table>
      <el-pagination class="management-pagination" v-model:current-page="page" :total="total" :page-size="20" :disabled="loading || !!listError" layout="total, prev, pager, next" @current-change="load" />
    </section>
    <el-dialog v-model="dialog" :title="mode === 'verify' ? '核验授权' : '撤销核验'" width="min(560px, 94vw)" :close-on-click-modal="!saving" :close-on-press-escape="!saving" :show-close="!saving" align-center append-to-body>
      <p>账号：{{ current?.account }}（编号：{{ current?.id }}）</p>
      <p v-if="mode === 'verify'">授权后，账号可查看所选企业数据。</p>
      <el-form label-position="top">
        <el-form-item v-if="mode === 'verify'" label="选择企业" required label-position="top"><el-select v-model="targetId" filterable remote :remote-method="searchTargets" :loading="searching" placeholder="搜索企业名称或编号" style="width: 100%"><el-option v-for="target in targets" :key="target.id" :label="`${target.name} · 编号 ${target.id}`" :value="target.id" /></el-select></el-form-item>
        <el-alert v-else :title="`撤销后，账号无法查看所属企业数据。管理员请核对企业编号 ${current?.enterpriseId ?? ''} 并填写撤销原因；原始数据会保留。`" type="warning" :closable="false" />
        <el-form-item :label="mode === 'verify' ? '核验依据' : '撤销原因'" required label-position="top"><el-input v-model="evidence" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="填写身份与授权依据，勿填密码或密钥" /></el-form-item>
      </el-form>
      <template #footer><el-button :disabled="saving" @click="dialog = false">取消</el-button><el-button type="primary" :loading="saving" @click="save">{{ mode === 'verify' ? '确认授权' : '确认撤销' }}</el-button></template>
    </el-dialog>
    <el-dialog v-model="auditVisible" :title="`核验记录 · ${auditAccount?.account ?? ''}`" width="min(950px, 96vw)" align-center append-to-body>
      <el-table v-loading="auditLoading" :data="audits" empty-text="暂无核验记录">
        <el-table-column prop="createdAt" label="时间" width="170" /><el-table-column label="操作人" min-width="120"><template #default="{ row }">{{ row.actorName }}<small>编号：{{ row.actorId }}</small></template></el-table-column>
        <el-table-column label="操作来源" min-width="120"><template #default="{ row }">{{ row.action === 'verify' ? '核验授权' : '撤销核验' }}<small>{{ row.source === 'approval' ? `申请审核 ${row.applyId}` : '账号管理' }}</small></template></el-table-column>
        <el-table-column label="变更内容" min-width="170"><template #default="{ row }">{{ row.beforeVerified ? '已核验' : '待核验' }} / {{ row.beforeEnterpriseId ?? '无' }} → {{ row.afterVerified ? '已核验' : '待核验' }} / {{ row.afterEnterpriseId ?? '无' }}</template></el-table-column>
        <el-table-column prop="evidence" label="操作依据" min-width="220" />
      </el-table>
      <el-pagination v-model:current-page="auditPage" :total="auditTotal" :page-size="20" layout="total, prev, pager, next" @current-change="loadAudits" />
    </el-dialog>
    <el-dialog v-model="passwordDialog" :title="`重置密码 · ${passwordAccount?.account ?? ''}`" width="min(520px, 94vw)" :close-on-click-modal="!passwordSaving" :show-close="!passwordSaving" align-center append-to-body>
      <el-alert title="请通过安全渠道告知本人新密码。重置后，该账号需重新登录。" type="warning" :closable="false" />
      <el-form label-position="top" style="margin-top: 16px">
        <el-form-item label="新密码" required label-position="top"><el-input v-model="newPassword" type="password" show-password placeholder="15～128个字符，避免常见口令" autocomplete="new-password" /></el-form-item>
        <el-form-item label="确认密码" required label-position="top"><el-input v-model="confirmPassword" type="password" show-password placeholder="15～128个字符，避免常见口令" autocomplete="new-password" @keyup.enter="resetPassword" /></el-form-item>
      </el-form>
      <template #footer><el-button :disabled="passwordSaving" @click="passwordDialog = false">取消</el-button><el-button type="warning" :loading="passwordSaving" @click="resetPassword">确认重置</el-button></template>
    </el-dialog>
  </section>
</template>
<style scoped>
.accounts-page small { display: block; margin-top: 4px; color: var(--text-muted); font-size: 11px; }
.verification-notice { margin-bottom: 12px; }
.verification-notice :deep(.el-alert__title) { font-size: 12px; line-height: 1.6; }
.filters { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; margin-bottom: 12px; }
.filters .el-input { width: 280px; max-width: 100%; }
.filters .el-select { width: 160px; }
.el-pagination { justify-content: flex-end; }
@media (max-width: 760px) {
  .filters .el-input { width: 100%; }
  .filters .el-select { flex: 1; min-width: 140px; }
}
</style>
