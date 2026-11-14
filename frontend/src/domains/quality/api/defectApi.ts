import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  ConfirmDefectRequest,
  DefectCodeResponse,
  DefectGroupResponse,
  DefectReportDetailResponse,
  DefectReportFilter,
  DefectReportRequest,
  DefectReportResponse,
  DismissDefectRequest,
  DispositionRequest,
  ProductionEmployeeResponse,
  SaveDefectCodeRequest,
} from '@/types/quality'

/** Defect reporting endpoints (FE only, see docs/api-catalog.md). Sample data: services/mock (npm run dev:mock). */
export const defectApi = {
  getDefectCodes: () => http.get<DefectCodeResponse[]>('/catalog/defect-codes'),
  // ---- Defect code catalogue (UC-SA-16, System Admin + Lab Leader). Used codes keep their code and group (409 DEFECT_CODE_USED).
  getDefectCodesAdmin: () => http.get<DefectCodeResponse[]>('/catalog/defect-codes', { params: { includeInactive: true } }),
  getDefectGroups: () => http.get<DefectGroupResponse[]>('/catalog/defect-groups'),
  renameDefectGroup: (id: number, name: string, version: number) => http.put<DefectGroupResponse>(`/catalog/defect-groups/${id}`, { name, version }),
  createDefectCode: (body: SaveDefectCodeRequest) => http.post<DefectCodeResponse, SaveDefectCodeRequest>('/catalog/defect-codes', body),
  updateDefectCode: (id: number, body: SaveDefectCodeRequest) => http.put<DefectCodeResponse, SaveDefectCodeRequest>(`/catalog/defect-codes/${id}`, body),
  setDefectCodeActive: (id: number, active: boolean, version: number) => http.post<DefectCodeResponse>(`/catalog/defect-codes/${id}/${active ? 'activate' : 'deactivate'}`, { version }),
  /** Responsible worker picker. Moves to an account/employee domain once that module has an API. */
  /** Picker of the person responsible: active production employees, from the paged employee list (account § GET /employees). */
  getProductionEmployees: async (): Promise<ProductionEmployeeResponse[]> => {
    const page = await http.get<PageResponse<{ id: number; employeeCode: string; fullName: string }>>('/employees', { params: { department: 'PRODUCTION', status: 'ACTIVE', page: 0, size: 200 } })
    return page.content.map(row => ({ id: row.id, code: row.employeeCode, name: row.fullName }))
  },
  /** multipart/form-data: part "request" (JSON DefectReportRequest) + optional "photos" files (UC-WK-03). */
  reportDefect: (jobId: number, body: DefectReportRequest, photos: File[] = []) => {
    const form = new FormData()
    form.append('request', new Blob([JSON.stringify(body)], { type: 'application/json' }))
    photos.forEach(photo => form.append('photos', photo))
    // The client default is JSON; axios would turn FormData into JSON unless told otherwise.
    return http.post<DefectReportResponse, FormData>(`/jobs/${jobId}/defect-reports`, form, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
  /** Lab Leader: defect reports waiting for a decision, and the decision log (UC-LL-04/06/08). */
  getDefectReports: ({ statusCodes, ...filter }: DefectReportFilter) =>
    http.get<PageResponse<DefectReportDetailResponse>>('/defect-reports', { params: { ...filter, statusCodes: statusCodes?.join(',') } }),
  /** Lab Leader decision: new blank, correct the same lens, or reject. The server sets the JOB state. */
  decide: (reportId: number, body: DispositionRequest) =>
    http.post<DefectReportDetailResponse, DispositionRequest>(`/defect-reports/${reportId}/disposition`, body),
  /** UC-QC-02: QC confirms a worker self-check report → FAIL 1 / FAIL 2, waiting for the Lab Leader. */
  confirm: (reportId: number, body: ConfirmDefectRequest) =>
    http.post<DefectReportDetailResponse, ConfirmDefectRequest>(`/defect-reports/${reportId}/confirm`, body),
  /** QC finds no defect: the report closes and the JOB resumes. */
  dismiss: (reportId: number, body: DismissDefectRequest) =>
    http.post<DefectReportDetailResponse, DismissDefectRequest>(`/defect-reports/${reportId}/dismiss`, body),
}
