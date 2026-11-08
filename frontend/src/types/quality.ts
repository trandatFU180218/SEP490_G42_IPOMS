import type { EyeSide } from './production'

export interface DefectCodeResponse {
  id: number
  code: string
  name: string
  category: string | null
}

/** Minimal employee row for pickers; no contact or HR fields. */
export interface ProductionEmployeeResponse {
  id: number
  code: string
  name: string
}

export type DefectEye = EyeSide | 'BOTH'

export interface DefectReportRequest {
  eye: DefectEye | null
  defectCodeId: number
  originStageId: number | null
  responsibleEmployeeId: number
  description: string
}

export interface DefectReportResponse {
  id: number
  jobId: number
  status: 'WAITING_QC_CONFIRMATION'
  reportedBy: string
  reportedAt: string
}
