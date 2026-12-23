import type { ApprovalRequestResponse, ApprovalRequestStatus, ApprovalRequestType, CreditRequestType } from '@/types/finance'
import { parseFactoryDateTime } from './dateRules'

/**
 * Approval requests decided by the Director (Review Approval Request, Report 3 bản 15). Pure rules shared by the mock and
 * the screens (re-exported by domains/finance/constants/approvalPolicy.ts).
 */

/** Types the Director filters by. WARRANTY_PRICE is no longer created; its old rows still show, labelled "Other". */
export const APPROVAL_TYPES = ['NEW_DEALER_TERMS', 'DEALER_DISCOUNT', 'ORDER_DISCOUNT'] as const satisfies readonly ApprovalRequestType[]
export const APPROVAL_STATUSES: readonly ApprovalRequestStatus[] = ['PENDING', 'APPROVED', 'REJECTED', 'CLOSED']
/** Decision note (approve) and reason (reject). */
export const APPROVAL_REASON_MAX = 500
/** Recent requests of the dealer shown on the detail. */
export const RECENT_REQUESTS = 5

/** The first decision is final: only a Pending request can be decided (409 otherwise). */
export const canDecideApproval = (row: Pick<ApprovalRequestResponse, 'status'>) => row.status === 'PENDING'

/** Reason check of the decision dialog; i18n key (finance namespace) or null. */
export function decisionError(decision: 'APPROVE' | 'REJECT', text: string): string | null {
  const value = text.trim()
  if (decision === 'REJECT' && !value) return 'approvals.validation.reasonRequired'
  if (value.length > APPROVAL_REASON_MAX) return 'approvals.validation.reasonTooLong'
  return null
}

/** Whole hours a Pending request has been waiting (shown as days + hours). */
export function waitingHours(requestedAt: string, now = Date.now()): number {
  // DATETIME without zone is Vietnam time (dateRules.ts), whatever the browser zone.
  return Math.max(0, Math.floor((now - parseFactoryDateTime(requestedAt).getTime()) / 3_600_000))
}

/**
 * Requested value and company standard of a request, as numbers, for the 2-column comparison.
 * Discounts in %, warranty prices in VND per eye.
 */
export function requestedVsStandard(row: Pick<ApprovalRequestResponse, 'type' | 'requestedDiscount' | 'currentDiscount' | 'maxDiscount' | 'warranty'>):
  { unit: 'PERCENT' | 'VND_PER_EYE'; requested: number | null; standard: number | null } {
  if (row.type === 'WARRANTY_PRICE') return { unit: 'VND_PER_EYE', requested: row.warranty?.requestedPrice ?? null, standard: row.warranty?.standardPrice ?? null }
  // New dealer terms and order discount are compared with the permitted maximum; a dealer discount change with the current discount.
  return { unit: 'PERCENT', requested: row.requestedDiscount, standard: row.type === 'DEALER_DISCOUNT' ? row.currentDiscount : row.maxDiscount }
}

// ---- Credit requests (Review Credit Request: Accountant or Director, GBR-AC-04, GBR-AC-08) ------------------------

/** credit_request.request_type (DB V11). No tier (10/11). */
export const CREDIT_REQUEST_TYPES: readonly CreditRequestType[] = ['RELEASE_HELD_ORDER', 'RAISE_LIMIT']
/** Keyword of the Credit Request List (request code, order code, dealer code or name), MSG-CM-08. */
export const CREDIT_KEYWORD_MAX = 100

/**
 * Checks of the credit decision dialog; i18n keys (finance namespace) by field, empty when valid. Reject: reason required.
 * Approve a raise: the approved limit is a whole VND number within MIN_CREDIT_LIMIT…MAX_CREDIT_LIMIT (DB V11 dealer.credit_limit
 * comment, DR-20; GBR-AC-04 says 0…999,999,999,999, the narrower DB range is used). Note / reason ≤ 500.
 */
export function creditDecisionErrors(input: {
  decision: 'APPROVE' | 'REJECT'; type: CreditRequestType; text: string; approvedLimit: string; min: number; max: number
}): { text?: string; approvedLimit?: string } {
  const errors: { text?: string; approvedLimit?: string } = {}
  const text = decisionError(input.decision, input.text)
  if (text) errors.text = text
  if (input.decision === 'APPROVE' && input.type === 'RAISE_LIMIT') {
    const raw = input.approvedLimit.trim()
    const value = Number(raw)
    if (!raw) errors.approvedLimit = 'credit.validation.limitRequired'
    else if (!/^\d+$/.test(raw) || !Number.isSafeInteger(value)) errors.approvedLimit = 'credit.validation.limitWhole'
    else if (value < input.min || value > input.max) errors.approvedLimit = 'credit.validation.limitRange'
  }
  return errors
}

/** Amount column of the Credit Request List: order total of a release, proposed limit of a raise (AC-05 bản 15). */
export const creditAmount = (row: { type: CreditRequestType; heldOrder: { total: number } | null; proposedLimit: number | null }): number | null =>
  row.type === 'RELEASE_HELD_ORDER' ? row.heldOrder?.total ?? null : row.proposedLimit
