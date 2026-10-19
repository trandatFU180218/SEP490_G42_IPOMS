/** Mirrors vn.ipoms.dto.ApiResponse on the backend. */
export interface ApiResponse<T> {
  success: boolean
  message?: string
  data: T
  timestamp: string
}

/** Mirrors vn.ipoms.dto.PageResponse; page is 0-based. */
export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  last: boolean
}

export interface FieldViolation {
  field: string
  message: string
}

/** Mirrors vn.ipoms.exception.ErrorResponse. */
export interface ErrorResponse {
  success: false
  timestamp: string
  status: number
  code: string
  message: string
  path: string
  errors?: FieldViolation[]
}

export interface PageParams {
  page?: number
  size?: number
  /** e.g. "createdAt,desc" */
  sort?: string
}
