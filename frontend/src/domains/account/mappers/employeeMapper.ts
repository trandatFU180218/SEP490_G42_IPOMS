import type { EmployeeFilter, EmployeeResponse, EmployeeStatus, SaveEmployeeRequest } from '@/types/account'
import type { PageResponse } from '@/types/api'
import type { UserDto } from './accountMapper'

/** EmployeeResponse of the BE (develop 3abe8a3, EmployeeController): no linked account. */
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

/** EmployeeFilter of the BE: keyword, department, position, status, role (role code or base role code); real paging. */
export const toEmployeeQuery = (filter: EmployeeFilter) => ({
  keyword: filter.keyword?.trim() || undefined,
  department: filter.department,
  position: filter.position,
  status: filter.status,
  role: filter.role,
  page: filter.page,
  size: filter.size,
})

/**
 * linkedUser: BE THIẾU FIELD; filled from GET /users (employeeId of each account) when the caller may read accounts
 * (System Admin), null otherwise (Accountant reading the Sales list).
 */
export function toEmployeePage(page: PageResponse<EmployeeDto>, users: UserDto[] | null): PageResponse<EmployeeResponse> {
  const byEmployee = new Map((users ?? []).filter(user => user.employeeId != null).map(user => [user.employeeId as number, user]))
  return {
    ...page,
    content: page.content.map(row => {
      const user = byEmployee.get(row.id)
      return { ...row, status: row.status as EmployeeStatus, linkedUser: user ? { id: user.id, username: user.username, status: user.status } : null }
    }),
  }
}

/** SaveEmployeeRequest of the BE: employeeCode is required on update too (it is read-only on the screen). */
export const toSaveEmployeeBody = (body: SaveEmployeeRequest, employeeCode: string) => ({
  employeeCode,
  salesCode: body.salesCode || null,
  fullName: body.fullName,
  phone: body.phone,
  department: body.department,
  position: body.position || null,
  status: body.status,
  ...(body.version !== undefined && { version: body.version }),
})
