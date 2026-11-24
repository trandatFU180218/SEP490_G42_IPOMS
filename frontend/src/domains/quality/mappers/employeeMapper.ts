import type { EmployeeLookupResponse } from '@/types/account'
import type { ProductionEmployeeResponse } from '@/types/quality'

/** Picker of the person responsible for a defect (UC-WK-03 / UC-QC-02): active production employees from GET /employees/lookup?department=PRODUCTION. */
export const toProductionEmployees = (rows: EmployeeLookupResponse[]): ProductionEmployeeResponse[] =>
  rows.map(row => ({ id: row.id, code: row.employeeCode, name: row.fullName }))
