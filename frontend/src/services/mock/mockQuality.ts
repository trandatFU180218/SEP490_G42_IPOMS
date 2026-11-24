import database from '@/data/mock-data.json'
import type { EmployeeLookupResponse } from '@/types/account'
import type { DefectCodeResponse } from '@/types/quality'

/**
 * Read-only catalogs for the defect report form (`npm run dev:mock`). Defect reports themselves change JOB state,
 * so POST /jobs/{id}/defect-reports lives in mockProduction.ts.
 */
export function mockQuality(method: string | undefined, path: string, params: URLSearchParams): unknown {
  if (method !== 'GET') return undefined
  if (path === '/catalog/defect-codes') return database.quality.defectCodes satisfies DefectCodeResponse[]
  if (path === '/employees/lookup' && params.get('department') === 'PRODUCTION') {
    return database.accounts
      .filter(account => account.status === 'ACTIVE' && account.employeeId !== null && account.roles.includes('WORKER'))
      .map((account): EmployeeLookupResponse => ({ id: account.employeeId as number, employeeCode: account.employeeCode ?? '', fullName: account.fullName, role: null }))
  }
  return undefined
}
