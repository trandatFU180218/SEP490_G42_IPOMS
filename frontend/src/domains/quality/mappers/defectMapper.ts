import type { PageResponse } from '@/types/api'
import type { DefectReportDetailResponse } from '@/types/quality'

/** Defect report as the BE sends it: develop (17/11) names the order stages `routeStageIds` in some builds. */
export type DefectReportDetailDto = Omit<DefectReportDetailResponse, 'orderStageIds'> & { orderStageIds?: number[] | null; routeStageIds?: number[] | null }

/** BE → FE: the stages of the order (rx_order_stage) are always `orderStageIds`. TODO(BE): one name, see be-missing § G mục 23 (j). */
export function toDefectReport(dto: DefectReportDetailDto): DefectReportDetailResponse {
  const { routeStageIds, orderStageIds, ...rest } = dto
  return { ...rest, orderStageIds: orderStageIds ?? routeStageIds ?? [] }
}

export function toDefectReportPage(page: PageResponse<DefectReportDetailDto>): PageResponse<DefectReportDetailResponse> {
  return { ...page, content: page.content.map(toDefectReport) }
}
