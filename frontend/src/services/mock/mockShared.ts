import type { PageResponse } from '@/types/api'
import { addFactoryDays, factoryToday } from '@/constants/dateRules'

/** Sample DATETIME `days` factory days ago at `hour`:00, Vietnam time without zone (as the backend sends it). */
export const factoryDaysAgo = (days: number, hour = 9) => `${addFactoryDays(factoryToday(), -days)}T${String(hour).padStart(2, '0')}:00:00`

/** Helpers shared by the dev mock handlers (mockProduction.ts, mockWarranty.ts). */

export class MockApiError extends Error {
  readonly status: number
  readonly code: string
  readonly errors: { field: string; message: string }[]
  constructor(status: number, code: string, message: string, errors: { field: string; message: string }[] = []) {
    super(message)
    this.status = status
    this.code = code
    this.errors = errors
  }
}

export interface MockActor {
  name: string; employeeId: number | null; roles: readonly string[]
  /** Data scope of a dealer account (CLAUDE.md "Phạm vi dữ liệu"): Head Office has dealerId only, a Branch also branchId. */
  dealerId?: number | null; branchId?: number | null
}

export function requireRole(actor: MockActor, ...roles: string[]) {
  if (!roles.some(role => actor.roles.includes(role))) throw new MockApiError(403, 'FORBIDDEN', 'This action is not available for the current role.')
}

export function page<T>(rows: T[], params: URLSearchParams): PageResponse<T> {
  const number = Number(params.get('page') ?? 0)
  const size = Math.max(1, Number(params.get('size') ?? 20))
  const totalPages = Math.max(1, Math.ceil(rows.length / size))
  return { content: rows.slice(number * size, number * size + size), page: number, size, totalElements: rows.length, totalPages, last: number >= totalPages - 1 }
}

/** Technical limit row of data/mock-data.json (names, Zenoptic sample); the API answers TechnicalLimitResponse with ids. */
export interface SeedTechnicalLimit { lensTypeName: string; refractiveIndex: number; sphMin: number; sphMax: number; cylMin: number; cylMax: number; mcomp: number; mcompMode?: 'SIGNED_MIN' }
