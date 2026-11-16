/**
 * Enums of the finance domain (one file per domain, docs/api-wiring-guide.md § Enum). Values are the backend enum names
 * (vn.ipoms.entity.enums) = DB V11 CHECK values; labels come from locales/<lang>/*.json, never from these codes.
 */
import type { CreditRequestType } from '@/types/finance'

export { PAYMENT_REQUEST_STATUSES, DEALER_PAYMENT_STATUSES } from './paymentPolicy'
export { APPROVAL_STATUSES, APPROVAL_TYPES } from '@/constants/approvalRules'

/** credit_request.request_type (backend CreditRequestType). */
export const CREDIT_REQUEST_TYPES = ['RELEASE_HELD_ORDER', 'RAISE_LIMIT'] as const satisfies readonly CreditRequestType[]
