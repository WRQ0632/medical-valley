import { chatFixture } from './chat-fixtures.mjs'
const today = '2026-10-20'
const base = {
  id: 1,
  enterpriseId: 1,
  enterpriseName: '示例医疗企业',
  name: '示例医疗企业',
  contact: '测试联系人',
  contactName: '测试联系人',
  contactPhone: '13800000000',
  phone: '13800000000',
  industry: '医疗器械',
  scale: '20-50人',
  address: '示例楼宇A座',
  description: '本地 mock 数据',
  status: 'active',
  createdAt: today + ' 09:00:00',
  updatedAt: today + ' 10:00:00',
}
const make = (n, fn) => Array.from({ length: n }, (_, i) => fn(i + 1))
const collections = {
  enterprises: make(23, (i) => ({
    ...base,
    id: i,
    name: `示例医疗企业 ${String(i).padStart(2, '0')}`,
    entryDate: today,
    status: i % 3 ? 'active' : 'pending',
  })),
  notices: make(23, (i) => ({
    id: i,
    title: `园区服务通知 ${String(i).padStart(2, '0')}`,
    type: ['park', 'activity', 'system'][i % 3],
    status: ['published', 'draft', 'offline'][i % 3],
    content: '这是一条本地 mock 公告，用于核对筛选、分页和弹窗；没有访问真实业务数据。',
    publisher: '模拟园区运营',
    publishDate: today,
    publishTime: today + ' 09:00:00',
    views: i,
  })),
  admins: make(23, (i) => ({
    id: i,
    account: 'mock_admin_' + i,
    name: '测试管理员' + i,
    role: ['super', 'park', 'property'][i % 3],
    department: '园区运营中心',
    phone: '13800000000',
    status: i % 4 ? 'enabled' : 'disabled',
  })),
  contracts: make(13, (i) => ({
    ...base,
    id: i,
    contractNo: 'MOCK-C' + i,
    contractType: 'lease',
    signingDate: today,
    expireDate: '2027-10-20',
    amount: 12000,
    status: 'active',
  })),
  repairs: make(4, (i) => ({
    ...base,
    id: i,
    revision: 1,
    repairNo: 'MOCK-R' + i,
    userName: '测试企业',
    reporter: '测试联系人',
    type: 'water',
    content: '公共区域照明检修 ' + i,
    location: 'A座一层',
    submitTime: today + ' 10:00:00',
    status: ['pending', 'processing', 'completed', 'timeout'][i % 4],
    handler: '模拟物业',
    progress: i === 4 ? 0 : i === 2 ? 100 : i * 20,
  })),
  feedbacks: make(4, (i) => ({
    id: i,
    userName: '测试企业',
    type: 'facility',
    content: '关于园区设施的建议 ' + i,
    submitTime: today + ' 10:00:00',
    status: ['pending', 'processing', 'replied', 'closed'][i % 4],
    processTime: 2,
    replyContent: '模拟物业回复',
  })),
  applies: make(4, (i) => ({
    ...base,
    id: i,
    applyNo: 'MOCK-A' + i,
    submitTime: today + ' 10:00:00',
    status: ['pending', 'processing', 'approved', 'rejected'][i % 4],
    reason: '模拟审核说明',
  })),
  spaces: make(4, (i) => ({
    id: i,
    spaceNo: 'A-' + i,
    building: 'A座',
    floor: 1,
    area: 80,
    status: 'vacant',
    type: 'office',
    price: 100,
    enterpriseId: null,
    enterpriseName: null,
  })),
  parkings: make(4, (i) => ({
    id: i,
    parkingNo: 'P-' + i,
    area: 'A区',
    type: 'fixed',
    status: 'vacant',
    enterpriseId: null,
    enterpriseName: null,
    plateNumber: null,
  })),
  accounts: make(3, (i) => ({
    id: i,
    account: 'mock_enterprise_' + i,
    enterpriseName: '示例企业' + i,
    enterpriseId: i === 1 ? 1 : null,
    boundEnterpriseName: i === 1 ? '示例医疗企业' : null,
    enterpriseVerified: i === 1,
    status: i === 3 ? 'disabled' : 'active',
    applyId: null,
  })),
  knowledge: make(2, (i) => ({
    id: i,
    title: i === 1 ? '园区入驻制度' : '内部设施维护说明',
    category: '园区制度',
    version: '1.0',
    visibility: i === 1 ? 'public' : 'internal',
    status: i === 1 ? 'published' : 'draft',
    filename: 'mock.txt',
    fileSize: 128,
    chunkCount: 3,
    createdAt: today,
    updatedAt: today + ' 10:00:00',
  })),
}
const typeLabels = {
  enterprise_status: { active: '正常', pending: '待入驻', expired: '已到期' },
  repair_type: { water: '水电维修', network: '网络', other: '其他' },
  repair_status: {
    pending: '待处理',
    processing: '处理中',
    completed: '已完成',
    timeout: '已超时',
  },
  feedback_type: { facility: '设施建议', service: '服务', feature: '功能建议', other: '其他' },
  feedback_status: { pending: '待处理', processing: '处理中', replied: '已回复', closed: '已关闭' },
  contract_type: { lease: '租赁合同', service: '服务合同' },
  contract_status: { active: '有效', expiring: '即将到期', expired: '已到期' },
  notice_type: { park: '园区通知', activity: '活动公告', system: '系统公告', tips: '温馨提示' },
  notice_status: { published: '已发布', draft: '草稿', offline: '已下线' },
  space_status: { vacant: '空闲', occupied: '已使用', reserved: '已预留' },
  parking_status: { vacant: '空闲', occupied: '已占用', reserved: '已预留' },
  parking_type: { fixed: '固定车位', temporary: '临时车位' },
}
const dicts = Object.fromEntries(
  Object.entries(typeLabels).map(([type, ls]) => [
    type,
    Object.entries(ls).map(([code, label], i) => ({ type, code, label, sortOrder: i })),
  ]),
)
export const events = []
const ok = (res, data, status = 200) => {
  res.statusCode = status
  res.setHeader('Content-Type', 'application/json')
  res.end(JSON.stringify({ success: true, message: 'mock', data }))
}
const fail = (res, message, status = 500) => {
  res.statusCode = status
  res.setHeader('Content-Type', 'application/json')
  res.end(JSON.stringify({ success: false, message, data: null }))
}
const count = (rows, key) =>
  rows.reduce((out, row) => ((out[row[key]] = (out[row[key]] || 0) + 1), out), {})
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms))
function filter(rows, q) {
  return rows.filter((row) => {
    const keyword = q.get('keyword') || ''
    if (keyword && !Object.values(row).join(' ').includes(keyword)) return false
    for (const k of ['status', 'type', 'role', 'department', 'building', 'area']) {
      const v = q.get(k)
      if (v && v !== 'all' && row[k] !== v && !(k === 'type' && row.contractType === v))
        return false
    }
    const verified = q.get('verified')
    if (verified && String(row.enterpriseVerified) !== verified) return false
    return true
  })
}
function paged(rows, q, scenario) {
  rows = scenario === 'empty' ? [] : filter(rows, q)
  const total = rows.length,
    page = Number(q.get('page') || 1),
    pageSize = Number(q.get('pageSize') || 20)
  return {
    total,
    page,
    pageSize,
    totalPages: Math.max(1, Math.ceil(total / pageSize)),
    records: rows.slice((page - 1) * pageSize, page * pageSize),
  }
}
const passwordChanged = new Set()
export async function mockApi(req, res) {
  const url = new URL(req.url, 'http://127.0.0.1:5181')
  const path = url.pathname
  const method = req.method || 'GET'
  const scenario = String(req.headers['x-review-case'] || 'normal')
  const token = String(req.headers.authorization || '')
  const role = token.includes('property')
    ? 'property'
    : token.includes('park-park')
      ? 'park'
      : 'super'
  events.push({ method, path, query: url.search, scenario, role })
  if (method === 'GET' && ['/api/auth/me', '/api/settlement/auth/me'].includes(path)) {
    return ok(res, { name: '合成管理员', role, account: 'mock_company', enterpriseName: '合成企业', enterpriseUserId: 1,
      passwordChangeRequired: scenario === 'password-required' && !passwordChanged.has(token) })
  }
  if (method === 'PUT' && ['/api/auth/password', '/api/settlement/profile/password'].includes(path)) {
    passwordChanged.add(token)
    return ok(res, null)
  }
  const isList =
    method === 'GET' &&
    (/^\/api\/(enterprises|notices|admins|contracts|repairs|feedbacks|applies|spaces|parkings|enterprise-accounts)$/.test(
      path,
    ) ||
      /^\/api\/settlement\/(apply|contracts|repairs|feedbacks|notices)\/list$/.test(path) ||
      ['/api/ai/knowledge/documents', '/api/ai/config'].includes(path))
  if (
    isList &&
    (scenario === 'list-error' ||
      (scenario === 'list-flaky' &&
        events.filter((e) => e.scenario === scenario && e.path === path).length === 1))
  )
    return fail(res, '模拟接口暂时不可用，请重试')
  if (isList && scenario === 'list-slow') await sleep(1800)
  if (isList && (url.searchParams.get('keyword') || '').includes('慢')) await sleep(1600)
  if (path === '/api/dicts') {
    if (scenario === 'dict-error') return fail(res, '模拟字典加载失败')
    if (scenario === 'dict-slow') await sleep(2400)
    return ok(res, dicts)
  }
  if (path.startsWith('/api/dicts/')) return ok(res, dicts[path.split('/').pop()] || [])
  let body = {}
  if (method !== 'GET' && method !== 'HEAD') {
    let raw = ''
    for await (const c of req) raw += c
    if (req.headers['content-type']?.includes('application/json')) {
      try {
        body = JSON.parse(raw)
      } catch {}
    }
  }
  if (await chatFixture({ path, scenario, res, ok })) return
  if (path === '/api/auth/login')
    return ok(res, {
      token: 'mock-park-' + (body.username === 'property' ? 'property' : 'super'),
      user: { name: '模拟管理员', role: body.username === 'property' ? 'property' : 'super' },
    })
  if (path === '/api/settlement/auth/login' || path === '/api/settlement/auth/register')
    return ok(res, {
      token: 'mock-settlement',
      user: { account: 'mock_company', enterpriseName: '示例医疗企业', enterpriseUserId: 1 },
      applyId: null,
    })
  if (path.endsWith('/logout')) return ok(res, null)
  if (path === '/api/notifications/inbox')
    return ok(
      res,
      collections.notices
        .filter((n) => n.status === 'published')
        .slice(0, 3)
        .map((n) => ({ ...n, hasRead: false })),
    )
  if (path === '/api/notifications/read-all') return ok(res, null)
  if (path === '/api/dashboard/overview')
    return ok(res, {
      enterpriseCount: 23,
      spaceUsageRate: 70,
      parkingUsageRate: 60,
      pendingRepairCount: 1,
      pendingApplyCount: 1,
      expiringContractCount: 0,
      unreadFeedbackCount: 1,
    })
  if (path === '/api/dashboard/chart-data')
    return ok(res, {
      months: ['2026-09', '2026-10'],
      contractTrendData: [2, 3],
      enterpriseGrowthData: [2, 4],
      repairTypeDistribution: [2, 1, 1, 0],
      parkingUsageRate: 60,
    })
  if (path.includes('/list-summary/')) {
    const type = path.split('/').pop()
    const names = {
      enterprise: 'enterprises',
      notice: 'notices',
      admin: 'admins',
      contract: 'contracts',
      repair: 'repairs',
      feedback: 'feedbacks',
      apply: 'applies',
      space: 'spaces',
      parking: 'parkings',
    }
    const rows = collections[names[type]] || []
    return ok(res, {
      total: rows.length,
      amount: rows.reduce((s, r) => s + (r.amount || 0), 0),
      nearExpiryCount: 0,
      todayLoginCount: 2,
      byStatus: count(rows, 'status'),
      byType: count(
        rows,
        type === 'admin' ? 'role' : type === 'contract' ? 'contractType' : 'type',
      ),
    })
  }
  if (path === '/api/enterprises/stats/distribution')
    return ok(res, {
      industries: [{ industry: '医疗器械', count: 23 }],
      scales: [{ scale: '20-50人', count: 23 }],
      statuses: [
        { status: 'active', count: 16 },
        { status: 'pending', count: 7 },
      ],
    })
  if (path === '/api/admins/stats/distribution')
    return ok(res, {
      roles: [
        { role: 'super', count: 7 },
        { role: 'park', count: 8 },
        { role: 'property', count: 8 },
      ],
      departments: [{ department: '园区运营中心', count: 23 }],
    })
  if (path === '/api/contracts/amount-trend')
    return ok(res, { months: ['2026-09', '2026-10'], amounts: [12000, 24000] })
  if (path === '/api/contracts/expiring') return ok(res, { records: [], total: 0 })
  const repairHistory = path.match(/^\/api\/(?:settlement\/)?repairs\/(\d+)\/history$/)
  if (repairHistory) {
    const repair = collections.repairs.find(item => item.id === Number(repairHistory[1]))
    if (!repair) return fail(res, '报修记录不存在', 400)
    if (scenario === 'history-error') return fail(res, '模拟处理记录读取失败', 500)
    const legacy = repair.id === 4
    return ok(res, {
      repair,
      timing: { id: repair.id, receivedAt: legacy ? null : today + ' 10:00:00', firstProcessedAt: legacy ? null : today + ' 10:12:30', completedAt: repair.status === 'completed' ? today + ' 11:00:00' : null },
      events: legacy ? [] : [
        { id: 2, action: 'updated', fromStatus: 'pending', status: 'processing', fromHandler: null, handler: '模拟物业', fromProgress: 0, progress: 20, actor: '测试管理员', occurredAt: today + ' 10:12:30', revision: 1 },
        { id: 1, action: 'created', fromStatus: null, status: 'pending', fromHandler: null, handler: null, fromProgress: null, progress: 0, actor: '企业用户', occurredAt: today + ' 10:00:00', revision: 0 },
      ],
    })
  }
  if (path === '/api/repairs/stats')
    return ok(res, {
      pendingCount: 1,
      processingCount: 1,
      completedCount: 1,
      timeoutCount: 1,
      timing: { responseSampleCount: 2, avgResponseMinutes: 12.5, completionSampleCount: 1, avgCompletionMinutes: 60 },
      avgProgress: 50,
      completionRate: 25,
    })
  if (path === '/api/feedbacks/stats/process-time')
    return ok(res, { averageProcessTime: 2, byType: [{ type: 'facility', avgProcessTime: 2 }] })
  if (path === '/api/spaces/buildings') return ok(res, ['A座'])
  if (path === '/api/parkings/areas') return ok(res, ['A区'])
  if (path === '/api/enterprise-accounts/targets')
    return ok(
      res,
      collections.enterprises.slice(0, 5).map((e) => ({ id: e.id, name: e.name })),
    )
  if (path.match(/\/enterprise-accounts\/\d+\/audits$/)) return ok(res, { records: [], total: 0 })
  if (path === '/api/settlement/profile')
    return ok(res, {
      ...base,
      account: 'mock_company',
      enterpriseUserId: 1,
      enterpriseVerified: true,
      lastLogin: today + ' 09:00:00',
    })
  if (path === '/api/settlement/apply/tasks/latest') return ok(res, null)
  if (path === '/api/settlement/ai/conversations') return ok(res, [])
  if (path.startsWith('/api/settlement/ai/conversations/')) return ok(res, [])
  if (path === '/api/ai/config')
    return ok(
      res,
      scenario === 'configured'
        ? [
            {
              id: 1,
              name: '本地模拟服务',
              baseUrl: 'https://example.invalid/v1',
              chatModel: 'mock-chat',
              embeddingModel: 'mock-embedding',
              apiKey: '',
              enabled: false,
            },
          ]
        : [],
    )
  if (path === '/api/ai/knowledge/documents/index-status')
    return ok(res, { state: 'disabled', message: 'mock 演示模式', chunkCount: 0, updatedAt: today })
  if (path.match(/\/api\/ai\/knowledge\/documents\/\d+$/))
    return ok(res, {
      document: collections.knowledge[0],
      chunks: [
        {
          id: 1,
          documentId: 1,
          ordinal: 1,
          location: '第一章',
          content: '仅用于本地浏览器检查的示例条款。',
        },
      ],
    })
  if (path === '/api/ai/chat' || path === '/api/settlement/ai/chat') {
    res.setHeader('Content-Type', 'text/event-stream')
    res.setHeader('Cache-Control', 'no-cache')
    for (const event of [
      { type: 'delta', content: '这是本地 mock 助手回复，未访问模型服务。' },
      { type: 'done', sessionId: 'mock-session' },
    ]) {
      res.write('data: ' + JSON.stringify(event) + '\n\n')
      await sleep(80)
    }
    res.end()
    return
  }
  if (path === '/api/ai/config/models' || path === '/api/ai/config/test')
    return fail(res, 'mock 验收不访问模型服务', 400)
  const mapping = {
    '/api/enterprise-accounts': 'accounts',
    '/api/ai/knowledge/documents': 'knowledge',
    '/api/settlement/apply/list': 'applies',
    '/api/settlement/contracts/list': 'contracts',
    '/api/settlement/repairs/list': 'repairs',
    '/api/settlement/feedbacks/list': 'feedbacks',
    '/api/settlement/notices/list': 'notices',
  }
  for (const key of [
    'enterprises',
    'notices',
    'admins',
    'contracts',
    'repairs',
    'feedbacks',
    'applies',
    'spaces',
    'parkings',
  ])
    mapping['/api/' + key] = key
  if (mapping[path]) {
    const key = mapping[path]
    if (method === 'GET') return ok(res, paged(collections[key], url.searchParams, scenario))
    if (
      role === 'property' &&
      ['notices', 'enterprises', 'admins', 'contracts', 'applies'].includes(key)
    )
      return fail(res, '模拟权限不足', 403)
    if (method === 'POST') {
      const row = { ...body, id: Math.max(0, ...collections[key].map((i) => i.id)) + 1 }
      collections[key].unshift(row)
      return ok(res, row)
    }
  }
  for (const [prefix, key] of Object.entries(mapping)) {
    if (path.startsWith(prefix + '/')) {
      const id = Number(path.slice(prefix.length + 1).split('/')[0])
      const item = collections[key].find((x) => x.id === id)
      if (method === 'GET' && path.endsWith('/materials')) return ok(res, [])
      if (method === 'GET') return item ? ok(res, item) : fail(res, '模拟记录不存在', 404)
      if (method === 'PUT' && item) {
        Object.assign(item, body)
        return ok(res, item)
      }
      if (method === 'DELETE') {
        collections[key] = collections[key].filter((x) => x.id !== id)
        return ok(res, null)
      }
      return ok(res, null)
    }
  }
  console.log('UNHANDLED MOCK', method, path)
  return fail(res, '未配置的 mock 路径：' + path, 501)
}
