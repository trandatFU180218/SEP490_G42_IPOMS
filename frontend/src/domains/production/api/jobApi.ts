import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { BatchCompleteRequest, BatchStartRequest, CompleteJobRequest, JobFilter, JobResponse } from '@/types/production'

const JOBS = '/jobs'

/** Worker station endpoints (FE only, see docs/api-catalog.md). Sample data: services/mock/mockProduction.ts (npm run dev:mock). */
export const jobApi = {
  getJobs: ({ ids, statusCodes, ...filter }: JobFilter) =>
    http.get<PageResponse<JobResponse>>(JOBS, { params: { ...filter, ids: ids?.join(','), statusCodes: statusCodes?.join(',') } }),
  start: (jobId: number) => http.post<JobResponse>(`${JOBS}/${jobId}/start`),
  complete: (jobId: number, body: CompleteJobRequest) => http.post<JobResponse, CompleteJobRequest>(`${JOBS}/${jobId}/complete`, body),
  batchStart: (body: BatchStartRequest) => http.post<JobResponse[], BatchStartRequest>(`${JOBS}/batch-start`, body),
  batchComplete: (body: BatchCompleteRequest) => http.post<JobResponse[], BatchCompleteRequest>(`${JOBS}/batch-complete`, body),
}
