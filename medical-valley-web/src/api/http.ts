/**
 * HTTP 请求模块
 * 封装 fetch API，提供统一的请求处理、错误处理和重试机制
 */
import { ElMessage } from 'element-plus'

/**
 * API 错误类
 * 用于表示接口返回的错误
 */
export class ApiError extends Error {
  status: number  // HTTP 状态码

  constructor(message: string, status = 500) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

/**
 * 请求配置选项
 */
export interface RequestOptions extends RequestInit {
  baseUrl?: string      // 自定义基础 URL
  showLoading?: boolean  // 是否显示加载提示
  loadingText?: string   // 加载提示文本
  retry?: number         // 请求失败重试次数
  retryDelay?: number    // 重试延迟（毫秒）
  tokenKey?: string      // 认证令牌存储键名，默认 'park-token'，企业端传 'settlement-token'
}

/**
 * API 响应封装结构
 */
export interface ApiEnvelope<T> {
  success: boolean      // 请求是否成功
  message: string       // 响应消息
  data: T               // 响应数据
}

/**
 * 获取 API 基础 URL
 * 优先使用环境变量配置，否则使用默认值
 */
const resolveBaseUrl = () => import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'

/** 园区管理端认证相关存储键名列表 */
const PARK_AUTH_STORAGE_KEYS = ['park-token', 'park-user-name', 'park-user-role'] as const

/** 企业入驻端认证相关存储键名列表 */
const SETTLEMENT_AUTH_STORAGE_KEYS = [
  'settlement-token',
  'settlement-user-name',
  'settlement-user-company',
  'settlement-user',
] as const

/**
 * 判断当前页面是否属于企业入驻端
 */
const isSettlementPage = () =>
  typeof window !== 'undefined' && window.location.pathname.startsWith('/settlement')

/**
 * 清除认证相关的 localStorage 数据
 * 按当前页面所属系统清除对应的会话
 */
const clearAuthStorage = () => {
  const keys = isSettlementPage() ? SETTLEMENT_AUTH_STORAGE_KEYS : PARK_AUTH_STORAGE_KEYS
  keys.forEach((key) => localStorage.removeItem(key))
}

/**
 * 跳转到登录页
 * 按当前页面所属系统跳转对应登录页；已在登录页则不跳转
 */
const redirectToLogin = () => {
  if (typeof window === 'undefined') {
    return
  }
  const loginPath = isSettlementPage() ? '/settlement/login' : '/park/login'
  if (window.location.pathname === loginPath) {
    return
  }
  window.location.replace(loginPath)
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

/**
 * 发送 HTTP 请求
 * @param path - 请求路径
 * @param options - 请求配置选项
 * @returns Promise<T> 响应数据
 */
export async function request<T>(
  path: string,
  options: RequestOptions = {}
): Promise<T> {
  // 解构请求配置
  const {
    baseUrl = resolveBaseUrl(),
    headers,
    showLoading: needLoading,
    loadingText,
    retry = 0,
    retryDelay = 1000,
    tokenKey = 'park-token',
    ...init
  } = options

  // 从 localStorage 获取认证令牌
  const token = localStorage.getItem(tokenKey)

  // 需要显示加载提示时调用
  if (needLoading) {
    showLoading(loadingText)
  }

  /**
   * 执行请求的核心逻辑（包含重试机制）
   * @param attempt - 当前尝试次数
   */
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

      // 检查响应状态
      if (!response.ok) {
        let message = `请求失败 (${response.status})`
        try {
          // 尝试从响应体中提取错误消息
          const result = await response.json() as Partial<ApiEnvelope<unknown>>
          if (typeof result.message === 'string' && result.message) {
            message = result.message
          }
        } catch {
          // 忽略无效的 JSON 响应体
        }
        // 401 未授权时清除认证信息并跳转登录页
        if (response.status === 401) {
          clearAuthStorage()
          redirectToLogin()
        }
        throw new ApiError(message, response.status)
      }

      return response.json() as Promise<T>
    } catch (error) {
      // 重试机制：非 401 错误且还有重试次数时进行重试
      if (attempt < retry && !(error instanceof ApiError && error.status === 401)) {
        await new Promise((resolve) => setTimeout(resolve, retryDelay * (attempt + 1)))
        return attemptRequest(attempt + 1)
      }
      throw error
    }
  }

  try {
    // 执行请求
    return await attemptRequest(0)
  } finally {
    // 请求完成后隐藏加载提示
    if (needLoading) {
      hideLoading()
    }
  }
}

/**
 * 发送数据请求（带业务错误处理）
 * 自动从 ApiEnvelope 中提取 data 字段，并对非 success 请求进行错误提示
 * @param path - 请求路径
 * @param options - 请求配置选项
 * @returns Promise<T> 响应数据
 */
export async function requestData<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const result = await request<ApiEnvelope<T>>(path, options)

  // 检查业务响应是否成功
  if (!result.success) {
    ElMessage({ message: result.message || '请求失败', type: 'error', plain: true })
    throw new ApiError(result.message || 'Request failed')
  }

  return result.data
}
