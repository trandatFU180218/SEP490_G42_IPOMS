// TODO(BE-V11): statistics are aggregate queries (no table in DB V11); endpoints beyond /reports/worker-statistics are listed for approval in Đợt 2 (gap B22).
import { http } from '@/services/apiClient'
import type { WorkerStatisticsFilter, WorkerStatisticsResponse } from '@/types/report'

/** Report endpoints (FE only, see docs/api-catalog.md). Sample data: services/mock/mockProduction.ts. */
export const reportApi = {
  // GET /api/v1/reports/worker-statistics | BE-MISSING | UC-LL-11, UC-LL-09
  /** UC-LL-11: output, NG, attributed defects, cycle time and fast flags per worker and per stage, aggregated by the server. */
  getWorkerStatistics: (filter: WorkerStatisticsFilter) =>
    http.get<WorkerStatisticsResponse>('/reports/worker-statistics', { params: filter }),
}
