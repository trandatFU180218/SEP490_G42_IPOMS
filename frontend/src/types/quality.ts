import type { PageParams } from './api/common'
import type { EyeSide, QcGate } from './production'

/** defect_code (DB V11): code ^[A-Za-z0-9-]{1,10}$ in a fixed defect group G1–G8; used codes are deactivated, never deleted. */
export interface DefectCodeResponse {
  id: number
  code: string
  name: string
  /** defect_group.code: G1 Design … G8 Other. */
  defectGroupCode: string
  isActive: boolean
  /** Admin fields (UC-SA-16): reports and warranty requests that used the code; used codes cannot change code / group. */
  defectGroupId?: number
  usageCount?: number
  version?: number
}

/** GET /catalog/defect-codes params: inactive codes too (catalogue screen, UC-SA-16). */
export interface DefectCodeFilter { includeInactive?: boolean }

/** defect_group (DB V11): the 8 seeded groups of the factory's defect report (GBR-QC-11); only the name can change. */
export interface DefectGroupResponse { id: number; code: string; name: string; version: number }

export interface SaveDefectCodeRequest { code: string; name: string; defectGroupId: number; version?: number }

/** Minimal employee row for pickers; no contact or HR fields. */
export interface ProductionEmployeeResponse {
  id: number
  code: string
  name: string
}

export type DefectEye = EyeSide | 'BOTH'

/**
 * defect_report (DB V11): one JOB (production_job_id) + eye R / L / BOTH; defect code required; the stage that caused it
 * required (responsible_stage_id; BE name responsibleStageId); responsible worker optional (responsible_worker_id; BE
 * responsibleWorkerId); description optional ≤ 500. TODO(BE): FE names originStageId / responsibleEmployeeId, see be-missing.
 */
export interface DefectReportRequest {
  /** Required (UC-WK-03, GBR-CM-01). */
  eye: DefectEye
  defectCodeId: number
  originStageId: number
  responsibleEmployeeId: number | null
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
  responsibleEmployeeId: number | null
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
// TODO(BE-V11): DB V11 has no defect status column (derived from job_lens.lens_status + lab_disposition); DISMISSED has no place to be stored (gap B16).
export const DEFECT_STATUS = {
  WAITING_QC_CONFIRMATION: 'WAITING_QC_CONFIRMATION',
  AWAITING_LAB_DECISION: 'AWAITING_LAB_DECISION',
  DECIDED: 'DECIDED',
  DISMISSED: 'DISMISSED',
} as const
export type DefectStatus = (typeof DEFECT_STATUS)[keyof typeof DEFECT_STATUS]

/** Where the defect was found: worker self-check, or a QC gate. */
/** defect_report.source (DB V11): QC (with qc_inspection, checkpoint QC1 / QC2) or WORKER (self-check, UC-WK-03). */
export type DefectSource = 'QC' | 'WORKER'
export type FailLevel = 'FAIL_1' | 'FAIL_2'

/**
 * lab_disposition.decision (DB V11). REMAKE = new blank, route again (needs the remake JOB); REWORK = correct the same lens
 * from Surface or Hard Coat (needs return_stage_id); REJECTED = stop the lens pair (needs a reason). Display labels are
 * mapped in one place: domains/quality/constants/disposition.ts (SPEC_SWAPPED_TERMS).
 */
export const DISPOSITION = {
  REMAKE: 'REMAKE',
  REWORK: 'REWORK',
  REJECTED: 'REJECTED',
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
  /** REWORK: stage the lens goes back to. */
  reworkStage: DefectStageRef | null
  /** REMAKE: JOB of the new production attempt (may keep the old number). */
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
  /** qc_inspection.checkpoint of a QC report; null for a worker report. */
  checkpoint: QcGate | null
  failLevel: FailLevel | null
  /** QC proposal (GBR-QC-09); the Lab Leader decides. */
  qcRecommendation: DispositionCode | null
  orderId: number
  orderCode: string
  /** rx_order.is_urgent (DB V11): urgent order, flagged "due soon" on the Lab / Worker screens. */
  isUrgent: boolean
  itemId: number
  lensId: number
  lensName: string
  coatingName: string
  /** coating.has_ar_coat (read only). */
  hasArCoat: boolean
  prescription: DefectPrescriptionEye[]
  jobId: number
  jobNumber: string
  /** Current stage of the JOB. */
  jobStage: DefectStageRef
  /** Stages of the order (rx_order_stage), in stage order; a remake follows them from stage 1. */
  orderStageIds: number[]
  blankCode: string | null
  /** AR is never applied twice: an AR-coated lens can only get REMAKE or REJECTED (GBR-CM-26). */
  arCoated: boolean
  /** Earlier REWORK decisions for this JOB. */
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
  /** REWORK: Surface or Hard Coat. */
  reworkStageId: number | null
  /** REMAKE: a suggested coded blank of the lens. */
  blankId: number | null
  /** REMAKE: defaults to the old JOB number; both are kept (GBR-LL-18). */
  jobNumber: string | null
  /** REJECTED: required, at least 20 characters (GBR-LL-21). Optional note otherwise. */
  reason: string | null
}
