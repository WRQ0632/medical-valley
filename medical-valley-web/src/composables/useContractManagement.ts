import { computed, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useServerList } from '@/composables/useServerList'
import { useListSummary } from '@/composables/useListSummary'
import {
  createContract,
  deleteContract,
  getContractAmountTrend,
  getContractList,
  getExpiringContracts,
  updateContract,
  type ContractAmountTrend,
  type ContractItem,
  type ContractPayload,
} from '@/services/contract'
import { getEnterpriseList, type EnterpriseItem } from '@/services/enterprise'
import { getDictLabel, getDictOptions } from '@/services/dict'
import { exportCsv } from '@/utils/exportCsv'
import { confirmAndFetchAllPages } from '@/utils/exportConfirmation'
import { getLocalToday } from '@/utils/date'

type ContractType = ContractItem['contractType']
type ContractStatus = ContractItem['status']

/** 管理合同列表、筛选、表单和 CRUD 操作。图表配置留在合同页面。 */
export function useContractManagement() {
  const searchQuery = ref('')
  const statusFilter = ref<string>('all')
  const typeFilter = ref<string>('all')
  const enterpriseOptions = ref<EnterpriseItem[]>([])
  const dialogVisible = ref(false)
  const dialogMode = ref<'create' | 'edit' | 'view'>('create')
  const currentContractId = ref<number | null>(null)
  const submitting = ref(false)
  const exporting = ref(false)
  const contractForm = reactive<ContractPayload>({
    contractNo: '',
    enterpriseId: 0,
    contractType: 'lease',
    signingDate: '',
    expireDate: '',
    status: 'active',
    amount: 0,
  })

  const statusOptions = computed(() => [
    { label: '全部状态', value: 'all' },
    ...getDictOptions('contract_status').map(item => ({ label: item.label, value: item.code })),
  ])
  const typeOptions = computed(() => [
    { label: '全部类型', value: 'all' },
    ...getDictOptions('contract_type').map(item => ({ label: item.label, value: item.code })),
  ])

  const { summary, loading: summaryLoading, error: summaryError, reload: loadSummary } = useListSummary('contract')
  const {
    records: contracts,
    total,
    currentPage,
    pageSize,
    loading,
    error: listError,
    reload,
  } = useServerList<ContractItem>(
    getContractList,
    () => ({ keyword: searchQuery.value, status: statusFilter.value, type: typeFilter.value }),
    10,
  )

  const expiringWithin3Days = ref<ContractItem[]>([])
  const monthlyTrend = ref<ContractAmountTrend>({ months: [], amounts: [] })
  const getStatusLabel = (status: ContractStatus) => getDictLabel('contract_status', status)
  const getTypeLabel = (type: ContractType) => getDictLabel('contract_type', type)

  const loadExpiring = async () => {
    try {
      expiringWithin3Days.value = (await getExpiringContracts(3, 10)).records
    } catch {
      expiringWithin3Days.value = []
      ElMessage.error('加载到期提醒失败')
    }
  }

  const loadAmountTrend = async () => {
    try {
      monthlyTrend.value = await getContractAmountTrend()
    } catch (error) {
      console.error(error)
    }
  }

  const loadContracts = async () => {
    await Promise.all([reload(), loadSummary(), loadExpiring(), loadAmountTrend()])
  }

  let enterpriseRequest = 0
  const loadEnterpriseOptions = async (keyword = '') => {
    const request = ++enterpriseRequest
    try {
      const data = await getEnterpriseList({ keyword, page: 1, pageSize: 30 })
      if (request !== enterpriseRequest) return
      enterpriseOptions.value = data.records
      const firstEnterprise = enterpriseOptions.value[0]
      if (!keyword && !contractForm.enterpriseId && firstEnterprise) {
        contractForm.enterpriseId = firstEnterprise.id
      }
    } catch (error) {
      console.error(error)
    }
  }

  const resetContractForm = () => {
    currentContractId.value = null
    contractForm.contractNo = ''
    contractForm.enterpriseId = enterpriseOptions.value[0]?.id ?? 0
    contractForm.contractType = 'lease'
    contractForm.signingDate = getLocalToday()
    contractForm.expireDate = getLocalToday()
    contractForm.status = 'active'
    contractForm.amount = 0
  }

  let dialogRequest = 0
  const openContractDialog = async (mode: 'create' | 'edit' | 'view', item?: ContractItem) => {
    const request = ++dialogRequest
    if (item) await loadEnterpriseOptions(item.enterpriseName)
    if (request !== dialogRequest) return
    dialogMode.value = mode

    if (!item) {
      resetContractForm()
    } else {
      currentContractId.value = item.id
      contractForm.contractNo = item.contractNo
      contractForm.enterpriseId = item.enterpriseId ?? 0
      contractForm.contractType = item.contractType
      contractForm.signingDate = item.signingDate
      contractForm.expireDate = item.expireDate
      contractForm.status = item.status
      contractForm.amount = item.amount
    }

    dialogVisible.value = true
  }

  const validateContractForm = () => {
    if (!contractForm.contractNo.trim()) return '合同编号不能为空'
    if (!contractForm.enterpriseId) return '请选择所属企业'
    if (!contractForm.signingDate || !contractForm.expireDate) return '签订日期和到期日期不能为空'
    if (contractForm.expireDate < contractForm.signingDate) return '到期日期不能早于签订日期'
    if (contractForm.amount < 0) return '合同金额不能为负数'
    return ''
  }

  const submitContract = async () => {
    const validationError = validateContractForm()
    if (validationError) {
      ElMessage({ message: validationError, type: 'warning', plain: true })
      return
    }

    submitting.value = true
    try {
      if (dialogMode.value === 'create') {
        await createContract({ ...contractForm })
        ElMessage({ message: '合同已添加', type: 'success', plain: true })
      } else if (currentContractId.value != null) {
        await updateContract(currentContractId.value, { ...contractForm })
        ElMessage({ message: '合同已保存', type: 'success', plain: true })
      }

      dialogVisible.value = false
      await loadContracts()
    } catch (error) {
      ElMessage({
        message: error instanceof Error ? error.message : '合同保存失败',
        type: 'error',
        plain: true,
      })
    } finally {
      submitting.value = false
    }
  }

  const handleAction = async (action: string, row?: ContractItem) => {
    if (action === '添加合同') {
      void openContractDialog('create')
      return
    }
    if (!row) return
    if (action === '查看') {
      void openContractDialog('view', row)
      return
    }
    if (action === '编辑') {
      void openContractDialog('edit', row)
      return
    }
    if (action !== '删除') return

    try {
      await ElMessageBox.confirm(`确认删除合同“${row.contractNo}”吗？`, '删除确认', {
        type: 'warning',
        confirmButtonText: '删除',
        cancelButtonText: '取消',
      })
      await deleteContract(row.id)
      ElMessage({ message: '合同已删除', type: 'success', plain: true })
      await loadContracts()
    } catch (error) {
      if (error === 'cancel') return
      ElMessage({
        message: error instanceof Error ? error.message : '合同删除失败',
        type: 'error',
        plain: true,
      })
    }
  }

  const handleExport = async () => {
    if (exporting.value) return
    exporting.value = true
    try {
      const filters = {
        keyword: searchQuery.value,
        status: statusFilter.value,
        type: typeFilter.value,
      }
      const all = await confirmAndFetchAllPages(getContractList, filters, {
        resource: '合同记录',
        scope: '当前合同列表筛选结果（关键词、状态、类型）',
        sensitiveFields: '企业名称、合同期限和合同金额',
      })
      if (all === null) return
      exportCsv(
        `合同列表_${new Date().toISOString().slice(0, 10)}.csv`,
        ['合同编号', '企业名称', '合同类型', '签订日期', '到期日期', '状态', '合同金额（元）'],
        all.map(item => [
          item.contractNo, item.enterpriseName, getTypeLabel(item.contractType),
          item.signingDate, item.expireDate, getStatusLabel(item.status), item.amount,
        ]),
      )
      ElMessage({ message: `已导出 ${all.length} 条合同记录`, type: 'success', plain: true })
    } catch (error) {
      ElMessage({ message: error instanceof Error ? error.message : '导出失败', type: 'error', plain: true })
    } finally {
      exporting.value = false
    }
  }

  return {
    searchQuery,
    statusFilter,
    typeFilter,
    enterpriseOptions,
    dialogVisible,
    dialogMode,
    currentContractId,
    submitting,
    exporting,
    contractForm,
    statusOptions,
    typeOptions,
    summary,
    summaryLoading,
    summaryError,
    contracts,
    total,
    currentPage,
    pageSize,
    loading,
    listError,
    expiringWithin3Days,
    monthlyTrend,
    getStatusLabel,
    getTypeLabel,
    loadContracts,
    loadEnterpriseOptions,
    resetContractForm,
    openContractDialog,
    validateContractForm,
    submitContract,
    handleAction,
    handleExport,
  }
}
