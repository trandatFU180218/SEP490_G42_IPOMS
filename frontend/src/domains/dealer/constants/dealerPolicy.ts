import type { StatusTone } from '@/components/common/StatusBadge'
import type { CreditStatus, DealerAccountStatus } from '@/types/dealer'

/** Dealer and branch rules (GBR-SL-03…06). The server checks them again; these only give early feedback on the form. */
export const TAX_CODE_PATTERN = /^(\d{10}|\d{13})$/
export const PHONE_PATTERN = /^0\d{9}$/
export const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
/** Text fields of a dealer / branch and the special discount note: ≤ 255 characters. */
export const DEALER_TEXT_MAX = 255
/** GBR-CM-21: list keyword ≤ 100 characters. */
export const DEALER_KEYWORD_MAX = 100

export const CREDIT_STATUSES: readonly CreditStatus[] = ['NORMAL', 'NEAR_LIMIT', 'OVER_LIMIT', 'OVERDUE', 'BAD_DEBT']
export const DEALER_STATUSES: readonly DealerAccountStatus[] = ['ACTIVE', 'PENDING_APPROVAL', 'REJECTED', 'INACTIVE']

export const CREDIT_STATUS_TONE: Record<CreditStatus, StatusTone> = { NORMAL: 'success', NEAR_LIMIT: 'warning', OVER_LIMIT: 'danger', OVERDUE: 'danger', BAD_DEBT: 'danger' }
export const DEALER_STATUS_TONE: Record<DealerAccountStatus, StatusTone> = { ACTIVE: 'success', PENDING_APPROVAL: 'warning', REJECTED: 'danger', INACTIVE: 'neutral' }

/** UC-SL-02 step 5.1: payment, tier and discount requests only for an Active dealer; new branches also while Pending Approval (GBR-SL-05). */
export const canRequestFor = (status: DealerAccountStatus) => status === 'ACTIVE'
export const canAddBranch = (status: DealerAccountStatus) => status === 'ACTIVE' || status === 'PENDING_APPROVAL'
