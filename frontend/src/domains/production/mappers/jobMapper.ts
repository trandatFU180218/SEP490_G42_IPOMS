import type { JobDetailResponse } from '@/types/production'

/** GET /jobs/{id} as the BE sends it: older builds name the order stages `routeStageIds` (develop 17/11). */
export type JobDetailDto = Omit<JobDetailResponse, 'orderStageIds'> & { orderStageIds?: number[] | null; routeStageIds?: number[] | null }

/** BE → FE: the stages of the order (rx_order_stage) are always `orderStageIds`. TODO(BE): one name, see be-missing § G mục 23. */
export function toJobDetail(dto: JobDetailDto): JobDetailResponse {
  const { routeStageIds, orderStageIds, ...rest } = dto
  return { ...rest, orderStageIds: orderStageIds ?? routeStageIds ?? [] }
}
