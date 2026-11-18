import type { EmployeeFilter, EmployeeResponse } from '@/types/account'
import type { PageResponse } from '@/types/api'
import type { ProductionEmployeeResponse } from '@/types/quality'

/** Picker of the person responsible for a defect (UC-WK-03 / UC-QC): active production employees from GET /employees. */
export const PRODUCTION_EMPLOYEES: EmployeeFilter = { department: 'PRODUCTION', status: 'ACTIVE', page: 0, size: 200 }

export const toProductionEmployees = (page: PageResponse<EmployeeResponse>): ProductionEmployeeResponse[] =>
  page.content.map(row => ({ id: row.id, code: row.employeeCode, name: row.fullName }))
