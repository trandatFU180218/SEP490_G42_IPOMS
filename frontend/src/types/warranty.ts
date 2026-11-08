import type { PageParams } from './api'
import type { JobPrescriptionEye } from './production'
import type { DefectEye } from './quality'

/** Warranty model of file 00 §5: one Ticket per order, one Request per claim with three fields. */
export const WARRANTY_PROCESSING = {
  AWAITING_QC: 'AWAITING_QC',
  /** Only used when the Lab Leader decides (warrantyPolicy.ts, WARRANTY_DECIDER). */
  AWAITING_LAB_DECISION: 'AWAITING_LAB_DECISION',
  APPROVED_FREE: 'APPROVED_FREE',
  CHARGEABLE: 'CHARGEABLE',
  REJECTED: 'REJECTED',
  CLOSED: 'CLOSED',
} as const
export type WarrantyProcessingStatus = (typeof WARRANTY_PROCESSING)[keyof typeof WARRANTY_PROCESSING]

export type WarrantyRequestStatus = 'SUBMITTED' | 'CANCELLED' | 'REJECTED_BY_CS' | 'ACCEPTED'
export type OldLensStatus = 'NOT_REQUIRED' | 'WAITING_RETURN' | 'SENT_BACK' | 'RECEIVED_AT_LAB'

/** Lab view of a warranty request: no price, discount or dealer name (file 00 §2). */
export interface WarrantyRequestResponse {
  id: number
  requestCode: string
  requestStatus: WarrantyRequestStatus
  processingStatus: WarrantyProcessingStatus
  orderId: number
  orderCode: string
  itemId: number
  lensId: number
  lensName: string
  coatingName: string
  skipArCoat: boolean
  /** Eye to remake; a warranty remakes one eye (file 00 §5). */
  eye: DefectEye
  prescription: JobPrescriptionEye[]
  originalJobNumber: string
  /** When the original JOB was recorded; the 1-month rule counts from here. */
  jobRecordedAt: string
  /** Server rule: within 1 month of the JOB → original order and JOB; later → new order "<code>-BH" with a new JOB. */
  withinOneMonth: boolean
  /** Second claim on the same lens: red flag, old lens must be back at the Lab before a free approval (§13). */
  repeatClaim: boolean
  oldLensStatus: OldLensStatus
  /** Chargeable: the dealer accepted the fee (CS records it); production waits until then. */
  dealerAccepted: boolean
  claimDescription: string
  qcConclusion: { defectCode: string; note: string; verifiedBy: string; verifiedAt: string } | null
  decision: { processingStatus: WarrantyProcessingStatus; reason: string | null; decidedBy: string; decidedAt: string } | null
  /** Set once the Lab Leader released production. */
  release: { orderCode: string; jobNumber: string; releasedBy: string; releasedAt: string } | null
}

export interface WarrantyRequestFilter extends PageParams {
  processingStatuses?: WarrantyProcessingStatus[]
  /** true: already released; false: waiting for release. */
  released?: boolean
  keyword?: string
}

/** POST /warranty-requests/{id}/release: blank, LensWare JOB and route of the warranty production. */
export interface ReleaseWarrantyRequest {
  blankId: number
  jobNumber: string
  stageIds: number[]
}

/** POST /warranty-requests/{id}/decision: only when the Lab Leader is the decider. Reject needs ≥ 20 characters (GBR-LL-21/31). */
export interface WarrantyDecisionRequest {
  processingStatus: typeof WARRANTY_PROCESSING.APPROVED_FREE | typeof WARRANTY_PROCESSING.CHARGEABLE | typeof WARRANTY_PROCESSING.REJECTED
  reason: string | null
}
