import { http } from '@/services/apiClient'
import type { DefectCodeResponse, DefectReportRequest, DefectReportResponse, ProductionEmployeeResponse } from '@/types/quality'

/** Defect reporting endpoints (FE only, see docs/api-catalog.md). Sample data: services/mock/mockQuality.ts (npm run dev:mock). */
export const defectApi = {
  getDefectCodes: () => http.get<DefectCodeResponse[]>('/catalog/defect-codes'),
  /** Responsible worker picker. Moves to an account/employee domain once that module has an API. */
  getProductionEmployees: () => http.get<ProductionEmployeeResponse[]>('/employees', { params: { department: 'PRODUCTION' } }),
  reportDefect: (jobId: number, body: DefectReportRequest) =>
    http.post<DefectReportResponse, DefectReportRequest>(`/jobs/${jobId}/defect-reports`, body),
}
