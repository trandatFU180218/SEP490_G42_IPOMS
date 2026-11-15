import type { ApprovalRequestResponse, ApprovalRequestStatus, ApprovalRequestType } from '@/types/finance'
import { parseFactoryDateTime } from './dateRules'

/**
 * Approval requests decided by the Director (Review Approval Request, Report 3 bản 15). Pure rules shared by the mock and
 * the screens (re-exported by domains/finance/constants/approvalPolicy.ts).
 */

export const APPROVAL_TYPES: readonly ApprovalRequestType[] = ['NEW_DEALER_TERMS', 'DEALER_DISCOUNT', 'ORDER_DISCOUNT', 'WARRANTY_PRICE']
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
