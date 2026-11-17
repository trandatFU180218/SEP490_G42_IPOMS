import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { BatchCompleteRequest, BatchStartRequest, CompleteJobRequest, JobDetailResponse, JobFilter, JobResponse } from '@/types/production'

const JOBS = '/jobs'

/** JOB endpoints for the worker and QC stations and the item detail (FE only, see docs/api-catalog.md). Sample data: services/mock/mockProduction.ts. */
export const jobApi = {
  // GET /api/v1/jobs | BE-MISSING | UC-LL-07, UC-QC-03, UC-WK-02 (theo resource)
  getJobs: ({ ids, displayStatuses, ...filter }: JobFilter) =>
    http.get<PageResponse<JobResponse>>(JOBS, { params: { ...filter, ids: ids?.join(','), displayStatuses: displayStatuses?.join(',') } }),
  // GET /api/v1/jobs/{jobId} | BE-MISSING | UC-LL-07, UC-QC-03
  /** UC-LL-07 / UC-QC-03: one JOB with prescription, blank, route and remake links. */
  getJob: (jobId: number) => http.get<JobDetailResponse>(`${JOBS}/${jobId}`),
  // POST /api/v1/jobs/{jobId}/start | BE-MISSING | UC-WK-02
  start: (jobId: number) => http.post<JobResponse>(`${JOBS}/${jobId}/start`),
  // POST /api/v1/jobs/{jobId}/complete | BE-MISSING | UC-LL-07, UC-QC-03, UC-WK-02 (theo resource)
  /** UC-WK-02: no body, the server counts NG from the worker's defect reports (chốt 17/11). Only the worker who started it. */
  complete: (jobId: number) => http.post<JobResponse, CompleteJobRequest>(`${JOBS}/${jobId}/complete`, {}),
  // POST /api/v1/jobs/batch-start | BE-MISSING | GBR-WK-01, coating_batch, production_stage.is_batch
  batchStart: (body: BatchStartRequest) => http.post<JobResponse[], BatchStartRequest>(`${JOBS}/batch-start`, body),
  // POST /api/v1/jobs/batch-complete | BE-MISSING | GBR-WK-01, coating_batch, production_stage.is_batch
  batchComplete: (body: BatchCompleteRequest) => http.post<JobResponse[], BatchCompleteRequest>(`${JOBS}/batch-complete`, body),
  // POST /api/v1/jobs/{jobId}/qc-pass | BE-MISSING | UC-QC-01
  /** UC-QC-01: QC1 Pass → next stage; QC2 Pass → packing step of stage 5. The server sets the JOB state. */
  qcPass: (jobId: number) => http.post<JobResponse>(`${JOBS}/${jobId}/qc-pass`),
}
