import type { PageParams } from './api'
import type { EyeSide, JobPrescriptionEye } from './production'

/**
 * Warranty request flow for the Lab Leader: CS accepts → QC verifies (fault attribution, recommended result)
 * → AWAITING_LAB_DECISION → the Lab Leader decides Free of charge / Chargeable / Rejected → Release for Production.
 * Rework can cover one eye only (GBR-CS-05). Labels and badge colors: domains/warranty/constants/warrantyPolicy.ts.
 */
export const WARRANTY_PROCESSING = {
  AWAITING_QC: 'AWAITING_QC',
  AWAITING_LAB_DECISION: 'AWAITING_LAB_DECISION',
  APPROVED_FREE: 'APPROVED_FREE',
  CHARGEABLE: 'CHARGEABLE',
  REJECTED: 'REJECTED',
  CLOSED: 'CLOSED',
} as const
export type WarrantyProcessingStatus = (typeof WARRANTY_PROCESSING)[keyof typeof WARRANTY_PROCESSING]

/** Lab Leader decision; the server sets APPROVED_FREE / CHARGEABLE / REJECTED. */
export const LAB_DECISION_RESULT = { FREE: 'FREE', CHARGEABLE: 'CHARGEABLE', REJECTED: 'REJECTED' } as const
export type LabDecisionResult = (typeof LAB_DECISION_RESULT)[keyof typeof LAB_DECISION_RESULT]

export type OldLensStatus = 'NOT_REQUIRED' | 'WAITING_RETURN' | 'SENT_BACK' | 'RECEIVED_AT_LAB'
/** Chargeable price: standard (price of that eye on the original order) or preferential (Sales proposes, Director approves). */
export type PricingType = 'STANDARD' | 'PREFERENTIAL'
export type PreferentialApproval = 'PENDING' | 'APPROVED' | 'REJECTED'
export type DealerResponse = 'PENDING' | 'AGREED' | 'DECLINED'
/** Who caused the defect, as concluded by QC. */
export type FaultAttribution = 'FACTORY' | 'CUSTOMER_USE' | 'SHIPPING' | 'UNDETERMINED'

export const PRODUCTION_MODE = { REUSE_ORIGINAL: 'REUSE_ORIGINAL', NEW_BH_ORDER: 'NEW_BH_ORDER' } as const
export type ProductionMode = (typeof PRODUCTION_MODE)[keyof typeof PRODUCTION_MODE]

export interface WarrantyDecision {
  result: LabDecisionResult
  reason: string | null
  note: string | null
  decidedBy: string
  decidedAt: string
}

export interface WarrantyRelease {
  productionMode: ProductionMode
  orderCode: string
  jobNumber: string
  releasedBy: string
  releasedAt: string
}

/**
 * Lab view of a warranty request (list row). No price amount, discount or dealer / branch name (file 00 §2):
 * only the pricing state needed to know whether production may start.
 */
export interface WarrantyRequestRow {
  id: number
  ticketCode: string
  requestCode: string
  processingStatus: WarrantyProcessingStatus
  orderId: number
  orderCode: string
  itemId: number
  /** Lens name · coating, for display. */
  itemLabel: string
  /** Eyes reported defective in this request. */
  defectEyes: EyeSide[]
  /** Eyes the Lab Leader decided to rework; null before the decision. */
  eyesToRework: EyeSide[] | null
  /** Defect group from master data (GBR-QC-11). */
  defectGroup: string
  qcRecommendedResult: LabDecisionResult | null
  faultAttribution: FaultAttribution | null
  oldLensStatus: OldLensStatus
  /** Second or later claim on the same item and eye. */
  repeatClaim: boolean
  qcVerifiedAt: string | null
  originalJobNumber: string
  /** Date the original JOB was recorded; drives the suggested production mode. */
  jobRecordedAt: string
  pricing: { type: PricingType; preferentialApproval: PreferentialApproval | null } | null
  dealerResponse: DealerResponse | null
  decision: WarrantyDecision | null
  release: WarrantyRelease | null
}

export interface WarrantyMedia {
  id: number
  type: 'IMAGE' | 'VIDEO'
  url: string
}

export interface WarrantyPreviousRequest {
  requestCode: string
  processingStatus: WarrantyProcessingStatus
  eyes: EyeSide[]
  decidedAt: string | null
}

/** GET /warranty-requests/{id}: what the Decide and Release dialogs show. */
export interface WarrantyRequestDetail extends WarrantyRequestRow {
  lensId: number
  coatingName: string
  skipArCoat: boolean
  prescription: JobPrescriptionEye[]
  description: string
  media: WarrantyMedia[]
  qc: {
    faultAttribution: FaultAttribution
    recommendedResult: LabDecisionResult
    measurements: string | null
    note: string | null
    verifiedBy: string
    verifiedAt: string
  } | null
  /** Earlier requests on the same item and the same eye (repeat claim warning). */
  previousRequests: WarrantyPreviousRequest[]
}

export interface WarrantyRequestFilter extends PageParams {
  /** One or more statuses. */
  processingStatus?: WarrantyProcessingStatus[]
  /** true: released only; false: not released yet. */
  released?: boolean
  /** Ticket, order code or JOB number. */
  keyword?: string
}

/** POST /warranty-requests/{id}/lab-decision. eyes is empty for REJECTED; reason is required for REJECTED. */
export interface LabDecisionRequest {
  result: LabDecisionResult
  eyes: EyeSide[]
  reason?: string
  note?: string
}

/** POST /warranty-requests/{id}/release. */
export interface ReleaseWarrantyRequest {
  productionMode: ProductionMode
  lenswareJob: string
  blankId?: number
}
