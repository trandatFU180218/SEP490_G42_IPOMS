import axios, { type AxiosError, type AxiosRequestConfig } from 'axios'
import { API_BASE_URL, API_TIMEOUT_MS, IS_MOCK_MODE, MOCKED_DOMAINS } from '@/constants/config'
import type { ApiResponse, ErrorResponse, FieldViolation } from '@/types/api'
import { isBeMissingPath, mockDomainOf } from './mockDomains'
import { tokenStorage } from './tokenStorage'

/** Fired when the backend rejects the stored token; AuthProvider listens and logs the user out. */
export const AUTH_EXPIRED_EVENT = 'ipoms:auth-expired'

/**
 * Normalized error thrown by every API call: backend ErrorResponse (status, code = ErrorCode name, message, errors[]).
 * Screens show it through useApiErrorMessage (one message) and useFieldErrors / fieldError (400 VALIDATION_FAILED and
 * 409 DUPLICATE_RESOURCE: the message under the right form field). docs/api-wiring-guide.md § Lỗi.
 */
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

  /** Server message of one form field (Bean Validation path, e.g. "email" or "items[0].lensId"), or undefined. */
  fieldError(field: string): string | undefined {
    return this.fieldErrors.find(error => error.field === field)?.message
  }
}

/** Message used when the code has no translation of its own (common:errors.<key>). */
const STATUS_FALLBACK: Record<number, string> = {
  400: 'VALIDATION_FAILED', 401: 'UNAUTHORIZED', 403: 'FORBIDDEN', 404: 'RESOURCE_NOT_FOUND', 409: 'STALE_DATA', 422: 'VALIDATION_FAILED', 500: 'INTERNAL_ERROR',
}

/**
 * i18n keys to try for an API error, in order: the code itself (ErrorCode name or a business code), then by HTTP status
 * (401 session, 403 forbidden, 404 not found / out of scope, 409 data changed: OPTIMISTIC_LOCK and every 409 without
 * its own message, 5xx server error). The caller falls back to the server message when no key is translated.
 */
export function apiErrorKeys(error: { code?: string; status?: number }): string[] {
  const keys = error.code ? [`errors.${error.code}`] : []
  const byStatus = error.status !== undefined ? STATUS_FALLBACK[error.status] ?? (error.status >= 500 ? 'INTERNAL_ERROR' : undefined) : undefined
  if (byStatus) keys.push(`errors.${byStatus}`)
  return keys
}

export const apiClient = axios.create({
  baseURL: API_BASE_URL,
  timeout: API_TIMEOUT_MS,
  headers: { 'Content-Type': 'application/json' },
  // Development only: requests of a mocked domain go to the browser mock, the others to the backend (services/mockDomains.ts).
  // Paths the backend has not built yet (BE_MISSING) stay on the mock even when their domain calls the backend.
  ...(import.meta.env.DEV ? {
    adapter: async config => {
      const path = axios.getUri({ ...config, baseURL: undefined })
      const domain = mockDomainOf(path)
      if (isBeMissingPath(path, config.method)) return (await import('./mock/mockAdapter')).mockAdapter(config)
      // A path missing from the table stays on the mock in full mock mode (never a surprise call to a backend).
      if (domain ? MOCKED_DOMAINS.has(domain) : IS_MOCK_MODE) return (await import('./mock/mockAdapter')).mockAdapter(config)
      return axios.getAdapter(axios.defaults.adapter)(config)
    },
  } : {}),
})

apiClient.interceptors.request.use((config) => {
  const token = tokenStorage.getToken()
  if (token && !config.url?.endsWith('/auth/refresh')) {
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
    return errorBodyOf(error.response?.data).then(body => Promise.reject(toApiError(error, body)))
  },
)

/**
 * ErrorResponse of a failed request. A file download (responseType 'blob', e.g. an Excel export) receives the JSON
 * error as a Blob: read it so the screen shows the message of its ErrorCode (MSG-AC-30 / 31 / 32) and not a generic one.
 */
export async function errorBodyOf(data: unknown): Promise<ErrorResponse | undefined> {
  if (typeof Blob !== 'undefined' && data instanceof Blob) {
    try {
      const parsed: unknown = JSON.parse(await data.text())
      return parsed && typeof parsed === 'object' ? parsed as ErrorResponse : undefined
    } catch {
      return undefined
    }
  }
  return (data ?? undefined) as ErrorResponse | undefined
}

function toApiError(error: AxiosError<ErrorResponse>, body: ErrorResponse | undefined): ApiError {
  if (body?.code) {
    return new ApiError(body.message, body.status, body.code, body.errors)
  }
  if (error.response) {
    return new ApiError(error.message, error.response.status, 'HTTP_ERROR')
  }
  return new ApiError('Không thể kết nối tới máy chủ. Vui lòng thử lại.', 0, 'NETWORK_ERROR')
}

/**
 * Some BE lists return Spring's Page as is (develop 4ace2cb: /jobs, /lab-orders, /packing-orders, /defect-reports,
 * /process-logs): page index in `number`, no `page`. Give it the `page` of PageResponse; any other body is unchanged.
 * TODO(BE): one page DTO (PageResponse) for every list.
 */
function withPageIndex<T>(data: T): T {
  if (data && typeof data === 'object' && Array.isArray((data as { content?: unknown }).content)) {
    const page = data as { page?: number; number?: number }
    if (page.page === undefined && typeof page.number === 'number') return { ...data, page: page.number }
  }
  return data
}

/** Thin helpers that unwrap ApiResponse<T> so feature code works with T directly. */
export const http = {
  async get<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
    const res = await apiClient.get<ApiResponse<T>>(url, config)
    return withPageIndex(res.data.data)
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
