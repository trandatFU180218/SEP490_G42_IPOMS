import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { BatchCompleteRequest, BatchStartRequest, JobFilter, JobResponse } from '@/types/production'
import type { QcInspectionRequest } from '@/types/quality'
import type { JobDetailDto } from '../mappers/jobMapper'

const JOBS = '/jobs'

/** JOB endpoints for the worker and QC stations and the item detail (FE only, see docs/api-catalog.md). Sample data: services/mock/mockProduction.ts. */
export const jobApi = {
  // GET /api/v1/jobs | KHỚP BE (develop fea4a17: lenses[] = {eye, lensStatus} từng mắt, xếp R → L) | UC-LL-07, UC-QC-03, UC-WK-02 (theo resource)
  getJobs: ({ ids, displayStatuses, ...filter }: JobFilter) =>
    http.get<PageResponse<JobResponse>>(JOBS, { params: { ...filter, ids: ids?.join(','), displayStatuses: displayStatuses?.join(',') } }),
  // GET /api/v1/jobs/{jobId} | KHỚP BE (develop fea4a17: lenses[]; blankCode từ job_lens.blank, 2 phôi khác nhau nối bằng ", ", chưa có phôi → null) | UC-LL-07, UC-QC-03
  /** UC-LL-07 / UC-QC-03: one JOB with prescription, blank, route and remake links. */
  getJob: (jobId: number) => http.get<JobDetailDto>(`${JOBS}/${jobId}`),
  // POST /api/v1/jobs/{jobId}/start | KHỚP BE | UC-WK-02
  start: (jobId: number) => http.post<JobResponse>(`${JOBS}/${jobId}/start`),
  // POST /api/v1/jobs/{jobId}/complete | KHỚP BE | UC-LL-07, UC-QC-03, UC-WK-02 (theo resource)
  /** UC-WK-02: no body, the server counts NG from the worker's defect reports (chốt 17/11). Only the worker who started it. */
  complete: (jobId: number) => http.post<JobResponse>(`${JOBS}/${jobId}/complete`),
  // POST /api/v1/jobs/batch-start | KHỚP BE | GBR-WK-01, coating_batch, production_stage.is_batch
  batchStart: (body: BatchStartRequest) => http.post<JobResponse[], BatchStartRequest>(`${JOBS}/batch-start`, body),
  // POST /api/v1/jobs/batch-complete | KHỚP BE | GBR-WK-01, coating_batch, production_stage.is_batch
  /** TODO(BE-BUSINESS): BE start / complete từng JOB, chưa ghi coating_batch và không kiểm "chỉ người bắt đầu mẻ". */
  batchComplete: (body: BatchCompleteRequest) =>
    http.post<JobResponse[], BatchCompleteRequest>(`${JOBS}/batch-complete`, body),
  // POST /api/v1/jobs/{jobId}/qc-pass | KHỚP BE | UC-QC-01
  /**
   * UC-QC-01: every lens of the JOB passed the gate (one qc_inspection per eye with optional readings, "Đạt cả cặp" too).
   * QC1 Pass → lenses PASS_1, next stage (G3); QC2 Pass → lenses PASS_2 (G5 waits for the order).
   */
  qcPass: (jobId: number, body: QcInspectionRequest) => http.post<JobResponse, QcInspectionRequest>(`${JOBS}/${jobId}/qc-pass`, body),
}
