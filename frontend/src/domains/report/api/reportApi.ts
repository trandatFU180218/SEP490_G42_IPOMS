// TODO(BE-V11): statistics are aggregate queries (no table in DB V11); endpoints beyond /reports/worker-statistics are listed for approval in Đợt 2 (gap B22).
import { apiClient, http } from '@/services/apiClient'
import { fileNameOf } from '@/utils/download'
import type { PageResponse } from '@/types/api'
import type {
  ProductionSourceFilter, ProductionSourceRow, ProductionStatisticsExportFilter, ProductionStatisticsFilter, ProductionStatisticsResponse, WorkerStatisticsFilter, WorkerStatisticsResponse,
} from '@/types/report'

/** Report endpoints (FE only, see docs/api-catalog.md). Sample data: services/mock/mockProduction.ts. */
export const reportApi = {
  // GET /api/v1/reports/worker-statistics | KHỚP BE | UC-LL-11, UC-LL-09
  /** UC-LL-11: output, NG, attributed defects, cycle time and fast flags per worker and per stage, aggregated by the server. */
  /**
   * TODO(BE-BUSINESS) (develop 634b9c8): output / okQty count stage executions, not lenses; no role check (Accountant also
   * reads attributed defects, meant for Lab Leader / Director only).
   */
  getWorkerStatistics: (filter: WorkerStatisticsFilter) =>
    http.get<WorkerStatisticsResponse>('/reports/worker-statistics', { params: filter }),
  // GET /api/v1/reports/production-statistics | KHỚP BE | AC-13 bản 15 (UC-AC-14 cũ), GBR-AC-12
  /** Output, Remake, first-pass QC yield, time against standard and fast scans per employee × main stage, period + comparison. */
  getProductionStatistics: (filter: ProductionStatisticsFilter) =>
    http.get<ProductionStatisticsResponse>('/reports/production-statistics', { params: filter }),
  // GET /api/v1/reports/production-statistics/sources | KHỚP BE | AC-13 step 6.1
  /** Stage records behind one figure (JOB, order, stage, employee, start / finish, quantity, QC result). */
  getProductionSources: (filter: ProductionSourceFilter) =>
    http.get<PageResponse<ProductionSourceRow>>('/reports/production-statistics/sources', { params: filter }),
  // GET /api/v1/reports/production-statistics/export | KHỚP BE (PRODUCTION_REPORT_EXPORT; ≤ 50 000 dòng nguồn; periodType, comparisonType chỉ ghi vào metadata) | UC-AC-12, GBR-AC-12
  /** UC-AC-12: the statistics being viewed (same filter) as .xlsx; a file, not the JSON envelope. 422 EXPORT_NO_DATA / EXPORT_LIMIT_EXCEEDED, 500 EXPORT_FILE_CREATION_FAILED. */
  exportProductionStatistics: async (filter: ProductionStatisticsExportFilter) => {
    const response = await apiClient.get<Blob>('/reports/production-statistics/export', { params: filter, responseType: 'blob' })
    return { blob: response.data, fileName: fileNameOf(response.headers['content-disposition'], 'IPOMS_ProductionStatistics.xlsx') }
  },
}
