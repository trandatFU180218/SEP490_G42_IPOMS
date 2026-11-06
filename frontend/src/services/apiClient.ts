import axios, { type AxiosError, type AxiosRequestConfig } from 'axios'
import { API_BASE_URL, API_TIMEOUT_MS, IS_MOCK_MODE } from '@/constants/config'
import type { ApiResponse, ErrorResponse, FieldViolation } from '@/types/api'
import { tokenStorage } from './tokenStorage'

/** Fired when the backend rejects the stored token; AuthProvider listens and logs the user out. */
export const AUTH_EXPIRED_EVENT = 'ipoms:auth-expired'

/** Normalized error thrown by every API call. */
export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly fieldErrors: FieldViolation[]

  constructor(message: string, status: number, code: string, fieldErrors: FieldViolation[] = []) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.fieldErrors = fieldErrors
  }
}

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: API_TIMEOUT_MS,
  headers: { 'Content-Type': 'application/json' },
  ...(import.meta.env.DEV && IS_MOCK_MODE ? { adapter: async config => (await import('./mock/mockAdapter')).mockAdapter(config) } : {}),
})

apiClient.interceptors.request.use((config) => {
  const token = tokenStorage.getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

apiClient.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ErrorResponse>) => {
    if (error instanceof ApiError) return Promise.reject(error)
    const authorization = error.config?.headers?.get('Authorization')
    if (error.response?.status === 401 && typeof authorization === 'string' && authorization.startsWith('Bearer ')) {
      // Preserve request identity: a late 401 from an old session must not expire a newer login.
      window.dispatchEvent(new CustomEvent(AUTH_EXPIRED_EVENT, { detail: { token: authorization.slice(7) } }))
    }
    return Promise.reject(toApiError(error))
  },
)

function toApiError(error: AxiosError<ErrorResponse>): ApiError {
  const body = error.response?.data
  if (body?.code) {
    return new ApiError(body.message, body.status, body.code, body.errors)
  }
  if (error.response) {
    return new ApiError(error.message, error.response.status, 'HTTP_ERROR')
  }
  return new ApiError('Không thể kết nối tới máy chủ. Vui lòng thử lại.', 0, 'NETWORK_ERROR')
}

/** Thin helpers that unwrap ApiResponse<T> so feature code works with T directly. */
export const http = {
  async get<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
    const res = await apiClient.get<ApiResponse<T>>(url, config)
    return res.data.data
  },
  async post<T, B = unknown>(url: string, body?: B, config?: AxiosRequestConfig): Promise<T> {
    const res = await apiClient.post<ApiResponse<T>>(url, body, config)
    return res.data.data
  },
  async put<T, B = unknown>(url: string, body?: B, config?: AxiosRequestConfig): Promise<T> {
    const res = await apiClient.put<ApiResponse<T>>(url, body, config)
    return res.data.data
  },
  async patch<T, B = unknown>(url: string, body?: B, config?: AxiosRequestConfig): Promise<T> {
    const res = await apiClient.patch<ApiResponse<T>>(url, body, config)
    return res.data.data
  },
  async delete<T = void>(url: string, config?: AxiosRequestConfig): Promise<T> {
    const res = await apiClient.delete<ApiResponse<T>>(url, config)
    return res.data.data
  },
}
