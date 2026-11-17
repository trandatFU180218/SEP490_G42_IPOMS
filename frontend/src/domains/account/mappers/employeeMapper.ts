import type { EmployeeFilter, EmployeeResponse, EmployeeStatus } from '@/types/account'
import type { PageResponse } from '@/types/api'

/** EmployeeResponse of the BE (develop 634b9c8, CatalogMasterController): no linked account. */
export interface EmployeeDto {
  id: number
  employeeCode: string
  salesCode: string | null
  fullName: string
  phone: string | null
  department: string
  position: string | null
  status: string
  version: number
}

/** Query params the BE reads: department, status (page / size are read but every row comes back in one page). */
export interface EmployeeQueryDto {
  department?: string
  status?: string
  size: number
}

/**
 * TODO(BE): the BE has no role / keyword / position filter and no real paging (it returns every employee). The role filter
 * only has a BE equivalent for SALES (department SALES); keyword, position and paging are applied by toEmployeePage.
 */
export const toEmployeeQuery = (filter: EmployeeFilter): EmployeeQueryDto => ({
  department: filter.department ?? (filter.role === 'SALES' ? 'SALES' : undefined),
  status: filter.status,
  size: 1000,
})

const includes = (value: string | null | undefined, keyword: string) => (value ?? '').toLowerCase().includes(keyword)

/** BE rows → the page the screens expect; linkedUser is null until the BE sends it (BE THIẾU FIELD). */
export function toEmployeePage(rows: EmployeeDto[], filter: EmployeeFilter): PageResponse<EmployeeResponse> {
  const keyword = filter.keyword?.trim().toLowerCase() ?? ''
  const matched = rows
    .filter(row => !keyword || includes(row.employeeCode, keyword) || includes(row.fullName, keyword) || includes(row.phone, keyword))
    .filter(row => !filter.position || row.position === filter.position)
  const page = filter.page ?? 0
  const size = filter.size ?? 20
  const totalPages = Math.ceil(matched.length / size)
  return {
    content: matched.slice(page * size, (page + 1) * size).map(row => ({ ...row, status: row.status as EmployeeStatus, linkedUser: null })),
    page,
    size,
    totalElements: matched.length,
    totalPages,
    last: page >= totalPages - 1,
  }
}
