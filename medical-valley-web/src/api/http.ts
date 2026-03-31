import { ElMessage } from 'element-plus'

export class ApiError extends Error {
  status: number

  constructor(message: string, status = 500) {
    super(message)
    this.name = 'ApiError'
    this.status = status
  }
}

export interface RequestOptions extends RequestInit {
  baseUrl?: string
  showLoading?: boolean
  loadingText?: string
}

export interface ApiEnvelope<T> {
  success: boolean
  message: string
  data: T
}

const resolveBaseUrl = () => import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'
const AUTH_STORAGE_KEYS = ['park-token', 'park-user-name', 'park-user-role'] as const

const clearAuthStorage = () => {
  AUTH_STORAGE_KEYS.forEach((key) => localStorage.removeItem(key))
}

const redirectToLogin = () => {
  if (typeof window === 'undefined') {
    return
  }
  if (window.location.pathname === '/park/login') {
    return
  }
  window.location.replace('/park/login')
}

let loadingCount = 0
const showLoading = (text?: string) => {
  loadingCount++
  if (loadingCount === 1) {
    ElMessage({ message: text || '加载中...', type: 'info', duration: 0 })
  }
}

const hideLoading = () => {
  loadingCount = Math.max(0, loadingCount - 1)
  if (loadingCount === 0) {
    ElMessage.closeAll()
  }
}

export async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const token = localStorage.getItem('park-token')
  const { baseUrl = resolveBaseUrl(), headers, showLoading: needLoading, loadingText, ...init } = options

  if (needLoading) {
    showLoading(loadingText)
  }

  try {
    const response = await fetch(`${baseUrl}${path}`, {
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...headers,
      },
      ...init,
    })

    if (!response.ok) {
      let message = `请求失败 (${response.status})`
      try {
        const result = await response.json() as Partial<ApiEnvelope<unknown>>
        if (typeof result.message === 'string' && result.message) {
          message = result.message
        }
      } catch {
        // ignore invalid json body
      }
      if (response.status === 401) {
        clearAuthStorage()
        redirectToLogin()
      }
      throw new ApiError(message, response.status)
    }

    return response.json() as Promise<T>
  } finally {
    if (needLoading) {
      hideLoading()
    }
  }
}

export async function requestData<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const result = await request<ApiEnvelope<T>>(path, options)

  if (!result.success) {
    ElMessage({ message: result.message || '请求失败', type: 'error', plain: true })
    throw new ApiError(result.message || 'Request failed')
  }

  return result.data
}
