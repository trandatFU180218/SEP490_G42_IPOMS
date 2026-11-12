import type { PageParams } from './api'

// ---------------------------------------------------------------------------------------------------------------
// Payment requests (Report 3 CR-07: UC-SL-07…10, UC-SL-17, UC-DE-09/10). 100% bank transfer to the factory account.
// The Sales creates a request → submits the evidence after the dealer has paid → the Accountant confirms or rejects.
// Only a Confirmed request reduces the dealer's debt, by the confirmed amount (GBR-SL-15). Never deleted.

/**
 * Status as stored (Sales, Accountant). The dealer account receives its own view (GBR-DE-09): EVIDENCE_SUBMITTED and
 * REJECTED are both shown to the dealer as UNDER_REVIEW, so the server never sends REJECTED / EVIDENCE_SUBMITTED to a dealer.
 */
export type PaymentRequestStatus = 'WAITING_FOR_EVIDENCE' | 'EVIDENCE_SUBMITTED' | 'CONFIRMED' | 'REJECTED' | 'CANCELLED'
export type DealerPaymentStatus = 'WAITING_FOR_EVIDENCE' | 'UNDER_REVIEW' | 'CONFIRMED' | 'CANCELLED'

/** Factory bank account from the system settings (GBR-SL-14, GBR-DE-10); the Sales cannot enter or change it. */
export interface FactoryBankAccount {
  bankName: string
  accountNumber: string
  accountHolder: string
}

export interface EvidenceFile {
  id: number
  name: string
  type: 'IMAGE' | 'PDF'
  url: string
}

/** One evidence submission (UC-SL-10). Earlier evidence of a rejected request stays as history (GBR-SL-20). */
export interface PaymentEvidence {
  id: number
  submittedBy: string
  submittedAt: string
  /** yyyy-MM-dd */
  transferDate: string
  bankReference: string
  note: string | null
  files: EvidenceFile[]
  /** Accountant's decision on this evidence; null while waiting. */
  rejectedBy: string | null
  rejectedAt: string | null
  rejectReason: string | null
}

/**
 * GET /payment-requests/{id}. For a dealer account the server leaves out evidence, rejection / cancellation reasons,
 * the debt at creation and internal notes (GBR-DE-09): those fields are null / empty.
 */
export interface PaymentRequestResponse {
  id: number
  requestCode: string
  dealerId: number
  dealerCode: string
  dealerName: string
  amount: number
  note: string | null
  transferContent: string
  /** Sales / Accountant view. */
  status: PaymentRequestStatus
  /** Dealer view of the same status (GBR-DE-09). */
  dealerStatus: DealerPaymentStatus
  salesName: string | null
  salesPhone: string | null
  createdBy: string
  createdAt: string
  /** Current debt of the dealer when the request was created (Sales only). */
  debtAtCreation: number | null
  bankAccount: FactoryBankAccount | null
  evidenceSubmittedAt: string | null
  /** Confirmed only. */
  confirmedAmount: number | null
  receivedDate: string | null
  confirmedBy: string | null
  confirmedAt: string | null
  /** Cancelled only (reason: Sales view only). */
  cancelledBy: string | null
  cancelledAt: string | null
  cancelReason: string | null
  /** Newest first; the first one is the current evidence (Sales view only). */
  evidences: PaymentEvidence[]
}

/** GBR-SL-19 / GBR-DE-08: keyword = request code, transfer content, dealer code or name (≤ 100); from ≤ to. */
export interface PaymentRequestFilter extends PageParams {
  keyword?: string
  dealerId?: number
  /** Sales: stored status; dealer: dealer status. */
  status?: PaymentRequestStatus | DealerPaymentStatus
  fromDate?: string
  toDate?: string
}

export interface PaymentRequestSummaryRow {
  status: PaymentRequestStatus | DealerPaymentStatus
  count: number
  amount: number
}

/** GET /payment-requests: the page plus count and total by status of all filtered rows (GBR-SL-18, GBR-DE-08). */
export interface PaymentRequestPageResponse {
  content: PaymentRequestResponse[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  last: boolean
  summary: PaymentRequestSummaryRow[]
}

/** POST /payment-requests (UC-SL-07). amount: whole VND, 1…999,999,999,999 (GBR-SL-13); note ≤ 255. */
export interface CreatePaymentRequest {
  dealerId: number
  amount: number
  note?: string
  /** The user confirmed MSG-SL-18 (amount above the current debt). */
  confirmAboveDebt?: boolean
}

/** POST /payment-requests/{id}/evidence, multipart: "request" (this JSON) + "files" (JPG / PNG / PDF, ≤ 5, ≤ 5 MB each). */
export interface SubmitEvidenceRequest {
  transferDate: string
  bankReference: string
  note?: string
}

// ---------------------------------------------------------------------------------------------------------------
// Credit and discount requests (UC-SL-12…15). Decided by the Accountant / Director (UC-AC-06…08, UC-DR-…).

export type ApprovalRequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'CLOSED'

interface ApprovalRequestBase {
  id: number
  requestCode: string
  status: ApprovalRequestStatus
  dealerId: number
  dealerCode: string
  dealerName: string
  requestedBy: string
  requestedAt: string
  reason: string | null
  decidedBy: string | null
  decidedAt: string | null
  /** Decision note (approved) or reason (rejected). */
  decisionNote: string | null
  /** Why the request was closed (e.g. the held order was cancelled). */
  closedReason: string | null
}

/** "Raise tier" (UC-SL-12) or "Release held order" (held for credit, GBR-CM-17). */
export type CreditRequestType = 'RAISE_TIER' | 'RELEASE_HELD_ORDER'
export type HoldReason = 'OVER_LIMIT' | 'OVERDUE' | 'BAD_DEBT'

export interface CreditRequestResponse extends ApprovalRequestBase {
  type: CreditRequestType
  /** Snapshot at request time, never changed (GBR-SL-32). */
  snapshot: { tierCode: string; creditLimit: number; currentDebt: number; availableCredit: number }
  requestedTier: { code: string; creditLimit: number } | null
  heldOrder: { orderId: number; orderCode: string; total: number; holdReasons: HoldReason[] } | null
}

/** Dealer discount change (UC-SL-14), terms of a new dealer above the maximum (UC-SL-03), or order discount (GBR-CM-16). */
export type DiscountRequestType = 'DEALER_DISCOUNT' | 'NEW_DEALER_TERMS' | 'ORDER_DISCOUNT'

export interface DiscountRequestResponse extends ApprovalRequestBase {
  type: DiscountRequestType
  /** Snapshot at request time. */
  currentDiscount: number | null
  maxDiscount: number
  requestedDiscount: number
  /** NEW_DEALER_TERMS: default credit limit of the default tier at request time. */
  defaultCreditLimit: number | null
  order: { orderId: number; orderCode: string; total: number } | null
}

export interface ApprovalRequestFilter extends PageParams {
  dealerId?: number
  status?: ApprovalRequestStatus
}

/** POST /credit-requests (UC-SL-12): requested tier must be higher than the current tier; reason ≤ 500 (GBR-SL-25). */
export interface CreateTierRequest {
  dealerId: number
  tierCode: string
  reason: string
}

/** POST /discount-requests (UC-SL-14): 0–100%, not equal to the current discount; reason required (GBR-SL-32). */
export interface CreateDiscountRequest {
  dealerId: number
  discountPercent: number
  reason: string
}
