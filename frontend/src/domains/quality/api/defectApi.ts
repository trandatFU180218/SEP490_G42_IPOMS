import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  ConfirmDefectRequest,
  DefectCodeFilter,
  DefectCodeResponse,
  DefectGroupResponse,
  DefectReportDetailResponse,
  DefectReportFilter,
  DefectReportRequest,
  DefectReportResponse,
  DismissDefectRequest,
  DispositionRequest,
  SaveDefectCodeRequest,
} from '@/types/quality'
import type { DefectReportDetailDto } from '../mappers/defectMapper'

/** Defect reporting endpoints (FE only, see docs/api-catalog.md). Sample data: services/mock (npm run dev:mock). */
export const defectApi = {
  // GET /api/v1/catalog/defect-codes | KHỚP BE | UC-SA-16, GBR-SA-08, UC-QC-02 (theo resource)
  /**
   * Active codes for the report forms; `includeInactive: true` = the catalogue of UC-SA-16 (System Admin + Lab Leader) with
   * inactive codes, defectGroupId, usageCount, version. Used codes keep their code and group (409 DEFECT_CODE_USED).
   */
  getDefectCodes: (filter: DefectCodeFilter = {}) => http.get<DefectCodeResponse[]>('/catalog/defect-codes', { params: filter }),
  // GET /api/v1/catalog/defect-groups | KHỚP BE | GBR-QC-11
  getDefectGroups: () => http.get<DefectGroupResponse[]>('/catalog/defect-groups'),
  // PUT /api/v1/catalog/defect-groups/{id} | KHỚP BE (chưa chạy thử) | UC-SA-16
  renameDefectGroup: (id: number, name: string, version: number) => http.put<DefectGroupResponse>(`/catalog/defect-groups/${id}`, { name, version }),
  // POST /api/v1/catalog/defect-codes | KHỚP BE (chưa chạy thử) | UC-SA-16
  createDefectCode: (body: SaveDefectCodeRequest) => http.post<DefectCodeResponse, SaveDefectCodeRequest>('/catalog/defect-codes', body),
  // PUT /api/v1/catalog/defect-codes/{id} | KHỚP BE (chưa chạy thử) | GBR-SA-08
  updateDefectCode: (id: number, body: SaveDefectCodeRequest) => http.put<DefectCodeResponse, SaveDefectCodeRequest>(`/catalog/defect-codes/${id}`, body),
  // POST /api/v1/catalog/defect-codes/{id}/{activate|deactivate} | KHỚP BE (chưa chạy thử) | UC-SA-16, GBR-SA-08, UC-QC-02 (theo resource)
  setDefectCodeActive: (id: number, active: boolean, version: number) => http.post<DefectCodeResponse>(`/catalog/defect-codes/${id}/${active ? 'activate' : 'deactivate'}`, { version }),
  // POST /api/v1/jobs/{jobId}/defect-reports | KHỚP BE (chưa chạy thử) | UC-WK-03, UC-QC-02
  /**
   * multipart/form-data: part "request" (JSON DefectReportRequest) + optional "photos" files (UC-WK-03).
   * TODO(BE-BUSINESS): BE chuyển đơn sang RETURNED, ghi số đo 0, nhận biết QC theo phòng ban "QC" (seed là QUALITY), không ghi ng_qty.
   */
  reportDefect: (jobId: number, body: DefectReportRequest, photos: File[] = []) => {
    const form = new FormData()
    form.append('request', new Blob([JSON.stringify(body)], { type: 'application/json' }))
    photos.forEach(photo => form.append('photos', photo))
    // The client default is JSON; axios would turn FormData into JSON unless told otherwise.
    return http.post<DefectReportResponse, FormData>(`/jobs/${jobId}/defect-reports`, form, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
  // GET /api/v1/defect-reports | KHỚP BE | UC-LL-04
  /** Lab Leader: defect reports waiting for a decision, and the decision log (UC-LL-04/06/08). */
  getDefectReports: ({ statusCodes, ...filter }: DefectReportFilter) =>
    http.get<PageResponse<DefectReportDetailDto>>('/defect-reports', { params: { ...filter, statusCodes: statusCodes?.join(',') } }),
  // POST /api/v1/defect-reports/{reportId}/disposition | KHỚP BE (chưa chạy thử) | UC-LL-05, GBR-LL-18, GBR-CM-26, GBR-LL-21
  /**
   * Lab Leader decision: new blank, correct the same lens, or reject. The server sets the JOB state.
   * TODO(BE-BUSINESS): BE chưa chặn Rework ngoài công đoạn 2 / 3 và tròng đã phủ AR; Rework ghi đè lần ghi công đoạn cũ.
   */
  decide: (reportId: number, body: DispositionRequest) =>
    http.post<DefectReportDetailDto, DispositionRequest>(`/defect-reports/${reportId}/disposition`, body),
  // POST /api/v1/defect-reports/{reportId}/confirm | BE-MISSING | UC-WK-03, UC-QC-02
  /** UC-QC-02: QC confirms a worker self-check report → FAIL 1 / FAIL 2, waiting for the Lab Leader. */
  confirm: (reportId: number, body: ConfirmDefectRequest) =>
    http.post<DefectReportDetailResponse, ConfirmDefectRequest>(`/defect-reports/${reportId}/confirm`, body),
  // POST /api/v1/defect-reports/{reportId}/dismiss | BE-MISSING | UC-LL-05, GBR-LL-18, GBR-CM-26 (theo resource)
  /** QC finds no defect: the report closes and the JOB resumes. */
  dismiss: (reportId: number, body: DismissDefectRequest) =>
    http.post<DefectReportDetailResponse, DismissDefectRequest>(`/defect-reports/${reportId}/dismiss`, body),
}
