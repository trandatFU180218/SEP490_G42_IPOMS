import type { PageParams } from './api'
import type { EyeSide, JobPrescriptionEye } from './production'

/**
 * Warranty flow (file 00 §5, answers of 09/11): Sales / Dealer / Branch submit a request on the order's ticket →
 * CS accepts (AWAITING_QC) or rejects → QC verifies and recommends → AWAITING_LAB_DECISION → the Lab Leader decides
 * Free of charge / Chargeable / Rejected → Chargeable: CS quotes per eye and records the dealer's answer → the Lab Leader
 * releases for production. Rework can cover one eye only (GBR-CS-05).
 * Labels and badge colors: domains/warranty/constants/warrantyPolicy.ts.
 */

/** Reception of the request by CS (UC-CS-11). */
export const WARRANTY_REQUEST_STATUS = {
  SUBMITTED: 'SUBMITTED',
  CANCELLED: 'CANCELLED',
  REJECTED_BY_CS: 'REJECTED_BY_CS',
  ACCEPTED: 'ACCEPTED',
} as const
export type WarrantyRequestStatus = (typeof WARRANTY_REQUEST_STATUS)[keyof typeof WARRANTY_REQUEST_STATUS]

/** Processing after CS accepted; blank (null) before that. */
export const WARRANTY_PROCESSING = {
  AWAITING_QC: 'AWAITING_QC',
  AWAITING_LAB_DECISION: 'AWAITING_LAB_DECISION',
  APPROVED_FREE: 'APPROVED_FREE',
  CHARGEABLE: 'CHARGEABLE',
  REJECTED: 'REJECTED',
  CLOSED: 'CLOSED',
} as const
export type WarrantyProcessingStatus = (typeof WARRANTY_PROCESSING)[keyof typeof WARRANTY_PROCESSING]

/** Lab Leader decision; the server sets APPROVED_FREE / CHARGEABLE / REJECTED (closing a rejected request: REJECTED_AUTO_CLOSE, PENDING). */
export const LAB_DECISION_RESULT = { FREE: 'FREE', CHARGEABLE: 'CHARGEABLE', REJECTED: 'REJECTED' } as const
export type LabDecisionResult = (typeof LAB_DECISION_RESULT)[keyof typeof LAB_DECISION_RESULT]

export type OldLensStatus = 'NOT_REQUIRED' | 'WAITING_RETURN' | 'SENT_BACK' | 'RECEIVED_AT_LAB'
/** Old lens steps CS records (UC-CS-06), each one an action endpoint. */
export type OldLensStep = Extract<OldLensStatus, 'SENT_BACK' | 'RECEIVED_AT_LAB'>
/** Chargeable price: standard (price of that eye on the original order) or preferential (proposed by Sales, Director approves). */
export type PricingType = 'STANDARD' | 'PREFERENTIAL'
export type PreferentialApproval = 'PENDING' | 'APPROVED' | 'REJECTED'
export type DealerResponse = 'PENDING' | 'AGREED' | 'DECLINED'
/** Who caused the defect, as concluded by QC (Report 3 UC-QC-05 step 6: two choices only). */
export type FaultAttribution = 'FACTORY' | 'CUSTOMER_USE'
/** Physical: the lens is at the lab and measured. Remote: photos / videos only, no measurements. */
export type InspectionMode = 'PHYSICAL' | 'REMOTE'
/** Warranty symptom groups (GBR-QC-12). */
export type SymptomGroup = 'COATING_PEELING' | 'DECENTRATION_WRONG_POWER' | 'BLANK_DEFECT' | 'COLOUR_CHANGE'
export type ClosureOutcome = 'LAB_REJECTED' | 'DEALER_DECLINED'

export const PRODUCTION_MODE = {
  /** Free, within 1 month of the JOB date: original order + JOB. */
  REUSE_ORIGINAL: 'REUSE_ORIGINAL',
  /** Free, later: new "<code>-BH" order at price 0. */
  NEW_BH_ORDER: 'NEW_BH_ORDER',
  /** Chargeable: new order with a normal code, created at release after the dealer agreed. */
  NEW_CHARGEABLE_ORDER: 'NEW_CHARGEABLE_ORDER',
} as const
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

export interface WarrantyClosure {
  outcome: ClosureOutcome
  closedAt: string
}

/** One lensmeter reading per defective eye (GBR-CM-13 format). */
export interface LensmeterReading {
  eye: EyeSide
  sph: number | null
  cyl: number | null
  axis: number | null
  add: number | null
}

export interface WarrantyQcVerification {
  inspectionMode: InspectionMode
  symptomGroup: SymptomGroup
  faultAttribution: FaultAttribution
  recommendedResult: LabDecisionResult
  /** Empty for a remote inspection. */
  measurements: LensmeterReading[]
  conclusion: string
  verifiedBy: string
  verifiedAt: string
}

export interface WarrantyCsReview {
  result: 'ACCEPTED' | 'REJECTED'
  reason: string | null
  reviewedBy: string
  reviewedAt: string
}

/**
 * List row. Factory roles (Lab Leader, QC) get no dealer / branch name and no price amount (file 00 §2):
 * dealerName / branchName are null for them, and `pricing` only tells whether the price is final.
 */
export interface WarrantyRequestRow {
  id: number
  ticketId: number
  ticketCode: string
  requestCode: string
  requestStatus: WarrantyRequestStatus
  /** null until CS accepts the request. */
  processingStatus: WarrantyProcessingStatus | null
  submittedBy: string
  submittedAt: string
  /** CS only. */
  dealerName: string | null
  branchName: string | null
  orderId: number
  orderCode: string
  itemId: number
  /** Lens name · coating, for display. */
  itemLabel: string
  /** Eyes reported defective in this request. */
  defectEyes: EyeSide[]
  /** Eyes the Lab Leader decided to rework; null before the decision. */
  eyesToRework: EyeSide[] | null
  /** Defect group reported by the requester. */
  defectGroup: string
  qcRecommendedResult: LabDecisionResult | null
  faultAttribution: FaultAttribution | null
  oldLensStatus: OldLensStatus
  /** Second or later claim on the same item and eye (GBR-CS-02). */
  repeatClaim: boolean
  qcVerifiedAt: string | null
  originalJobNumber: string
  /** Date the original JOB was recorded; drives the suggested production mode. */
  jobRecordedAt: string
  /** End of the 12-month warranty of the ticket (GBR-CS-01). */
  warrantyValidUntil: string
  /** Pricing state without amounts (every reader). `recorded`: CS has recorded the standard price. */
  pricing: { type: PricingType; preferentialApproval: PreferentialApproval | null; recorded: boolean } | null
  dealerResponse: DealerResponse | null
  decision: WarrantyDecision | null
  release: WarrantyRelease | null
  closure: WarrantyClosure | null
}

export interface WarrantyMedia {
  id: number
  type: 'IMAGE' | 'VIDEO'
  url: string
}

export interface WarrantyPreviousRequest {
  requestCode: string
  processingStatus: WarrantyProcessingStatus | null
  eyes: EyeSide[]
  decidedAt: string | null
}

/** Note CS added while the request waited for QC (UC-CS-06); never edited or removed. */
export interface WarrantySupplement {
  note: string
  by: string
  at: string
}

export interface WarrantyHistoryEntry {
  /** Key under "history." in locales/<lang>/warranty.json. */
  action: string
  detail: string | null
  by: string
  at: string
}

/** Standard price per eye recorded by CS (CS only, UC-CS-14). Amounts in VND, VAT included. */
export interface WarrantyQuote {
  eyes: { eye: EyeSide; standardPrice: number }[]
  standardTotal: number
  quotedBy: string
  quotedAt: string
}

/** Preferential price proposed by Sales and approved by PREFERENTIAL_APPROVER (CS reads it only). */
export interface WarrantyPreferentialProposal {
  discountPercent: number | null
  proposedAmount: number
  proposedBy: string
  proposedAt: string
  approval: PreferentialApproval
  approvedBy: string | null
  approvedAt: string | null
}

/** GET /warranty-requests/{id}. */
export interface WarrantyRequestDetail extends WarrantyRequestRow {
  lensId: number
  coatingName: string
  skipArCoat: boolean
  prescription: JobPrescriptionEye[]
  description: string
  supplements: WarrantySupplement[]
  media: WarrantyMedia[]
  csReview: WarrantyCsReview | null
  qc: WarrantyQcVerification | null
  physicalLensRequest: { reason: string; requestedBy: string; requestedAt: string } | null
  /** Standard price of each eye to rework (CS only, once the request is Chargeable). */
  quoteBasis: { eyes: { eye: EyeSide; standardPrice: number }[]; standardTotal: number } | null
  /** CS only. */
  quote: WarrantyQuote | null
  preferentialProposal: WarrantyPreferentialProposal | null
  /** Price the dealer is asked about (CS only); null while not final. */
  finalAmount: number | null
  /** Earlier requests on the same item and the same eye (repeat claim warning). */
  previousRequests: WarrantyPreviousRequest[]
  history: WarrantyHistoryEntry[]
}

export interface WarrantyRequestFilter extends PageParams {
  requestStatus?: WarrantyRequestStatus[]
  processingStatus?: WarrantyProcessingStatus[]
  /** true: released only; false: not released yet. */
  released?: boolean
  ticketId?: number
  /** Requests of one order (Warranty section of the order detail, UC-SL-16). */
  orderId?: number
  /** Ticket, request, order code or JOB number. */
  keyword?: string
}

/**
 * POST /warranty-requests (UC-SL-11): Sales / Dealer / Branch, order Success Delivery (GBR-SL-34). Item and affected eyes,
 * defect group, description (≤ 255), photos / videos (at least one), old lens: will be sent back or not sent.
 * The mock takes the media as data URLs; the backend uses multipart.
 */
export interface CreateWarrantyRequest {
  orderId: number
  itemId: number
  eyes: EyeSide[]
  defectGroup: string
  description: string
  oldLensReturn: boolean
  media: { type: WarrantyMedia['type']; url: string }[]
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

/** POST /warranty-requests/{id}/qc-verification (UC-QC-05). */
export interface QcVerificationRequest {
  inspectionMode: InspectionMode
  symptomGroup: SymptomGroup
  faultAttribution: FaultAttribution
  recommendedResult: LabDecisionResult
  measurements: LensmeterReading[]
  conclusion: string
}

/** PUT /warranty-requests/{id} (UC-CS-06). Fields not allowed for the current status are ignored by the server. */
/** UC-CS-06. SUBMITTED: itemId (an item of the ticket), eyes, group, description, media. AWAITING_QC: appendNote + addMedia only. */
export interface UpdateWarrantyRequest {
  itemId?: number
  defectEyes?: EyeSide[]
  /** Clarification added while QC has not concluded; the original description stays unchanged. */
  appendNote?: string
  defectGroup?: string
  description?: string
  addMedia?: { type: WarrantyMedia['type']; url: string }[]
  removeMediaIds?: number[]
}


// ---- Tickets (UC-CS-04, 05, 07) ------------------------------------------------------------------

export interface WarrantyTicketItem {
  itemId: number
  itemLabel: string
  eyes: EyeSide[]
  jobNumber: string | null
}

export interface WarrantyTicketRow {
  id: number
  ticketCode: string
  orderId: number
  orderCode: string
  dealerName: string
  branchName: string | null
  deliveredAt: string
  validUntil: string
  /** Requests with RequestStatus SUBMITTED. */
  newRequestCount: number
  /** At least one ACCEPTED request whose processing is not CLOSED. */
  hasOngoingRequest: boolean
  createdBy: string
  createdAt: string
}

export interface WarrantyTicketDetail extends WarrantyTicketRow {
  items: WarrantyTicketItem[]
  requests: WarrantyRequestRow[]
  history: WarrantyHistoryEntry[]
}

export interface WarrantyTicketFilter extends PageParams {
  /** Ticket code, order code or JOB number. */
  keyword?: string
  createdFrom?: string
  createdTo?: string
  validFrom?: string
  validTo?: string
  hasNew?: boolean
  hasOngoing?: boolean
}

/**
 * POST /warranty-requests (UC-SL-11): Sales / Dealer / Branch, order Success Delivery (GBR-SL-34). Item and affected eyes,
 * defect group, description (≤ 255), photos / videos (at least one), old lens: will be sent back or not sent.
 * The mock takes the media as data URLs; the backend uses multipart.
 */
export interface CreateWarrantyRequest {
  orderId: number
  itemId: number
  eyes: EyeSide[]
  defectGroup: string
  description: string
  oldLensReturn: boolean
  media: { type: WarrantyMedia['type']; url: string }[]
}
