import type { EmployeeFilter, EmployeeResponse, EmployeeStatus, SaveEmployeeRequest } from '@/types/account'
import type { PageResponse } from '@/types/api'

/** EmployeeController includes the account summary for employee managers. */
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
  linkedUser: EmployeeResponse['linkedUser']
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

export function toEmployee(row: EmployeeDto): EmployeeResponse {
  return { ...row, status: row.status as EmployeeStatus }
}

export function toEmployeePage(page: PageResponse<EmployeeDto>): PageResponse<EmployeeResponse> {
  return { ...page, content: page.content.map(toEmployee) }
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
