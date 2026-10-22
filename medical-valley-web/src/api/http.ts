/** 封装 HTTP 请求、认证处理、业务错误提示和可配置重试。 */
import { ElMessage } from 'element-plus'
import { handleSettlementUnauthorized } from '@/utils/settlementAuth'

/** 表示 HTTP 或业务接口错误。 */
export class ApiError extends Error {
  status: number  // HTTP 状态码

  constructor(message: string, status = 500) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

/** 请求配置选项；企业端调用方通过 tokenKey 指定独立会话存储。 */
export interface RequestOptions extends RequestInit {
  baseUrl?: string      // 自定义基础 URL
  showLoading?: boolean  // 是否显示加载提示
  loadingText?: string   // 加载提示文本
  retry?: number         // 显式配置的额外重试次数，默认0；有副作用的请求须谨慎开启
  retryDelay?: number    // 重试延迟（毫秒）
  tokenKey?: string      // 认证令牌存储键名，默认 'park-token'，企业端传 'settlement-token'
  skipAuth?: boolean     // 公开接口禁用 Authorization，并避免其 401 清理现有会话
}

/** 后端统一响应结构。 */
export interface ApiEnvelope<T> {
  success: boolean      // 请求是否成功
  message: string       // 响应消息
  data: T               // 响应数据
  code?: string         // 可选的稳定业务错误码
}

/** Vite构建时确定API根地址：未配置回退本地8080，显式空字符串表示同源/api。 */
const resolveBaseUrl = () => import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'

/** 园区管理端认证相关存储键名列表 */
const PARK_AUTH_STORAGE_KEYS = ['park-token', 'park-user-name', 'park-user-role'] as const

/** 判断当前页面是否属于企业入驻端。 */
const isSettlementPage = () =>
  typeof window !== 'undefined' && window.location.pathname.startsWith('/settlement')

/** 只清理发出请求的会话；迟到的响应不能影响重新登录或另一个系统。 */
const handleUnauthorized = (tokenKey: string, token: string | null) => {
  if (!token || localStorage.getItem(tokenKey) !== token) return
  if (tokenKey !== 'park-token' && tokenKey !== 'settlement-token') return
  const settlement = tokenKey === 'settlement-token'
  if (settlement) {
    handleSettlementUnauthorized(token)
    return
  }
  PARK_AUTH_STORAGE_KEYS.forEach((key) => localStorage.removeItem(key))
  if (typeof window === 'undefined' || isSettlementPage() !== settlement) return
  const loginPath = settlement ? '/settlement/login' : '/park/login'
  if (window.location.pathname !== loginPath) window.location.replace(loginPath)
}

/** 当前显示的加载提示数量 */
let loadingCount = 0

/**
 * 显示加载提示
 * @param text - 提示文本，默认"加载中..."
 */
const showLoading = (text?: string) => {
  loadingCount++
  if (loadingCount === 1) {
    ElMessage({ message: text || '加载中...', type: 'info', duration: 0 })
  }
}

/**
 * 隐藏加载提示
 * 只有当所有请求都完成时才关闭提示
 */
const hideLoading = () => {
  loadingCount = Math.max(0, loadingCount - 1)
  if (loadingCount === 0) {
    ElMessage.closeAll()
  }
}

/** 发送 HTTP 请求并返回后端响应体。 */
export async function request<T>(
  path: string,
  options: RequestOptions = {}
): Promise<T> {
  const {
    baseUrl = resolveBaseUrl(),
    headers,
    showLoading: needLoading,
    loadingText,
    retry = 0,
    retryDelay = 1000,
    tokenKey = 'park-token',
    skipAuth = false,
    ...init
  } = options

  const token = skipAuth ? null : localStorage.getItem(tokenKey)

  if (needLoading) {
    showLoading(loadingText)
  }

  /** 按配置执行请求重试；401 错误不会重试。 */
  const attemptRequest = async (attempt: number): Promise<T> => {
    try {
      const response = await fetch(`${baseUrl}${path}`, {
        headers: {
          ...(init.body instanceof FormData ? {} : { 'Content-Type': 'application/json' }),
          ...(token ? { Authorization: `Bearer ${token}` } : {}),
          ...headers,
        },
        ...init,
      })

      if (!response.ok) {
        let message = `请求失败 (${response.status})`
        let code: string | undefined
        try {
          const result = await response.json() as Partial<ApiEnvelope<unknown>>
          if (typeof result.message === 'string' && result.message) {
            message = result.message
          }
          if (typeof result.code === 'string') {
            code = result.code
          }
        } catch {
          // 忽略无效的 JSON 响应体
        }
        // 401 未授权时清除认证信息并跳转登录页
        if (response.status === 401) {
          handleUnauthorized(tokenKey, token)
        } else if (response.status === 403 && tokenKey === 'settlement-token'
          && code === 'SETTLEMENT_ACCOUNT_DISABLED') {
          handleUnauthorized(tokenKey, token)
        }
        if (response.status === 403 && code === 'PASSWORD_CHANGE_REQUIRED' && token
          && localStorage.getItem(tokenKey) === token && typeof window !== 'undefined'
          && (tokenKey === 'park-token' || tokenKey === 'settlement-token')
          && isSettlementPage() === (tokenKey === 'settlement-token')) {
          const target = tokenKey === 'settlement-token' ? '/settlement/change-password' : '/park/change-password'
          if (window.location.pathname !== target) window.location.replace(target)
        }
        throw new ApiError(message, response.status)
      }

      return response.json() as Promise<T>
    } catch (error) {
      // 认证失败/限流不自动重试，避免客户端重复消耗配额。
      if (attempt < retry && !(error instanceof ApiError && (error.status === 401 || error.status === 403 || error.status === 429))) {
        await new Promise((resolve) => setTimeout(resolve, retryDelay * (attempt + 1)))
        return attemptRequest(attempt + 1)
      }
      throw error
    }
  }

  try {
    return await attemptRequest(0)
  } finally {
    if (needLoading) {
      hideLoading()
    }
  }
}

/** 发送数据请求，提取响应中的 data，并提示和抛出业务错误。 */
export async function requestData<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const result = await request<ApiEnvelope<T>>(path, options)

  if (!result.success) {
    ElMessage({ message: result.message || '请求失败', type: 'error', plain: true })
    throw new ApiError(result.message || 'Request failed')
  }

  return result.data
}

/** 下载受保护的二进制文件；令牌只放请求头，401沿用请求会话的失效保护。 */
export async function downloadParkFile(path: string, fileName: string): Promise<void> {
  const token = localStorage.getItem('park-token')
  const response = await fetch(`${resolveBaseUrl()}${path}`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  })
  if (response.status === 401) handleUnauthorized('park-token', token)
  if (!response.ok) throw new ApiError('文件下载失败，请刷新页面或重新登录后重试', response.status)
  const url = URL.createObjectURL(await response.blob())
  try {
    const link = document.createElement('a')
    link.href = url
    link.download = fileName
    link.click()
  } finally {
    setTimeout(() => URL.revokeObjectURL(url), 1000)
  }
}
