<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import {
  listEnterpriseAccounts, listVerificationAudits, revokeEnterpriseVerification, searchVerificationTargets, verifyEnterpriseAccount,
  type EnterpriseAccount, type VerificationAudit, type VerificationTarget,
} from '@/services/enterpriseVerification'
const router = useRouter()
const canManage = computed(() => ['super', 'park'].includes(localStorage.getItem('park-user-role') ?? ''))
const rows = ref<EnterpriseAccount[]>([]), total = ref(0), page = ref(1), keyword = ref(''), verified = ref(''), loading = ref(false)
const current = ref<EnterpriseAccount | null>(null), mode = ref<'verify' | 'revoke'>('verify'), dialog = ref(false), saving = ref(false)
const targetId = ref<number>(), evidence = ref(''), targets = ref<VerificationTarget[]>([]), searching = ref(false)
const auditVisible = ref(false), auditAccount = ref<EnterpriseAccount | null>(null), audits = ref<VerificationAudit[]>([]), auditPage = ref(1), auditTotal = ref(0), auditLoading = ref(false)
let listSequence = 0, targetSequence = 0, auditSequence = 0
const error = (e: unknown) => ElMessage.error(e instanceof Error ? e.message : '操作失败')
const load = async () => {
  const sequence = ++listSequence; loading.value = true
  try { const result = await listEnterpriseAccounts(keyword.value.trim(), verified.value, page.value); if (sequence === listSequence) { rows.value = result.records; total.value = result.total } }
  catch (e) { if (sequence === listSequence) error(e) }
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
  if (!evidence.value.trim() || evidence.value.trim().length > 1000) { ElMessage.warning('请填写不超过 1000 字的依据或原因'); return }
  if (mode.value === 'verify' && !targetId.value) { ElMessage.warning('请选择明确的目标企业'); return }
  saving.value = true
  try {
    if (mode.value === 'verify') await verifyEnterpriseAccount(current.value, targetId.value!, evidence.value.trim())
    else await revokeEnterpriseVerification(current.value, evidence.value.trim())
    ElMessage.success(mode.value === 'verify' ? '核验完成，授权与依据已记录' : '核验已撤销，记录已保存')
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
onMounted(load)
</script>

<template>
  <section class="accounts-page">
    <header><h1>企业账号核验</h1><p>核实企业身份与联系人授权后，选择目标企业并记录依据。企业名称不作为身份凭证。</p></header>
    <el-alert title="历史账号默认待核验。更换已核验企业须先撤销原核验；有待审核申请的账号请通过申请审批核验。" type="info" :closable="false" />
    <div class="filters">
      <el-input v-model="keyword" placeholder="搜索账号、申报或绑定企业" clearable maxlength="100" @keyup.enter="search" />
      <el-select v-model="verified" placeholder="全部核验状态" @change="search"><el-option label="全部" value="" /><el-option label="待核验" value="false" /><el-option label="已核验" value="true" /></el-select>
      <el-button @click="search">查询</el-button>
    </div>
    <el-table v-loading="loading" :data="rows" border>
      <el-table-column label="账号" min-width="130"><template #default="{ row }">{{ row.account }}<small>账号 ID：{{ row.id }}</small></template></el-table-column>
      <el-table-column prop="enterpriseName" label="账号企业名称" min-width="160" />
      <el-table-column label="绑定企业" min-width="160"><template #default="{ row }">{{ row.boundEnterpriseName || '未绑定' }}<small v-if="row.enterpriseId">企业 ID：{{ row.enterpriseId }}</small></template></el-table-column>
      <el-table-column label="核验状态" width="110"><template #default="{ row }"><el-tag :type="row.enterpriseVerified ? 'success' : 'warning'">{{ row.enterpriseVerified ? '已核验' : '待核验' }}</el-tag></template></el-table-column>
      <el-table-column label="账号状态" width="100"><template #default="{ row }">{{ row.status === 'active' ? '正常' : row.status === 'pending' ? '待审核' : '已禁用' }}</template></el-table-column>
      <el-table-column label="当前申请" min-width="150"><template #default="{ row }"><span v-if="row.applyId">申请 ID：{{ row.applyId }}</span><span v-else>无</span><el-button v-if="pending(row)" link @click="router.push('/park/apply')">前往审批</el-button></template></el-table-column>
      <el-table-column label="操作" min-width="190"><template #default="{ row }">
        <el-button v-if="canManage && !row.enterpriseVerified" link type="primary" :disabled="pending(row) || !['active', 'pending'].includes(row.status)" @click="open(row, 'verify')">核验授权</el-button>
        <el-button v-if="canManage && row.enterpriseVerified" link type="danger" @click="open(row, 'revoke')">撤销核验</el-button>
        <el-button link @click="history(row)">审计记录</el-button>
      </template></el-table-column>
    </el-table>
    <el-pagination v-model:current-page="page" :total="total" :page-size="20" layout="total, prev, pager, next" @current-change="load" />
    <el-dialog v-model="dialog" :title="mode === 'verify' ? '核验企业归属并授权' : '撤销企业核验'" width="min(560px, 94vw)" :close-on-click-modal="!saving" :close-on-press-escape="!saving" :show-close="!saving">
      <p>账号：{{ current?.account }}（ID：{{ current?.id }}）</p>
      <el-form label-position="top">
        <el-form-item v-if="mode === 'verify'" label="明确选择目标企业（显示名称与 ID）" required><el-select v-model="targetId" filterable remote :remote-method="searchTargets" :loading="searching" placeholder="输入企业名称或 ID 搜索" style="width: 100%"><el-option v-for="target in targets" :key="target.id" :label="`${target.name} · ID ${target.id}`" :value="target.id" /></el-select></el-form-item>
        <el-alert v-else :title="`撤销后账号无法继续查询企业 ${current?.enterpriseId ?? ''} 的业务数据，原始数据保留。`" type="warning" :closable="false" />
        <el-form-item :label="mode === 'verify' ? '核验依据（证照核验、联系人授权等）' : '撤销原因'" required><el-input v-model="evidence" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="记录实际核验依据，请勿填写密码或模型密钥" /></el-form-item>
      </el-form>
      <template #footer><el-button :disabled="saving" @click="dialog = false">取消</el-button><el-button type="primary" :loading="saving" @click="save">{{ mode === 'verify' ? '已核实，确认授权' : '确认撤销' }}</el-button></template>
    </el-dialog>
    <el-dialog v-model="auditVisible" :title="`核验审计 · ${auditAccount?.account ?? ''}`" width="min(950px, 96vw)">
      <el-table v-loading="auditLoading" :data="audits" empty-text="暂无核验记录">
        <el-table-column prop="createdAt" label="时间" width="170" /><el-table-column label="操作人" min-width="120"><template #default="{ row }">{{ row.actorName }}<small>ID：{{ row.actorId }}</small></template></el-table-column>
        <el-table-column label="动作与来源" min-width="120"><template #default="{ row }">{{ row.action === 'verify' ? '核验授权' : '撤销核验' }}<small>{{ row.source === 'approval' ? `申请审批 ${row.applyId}` : '账号管理' }}</small></template></el-table-column>
        <el-table-column label="变更前 → 变更后" min-width="170"><template #default="{ row }">{{ row.beforeVerified ? '已核验' : '待核验' }} / {{ row.beforeEnterpriseId ?? '无' }} → {{ row.afterVerified ? '已核验' : '待核验' }} / {{ row.afterEnterpriseId ?? '无' }}</template></el-table-column>
        <el-table-column prop="evidence" label="依据或原因" min-width="220" />
      </el-table>
      <el-pagination v-model:current-page="auditPage" :total="auditTotal" :page-size="20" layout="total, prev, pager, next" @current-change="loadAudits" />
    </el-dialog>
  </section>
</template>
<style scoped>
.accounts-page { padding: 28px; display: grid; gap: 20px; }
h1 { margin: 0 0 8px; } header p, small { color: var(--text-muted); } small { display: block; margin-top: 5px; }
.filters { display: flex; gap: 12px; flex-wrap: wrap; } .filters .el-input { max-width: 360px; } .filters .el-select { width: 180px; }
.el-pagination { justify-content: flex-end; }
</style>
