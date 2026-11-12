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
// Credit requests (Review Credit Request: Accountant or Director) and approval requests (Review Approval Request: Director).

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
  /** Why the request was closed (e.g. the held order was cancelled, returned or rejected). */
  closedReason: string | null
}

/**
 * "Raise credit limit" (Sales) or "Release held order" (created by the system when an order is held for credit).
 * PENDING(UC-SL-12): Report 3 still words the Sales request as "raise tier"; the group has not dropped tiers yet.
 */
export type CreditRequestType = 'RAISE_CREDIT_LIMIT' | 'RELEASE_HELD_ORDER'
/** Only the credit limit holds an order (file 00 §6); overdue orders do not. */
export type HoldReason = 'OVER_LIMIT'

/** Credit figures of the dealer, at request time (snapshot, never changed) or now. */
export interface CreditSnapshot {
  creditLimit: number
  currentDebt: number
  openOrders: number
  creditUsed: number
  availableCredit: number
  /** Delivered orders past their due date with something still owed, and what they still owe, when the request was created. */
  overdueCount: number
  overdueAmount: number
  /** Display only // PENDING(UC-SL-12). */
  tierCode?: string | null
}

export interface CreditRequestResponse extends ApprovalRequestBase {
  type: CreditRequestType
  snapshot: CreditSnapshot
  /** RAISE_CREDIT_LIMIT: limit asked by the Sales. */
  requestedLimit: number | null
  /** RAISE_CREDIT_LIMIT, approved: limit set by the decider (defaults to requestedLimit). */
  approvedLimit: number | null
  /** Display only: tier asked on TierRequestPage // PENDING(UC-SL-12). */
  requestedTierCode?: string | null
  heldOrder: { orderId: number; orderCode: string; total: number; holdReasons: HoldReason[] } | null
}

/**
 * Approval requests decided by the Director (resource /approval-requests, renamed from /discount-requests): terms of a
 * new dealer above the maximum discount, a dealer discount change (UC-SL-14), an order discount (On Hold – Discount)
 * and the preferential price of a chargeable warranty remake.
 */
export type ApprovalRequestType = 'NEW_DEALER_TERMS' | 'DEALER_DISCOUNT' | 'ORDER_DISCOUNT' | 'WARRANTY_REMAKE_PRICE'
/** Old name kept for the Sales screens. */
export type DiscountRequestType = ApprovalRequestType

/** WARRANTY_REMAKE_PRICE: points to the WarrantyPreferentialProposal of the warranty request (no copy of the proposal). */
export interface WarrantyPriceRequest {
  warrantyRequestId: number
  warrantyRequestCode: string
  ticketCode: string
  originalOrderCode: string
  eyes: ('R' | 'L')[]
  qcResult: 'CHARGEABLE'
  /** Per eye. */
  standardPrice: number
  requestedPrice: number
}

export interface ApprovalRequestResponse extends ApprovalRequestBase {
  type: ApprovalRequestType
  /** Snapshot at request time (discount types); null for WARRANTY_REMAKE_PRICE. */
  currentDiscount: number | null
  maxDiscount: number
  requestedDiscount: number | null
  /** ORDER_DISCOUNT; the flags are the order's current hold flags (read at load time). */
  order: { orderId: number; orderCode: string; total: number; holdDiscount?: boolean; holdCredit?: boolean } | null
  warranty: WarrantyPriceRequest | null
  /** Sales in charge of the dealer now (list column and filter). */
  salesName?: string | null
}
/** Old name kept for the Sales screens. */
export type DiscountRequestResponse = ApprovalRequestResponse

export interface ApprovalRequestFilter extends PageParams {
  dealerId?: number
  status?: ApprovalRequestStatus
  /** /approval-requests only. */
  type?: ApprovalRequestType
  /** Sales in charge of the dealer. */
  salesEmployeeId?: number
  /** Requested date range, yyyy-MM-dd, from ≤ to. */
  fromDate?: string
  toDate?: string
}

/** GET /approval-requests: the page plus the pending count of every type (tiles of the Approval Request List). */
export interface ApprovalRequestPageResponse {
  content: ApprovalRequestResponse[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  last: boolean
  pendingByType: { type: ApprovalRequestType; count: number }[]
}

/** POST /approval-requests/{id}/approve: optional note (≤ 500). */
export interface ApproveRequest { note?: string }
/** POST /approval-requests/{id}/reject: reason required (≤ 500). */
export interface RejectRequest { reason: string }

/**
 * POST /credit-requests (Sales "raise credit limit"): requested limit above the current limit; reason ≤ 500.
 * PENDING(UC-SL-12, minhpd): TierRequestPage still sends `tierCode`; the server then asks for that tier's limit.
 */
export interface CreateTierRequest {
  dealerId: number
  requestedLimit?: number
  tierCode?: string
  reason: string
}

/** POST /approval-requests (UC-SL-14): 0–100%, not equal to the current discount; reason required (GBR-SL-32). */
export interface CreateDiscountRequest {
  dealerId: number
  discountPercent: number
  reason: string
}
