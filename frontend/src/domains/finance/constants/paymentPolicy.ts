import type { StatusTone } from '@/components/common/StatusBadge'
import type { ApprovalRequestStatus, DealerPaymentStatus, PaymentRequestStatus } from '@/types/finance'

/**
 * Payment request rules (Report 3 CR-07). The factory bank account comes from the system settings (GBR-SL-14), read with
 * GET /settings/factory-bank-account; never typed in a screen.
 */

/** Statuses in the order shown in the summary tiles and filters: Sales view (GBR-SL-18) and dealer view (GBR-DE-09). */
export const PAYMENT_REQUEST_STATUSES: readonly PaymentRequestStatus[] = ['WAITING_FOR_EVIDENCE', 'EVIDENCE_SUBMITTED', 'CONFIRMED', 'REJECTED', 'CANCELLED']
export const DEALER_PAYMENT_STATUSES: readonly DealerPaymentStatus[] = ['WAITING_FOR_EVIDENCE', 'UNDER_REVIEW', 'CONFIRMED', 'CANCELLED']

export const PAYMENT_STATUS_TONE: Record<PaymentRequestStatus | DealerPaymentStatus, StatusTone> = {
  WAITING_FOR_EVIDENCE: 'warning', EVIDENCE_SUBMITTED: 'info', UNDER_REVIEW: 'info', CONFIRMED: 'success', REJECTED: 'danger', CANCELLED: 'neutral',
}
export const APPROVAL_STATUS_TONE: Record<ApprovalRequestStatus, StatusTone> = { PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger', CLOSED: 'neutral' }

/** Submitting evidence and cancelling are allowed only in these statuses (GBR-SL-20, GBR-SL-21, GBR-SL-22). */
export const PAYMENT_ACTION_STATUSES: readonly PaymentRequestStatus[] = ['WAITING_FOR_EVIDENCE', 'REJECTED']

/** GBR-SL-19 / GBR-DE-08: keyword ≤ 100 characters. */
export const PAYMENT_KEYWORD_MAX = 100
/** GBR-SL-13: whole VND, greater than 0, at most 999,999,999,999. */
export const PAYMENT_AMOUNT_MAX = 999_999_999_999
/** GBR-SL-14 / GBR-SL-21 / GBR-SL-22: note and reason ≤ 255; bank reference ≤ 50. */
export const PAYMENT_NOTE_MAX = 255
export const BANK_REFERENCE_MAX = 50
/** GBR-SL-21: receipt files JPG / PNG / PDF, 1 to 5 files, ≤ 5 MB each. */
export const EVIDENCE_FILE_TYPES = ['image/jpeg', 'image/png', 'application/pdf'] as const
export const EVIDENCE_MAX_FILES = 5
export const EVIDENCE_MAX_BYTES = 5 * 1024 * 1024

/** GBR-SL-25: reason of a tier request ≤ 500. */
export const TIER_REASON_MAX = 500
/** Reason of a discount request: GBR-SL-32 gives no limit; same as the tier request. // PENDING */
export const DISCOUNT_REASON_MAX = 500
