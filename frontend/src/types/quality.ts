import type { PageParams } from './api'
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
  /** Required (UC-WK-03, GBR-CM-01). */
  eye: DefectEye
  defectCodeId: number
  originStageId: number | null
  responsibleEmployeeId: number
  description: string
  /** QC only (UC-QC-02): proposal for the Lab Leader, required when QC fails a JOB at QC1 / QC2. */
  qcRecommendation?: DispositionCode | null
  /** QC only: lensmeter readings / deviation, free text until the tolerance table is known (GBR-QC-02). */
  measurements?: string | null
}

/** QC confirms a worker's self-check report (UC-WK-03 → UC-QC-02); QC may correct the fields. */
export interface ConfirmDefectRequest {
  eye: DefectEye
  defectCodeId: number
  originStageId: number
  responsibleEmployeeId: number
  description: string
  qcRecommendation: DispositionCode
  measurements: string | null
}

/** QC finds no defect in a self-check report: the JOB resumes. Reason required. */
export interface DismissDefectRequest {
  reason: string
}

export interface DefectReportResponse {
  id: number
  jobId: number
  status: DefectStatus
  reportedBy: string
  reportedAt: string
}

// ---- Defect handling by the Lab Leader (UC-LL-04/05/06/08) ------------------------------------------

/**
 * WAITING_QC_CONFIRMATION: reported by a worker (UC-WK-03), QC has not confirmed yet.
 * AWAITING_LAB_DECISION: QC confirmed FAIL 1 / FAIL 2; the JOB is locked until the Lab Leader decides.
 * DECIDED: the Lab Leader recorded a disposition.
 * DISMISSED: QC found no defect in a self-check report; the JOB resumed (qcPolicy.ts, QC_CAN_DISMISS_SELF_CHECK).
 */
export const DEFECT_STATUS = {
  WAITING_QC_CONFIRMATION: 'WAITING_QC_CONFIRMATION',
  AWAITING_LAB_DECISION: 'AWAITING_LAB_DECISION',
  DECIDED: 'DECIDED',
  DISMISSED: 'DISMISSED',
} as const
export type DefectStatus = (typeof DEFECT_STATUS)[keyof typeof DEFECT_STATUS]

/** Where the defect was found: worker self-check, or a QC gate. */
export type DefectSource = 'SELF_CHECK' | 'QC1' | 'QC2'
export type FailLevel = 'FAIL_1' | 'FAIL_2'

/**
 * Disposition codes by meaning (file 00 §1.1). Display labels are mapped in one place:
 * domains/quality/constants/disposition.ts (SPEC_SWAPPED_TERMS).
 * NEW_BLANK = new blank, route again from stage 1. SAME_LENS = correct the same lens from Surface or Hard Coat.
 * REJECT_ITEM = stop production of the lens pair.
 */
export const DISPOSITION = {
  NEW_BLANK: 'NEW_BLANK',
  SAME_LENS: 'SAME_LENS',
  REJECT_ITEM: 'REJECT_ITEM',
} as const
export type DispositionCode = (typeof DISPOSITION)[keyof typeof DISPOSITION]

export interface DefectStageRef {
  id: number
  stageCode: string
  stageName: string
}

export interface DefectPrescriptionEye {
  eye: EyeSide
  sph: number | null
  cyl: number | null
  axis: number | null
  add: number | null
}

export interface DispositionDecisionResponse {
  decision: DispositionCode
  /** SAME_LENS: stage the lens goes back to. */
  reworkStage: DefectStageRef | null
  /** NEW_BLANK: JOB of the new production attempt (may keep the old number). */
  newJobNumber: string | null
  newBlankCode: string | null
  reason: string | null
  decidedBy: string
  decidedAt: string
}

/** Lab view of a defect report. No price, dealer or customer fields. */
export interface DefectReportDetailResponse {
  id: number
  status: DefectStatus
  source: DefectSource
  failLevel: FailLevel | null
  /** QC proposal (GBR-QC-09); the Lab Leader decides. */
  qcRecommendation: DispositionCode | null
  orderId: number
  orderCode: string
  priority: string
  itemId: number
  lensId: number
  lensName: string
  coatingName: string
  /** From the coating master data: no AR stage on the route. */
  skipArCoat: boolean
  prescription: DefectPrescriptionEye[]
  jobId: number
  jobNumber: string
  /** Current stage of the JOB. */
  jobStage: DefectStageRef
  /** Route of the JOB, stage ids in order. */
  routeStageIds: number[]
  blankCode: string | null
  /** AR is never applied twice: an AR-coated lens can only get NEW_BLANK or REJECT_ITEM (GBR-CM-26). */
  arCoated: boolean
  /** Earlier SAME_LENS decisions for this JOB. */
  reworkCount: number
  eye: DefectEye
  defectCode: DefectCodeResponse
  originStage: DefectStageRef | null
  responsible: { employeeId: number; name: string } | null
  description: string
  measurements: string | null
  photoCount: number
  reportedBy: string
  reportedAt: string
  confirmedBy: string | null
  confirmedAt: string | null
  decision: DispositionDecisionResponse | null
  dismissal: { reason: string; dismissedBy: string; dismissedAt: string } | null
}

export interface DefectReportFilter extends PageParams {
  /** Defect history of one JOB (item detail). */
  jobId?: number
  statusCodes?: DefectStatus[]
  decision?: DispositionCode
  keyword?: string
}

/** POST /defect-reports/{id}/disposition. Fields not used by the chosen decision are sent as null. */
export interface DispositionRequest {
  decision: DispositionCode
  /** SAME_LENS: Surface or Hard Coat. */
  reworkStageId: number | null
  /** NEW_BLANK: a suggested coded blank of the lens. */
  blankId: number | null
  /** NEW_BLANK: defaults to the old JOB number; both are kept (GBR-LL-18). */
  jobNumber: string | null
  /** NEW_BLANK: route of the new attempt, from stage 1. */
  stageIds: number[] | null
  /** REJECT_ITEM: required, at least 20 characters (GBR-LL-21). Optional note otherwise. */
  reason: string | null
}
