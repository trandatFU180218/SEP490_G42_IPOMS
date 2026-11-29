import type { JobDetailResponse } from '@/types/production'

/** GET /jobs/{id} as the BE sends it: older builds name the order stages `routeStageIds` (develop 17/11). */
export type JobDetailDto = Omit<JobDetailResponse, 'orderStageIds'> & { orderStageIds?: number[] | null; routeStageIds?: number[] | null }

const rightFirst = <T>(rows: readonly T[], side: (row: T) => string) => [...rows].sort((a, b) => Number(side(b) === 'R') - Number(side(a) === 'R'))

/**
 * BE → FE: the stages of the order (rx_order_stage) are always `orderStageIds`. TODO(BE): one name, see be-missing § G mục 23.
 * GBR-CM-01: R always above L; GET /jobs/{id} sends the eyes and the prescription unsorted.
 */
export function toJobDetail(dto: JobDetailDto): JobDetailResponse {
  const { routeStageIds, orderStageIds, ...rest } = dto
  return {
    ...rest,
    eyes: rightFirst(rest.eyes, eye => eye),
    prescription: rightFirst(rest.prescription, row => row.eye),
    lenses: rest.lenses && rightFirst(rest.lenses, lens => lens.eye),
    orderStageIds: orderStageIds ?? routeStageIds ?? [],
  }
}
