/**
 * Enums of the dealer domain (one file per domain, docs/api-wiring-guide.md § Enum). Values are the backend enum names
 * (vn.ipoms.entity.enums) = DB V11 CHECK values; labels come from locales/<lang>/*.json, never from these codes.
 */
import type { BranchStatus, DealerCodeStatus } from '@/types/dealer'

export { CREDIT_STATUSES, DEALER_STATUSES } from './dealerPolicy'

/** dealer.code_status (backend DealerCodeStatus). */
export const DEALER_CODE_STATUSES = ['TO_VERIFY', 'VERIFIED'] as const satisfies readonly DealerCodeStatus[]
/** branch.status (backend ActiveStatus). */
export const BRANCH_STATUSES = ['ACTIVE', 'INACTIVE'] as const satisfies readonly BranchStatus[]
