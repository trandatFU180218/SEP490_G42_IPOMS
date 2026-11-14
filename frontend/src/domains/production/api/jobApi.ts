import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { BatchCompleteRequest, BatchStartRequest, CompleteJobRequest, JobDetailResponse, JobFilter, JobResponse } from '@/types/production'

const JOBS = '/jobs'

/** JOB endpoints for the worker and QC stations and the item detail (FE only, see docs/api-catalog.md). Sample data: services/mock/mockProduction.ts. */
export const jobApi = {
  getJobs: ({ ids, displayStatuses, ...filter }: JobFilter) =>
    http.get<PageResponse<JobResponse>>(JOBS, { params: { ...filter, ids: ids?.join(','), displayStatuses: displayStatuses?.join(',') } }),
  /** UC-LL-07 / UC-QC-03: one JOB with prescription, blank, route and remake links. */
  getJob: (jobId: number) => http.get<JobDetailResponse>(`${JOBS}/${jobId}`),
  start: (jobId: number) => http.post<JobResponse>(`${JOBS}/${jobId}/start`),
  complete: (jobId: number, body: CompleteJobRequest) => http.post<JobResponse, CompleteJobRequest>(`${JOBS}/${jobId}/complete`, body),
  batchStart: (body: BatchStartRequest) => http.post<JobResponse[], BatchStartRequest>(`${JOBS}/batch-start`, body),
  batchComplete: (body: BatchCompleteRequest) => http.post<JobResponse[], BatchCompleteRequest>(`${JOBS}/batch-complete`, body),
  /** UC-QC-01: QC1 Pass → next stage; QC2 Pass → packing step of stage 5. The server sets the JOB state. */
  qcPass: (jobId: number) => http.post<JobResponse>(`${JOBS}/${jobId}/qc-pass`),
}
