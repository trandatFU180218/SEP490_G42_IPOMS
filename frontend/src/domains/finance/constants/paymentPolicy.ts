import { ATTACHMENT_MAX_BYTES } from '@/constants/systemParams'
import type { StatusTone } from '@/components/common/StatusBadge'
import type { ApprovalRequestStatus, DealerPaymentStatus, PaymentRequestStatus, PaymentRequestSummaryRow } from '@/types/finance'

/**
 * Payment request rules (Report 3 CR-07). The factory bank account comes from the system settings (GBR-SL-14), read with
 * GET /settings/factory-bank-account; never typed in a screen.
 */

/** Statuses in the order shown in the summary tiles and filters: Sales view (GBR-SL-18) and dealer view (GBR-DE-09). */
export const PAYMENT_REQUEST_STATUSES: readonly PaymentRequestStatus[] = ['WAITING_EVIDENCE', 'EVIDENCE_SUBMITTED', 'CONFIRMED', 'REJECTED', 'CANCELLED']
export const DEALER_PAYMENT_STATUSES: readonly DealerPaymentStatus[] = ['WAITING_EVIDENCE', 'UNDER_REVIEW', 'CONFIRMED', 'CANCELLED']

/** Dealer view of a stored status (GBR-DE-09): evidence submitted and rejected are both Under review, as the server's dealerStatus. */
export const toDealerPaymentStatus = (status: PaymentRequestStatus | DealerPaymentStatus): DealerPaymentStatus =>
  status === 'EVIDENCE_SUBMITTED' || status === 'REJECTED' ? 'UNDER_REVIEW' : status

/** Dealer summary tiles: the server counts by stored status, so Under review = evidence submitted + rejected. */
export const toDealerPaymentSummary = (rows: readonly PaymentRequestSummaryRow[]): PaymentRequestSummaryRow[] =>
  DEALER_PAYMENT_STATUSES.map(status => {
    const matching = rows.filter(row => toDealerPaymentStatus(row.status) === status)
    return { status, count: matching.reduce((sum, row) => sum + row.count, 0), amount: matching.reduce((sum, row) => sum + row.amount, 0) }
  })

/**
 * Dealer statuses the list can filter on. BE PaymentRequestFilter.status takes one stored status, so Under review (evidence
 * submitted + rejected) cannot be filtered yet (docs/be-missing-for-review.md). // PENDING
 */
export const DEALER_FILTERABLE_PAYMENT_STATUSES: readonly Exclude<DealerPaymentStatus, 'UNDER_REVIEW'>[] = ['WAITING_EVIDENCE', 'CONFIRMED', 'CANCELLED']

export const PAYMENT_STATUS_TONE: Record<PaymentRequestStatus | DealerPaymentStatus, StatusTone> = {
  WAITING_EVIDENCE: 'warning', EVIDENCE_SUBMITTED: 'info', UNDER_REVIEW: 'info', CONFIRMED: 'success', REJECTED: 'danger', CANCELLED: 'neutral',
}
export const APPROVAL_STATUS_TONE: Record<ApprovalRequestStatus, StatusTone> = { PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger', CLOSED: 'neutral' }

/** Not confirmed yet: listed apart on the debt detail and never deducted from the debt (UC-SL-06, GBR-SL-26). */
export const PAYMENT_PENDING_STATUSES: readonly PaymentRequestStatus[] = ['WAITING_EVIDENCE', 'EVIDENCE_SUBMITTED', 'REJECTED']

/** Submitting evidence and cancelling are allowed only in these statuses (GBR-SL-20, GBR-SL-21, GBR-SL-22). */
export const PAYMENT_ACTION_STATUSES: readonly PaymentRequestStatus[] = ['WAITING_EVIDENCE', 'REJECTED']

/** GBR-SL-19 / GBR-DE-08: keyword ≤ 100 characters. */
export const PAYMENT_KEYWORD_MAX = 100
/** GBR-SL-13: whole VND, greater than 0, at most 999,999,999,999. */
export const PAYMENT_AMOUNT_MAX = 999_999_999_999
/**
 * payment_request.note (GBR-SL-14). Chốt 19/11: 500, because a transfer that also pays commercial goods writes its total here.
 * PENDING: DB V11 (develop 08cdec4) still has VARCHAR(255); raise to 500 when the BE migration lands.
 */
export const PAYMENT_NOTE_MAX = 255
/** GBR-SL-21 / GBR-SL-22: reject and cancel reasons ≤ 255 (payment_request.reject_reason); bank reference ≤ 50. */
export const PAYMENT_REASON_MAX = 255
export const BANK_REFERENCE_MAX = 50
/** GBR-SL-21: receipt files JPG / PNG / PDF, 1 to 5 files, ≤ 5 MB each. */
export const EVIDENCE_FILE_TYPES = ['image/jpeg', 'image/png', 'application/pdf'] as const
export const EVIDENCE_MAX_FILES = 5
/** Per file; below the attachment ceiling of DB V11 (ATTACHMENT_MAX_BYTES, 10MB). */
export const EVIDENCE_MAX_BYTES = Math.min(5 * 1024 * 1024, ATTACHMENT_MAX_BYTES)

/** GBR-SL-25: reason of a credit limit request ≤ 500. */
export const CREDIT_LIMIT_REASON_MAX = 500
/** Reason of a discount request: GBR-SL-32 gives no limit; same as the credit limit request. // PENDING */
export const DISCOUNT_REASON_MAX = 500
