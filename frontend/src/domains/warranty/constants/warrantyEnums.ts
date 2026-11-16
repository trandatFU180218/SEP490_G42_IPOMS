/**
 * Enums of the warranty domain (one file per domain, docs/api-wiring-guide.md § Enum). Values are the backend enum names
 * (vn.ipoms.entity.enums) = DB V11 CHECK values; labels come from locales/<lang>/*.json, never from these codes.
 */
import type { OldLensStatus, PricingType, WarrantyEye } from '@/types/warranty'

export { WARRANTY_PROCESSING, WARRANTY_REQUEST_STATUS, WARRANTY_RESULT } from '@/types/warranty'
export { DEFECT_GROUP_CODES, WARRANTY_RESULTS } from '@/constants/warrantyRules'

/** warranty_request.old_lens_status (backend OldLensStatus). */
export const OLD_LENS_STATUSES = ['NOT_SENT', 'WILL_BE_SENT', 'WAITING_RETURN', 'SENT_BACK', 'RECEIVED_AT_LAB'] as const satisfies readonly OldLensStatus[]
/** warranty_request.eye (backend WarrantyEye). */
export const WARRANTY_EYES = ['R', 'L', 'BOTH'] as const satisfies readonly WarrantyEye[]
/** warranty price type (backend WarrantyPriceType). */
export const WARRANTY_PRICE_TYPES = ['STANDARD', 'PREFERENTIAL'] as const satisfies readonly PricingType[]
/** warranty_ticket.source (backend WarrantyTicketSource). */
export const WARRANTY_TICKET_SOURCES = ['AUTO', 'MANUAL'] as const
/** production_job.attempt_type (backend AttemptType). */
export const ATTEMPT_TYPES = ['ORIGINAL', 'REMAKE', 'WARRANTY_REMAKE'] as const
