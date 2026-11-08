import { http } from '@/services/apiClient'
import type { WorkerStatisticsFilter, WorkerStatisticsResponse } from '@/types/report'

/** Report endpoints (FE only, see docs/api-catalog.md). Sample data: services/mock/mockProduction.ts. */
export const reportApi = {
  /** UC-LL-11: output, NG, attributed defects, cycle time and fast flags per worker and per stage, aggregated by the server. */
  getWorkerStatistics: (filter: WorkerStatisticsFilter) =>
    http.get<WorkerStatisticsResponse>('/reports/worker-statistics', { params: filter }),
}
