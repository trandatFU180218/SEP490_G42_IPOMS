import type { StatusTone } from '@/components/common/StatusBadge'
import type { CreditStatus, DealerAccountStatus, DealerCodeStatus } from '@/types/dealer'

/** Dealer and branch rules (GBR-SL-03…06). The server checks them again; these only give early feedback on the form. */
export const TAX_CODE_PATTERN = /^(\d{10}|\d{13})$/
export const PHONE_PATTERN = /^0\d{9}$/
export const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
/** Text fields of a dealer / branch and the special discount note: ≤ 255 characters unless DEALER_FIELD_MAX says less. */
export const DEALER_TEXT_MAX = 255
/** VARCHAR lengths of DB V11 dealer / branch columns (name 150, contact_person / receiver_name / email 100, phone 15, tax_code 13). */
export const DEALER_FIELD_MAX: Readonly<Record<string, number>> = {
  dealerName: 150, branchName: 150, taxCode: 13, address: 255, deliveryAddress: 255, contactPerson: 100, receiverName: 100, phone: 15, email: 100,
}
export const dealerFieldMax = (field: string) => DEALER_FIELD_MAX[field] ?? DEALER_TEXT_MAX
/** GBR-CM-21: list keyword ≤ 100 characters. */
export const DEALER_KEYWORD_MAX = 100

export const CREDIT_STATUSES: readonly CreditStatus[] = ['NORMAL', 'NEAR_LIMIT', 'OVER_LIMIT']
export const DEALER_STATUSES: readonly DealerAccountStatus[] = ['ACTIVE', 'PENDING_APPROVAL', 'REJECTED', 'INACTIVE']

export const CREDIT_STATUS_TONE: Record<CreditStatus, StatusTone> = { NORMAL: 'success', NEAR_LIMIT: 'warning', OVER_LIMIT: 'danger' }
export const DEALER_STATUS_TONE: Record<DealerAccountStatus, StatusTone> = { ACTIVE: 'success', PENDING_APPROVAL: 'warning', REJECTED: 'danger', INACTIVE: 'neutral' }

/** UC-SL-02 step 5.1: payment, credit limit and discount requests only for an Active dealer; new branches also while Pending Approval (GBR-SL-05). */
export const canRequestFor = (status: DealerAccountStatus) => status === 'ACTIVE'
export const canAddBranch = (status: DealerAccountStatus) => status === 'ACTIVE' || status === 'PENDING_APPROVAL'

/** GBR-AC-14 (Verify Dealer Code): official code from the sales software, digits only, ≤ 10 (dealer_code VARCHAR(20) holds it). */
export const OFFICIAL_DEALER_CODE_MAX = 10
export const OFFICIAL_DEALER_CODE_PATTERN = /^\d{1,10}$/
/** UC-AC-14: a provisional code is verified while the dealer is in force; a Rejected dealer is refused (409 DEALER_REJECTED, MSG-CM-24). */
export const VERIFIABLE_DEALER_STATUSES: readonly DealerAccountStatus[] = ['PENDING_APPROVAL', 'ACTIVE', 'INACTIVE']
/** Shows Verify Code (dealer detail, the dealer list tag) and allows saving on the Verify screen. */
export const canVerifyDealerCode = (dealer: { status: DealerAccountStatus; codeStatus: DealerCodeStatus }) =>
  dealer.codeStatus === 'TO_VERIFY' && VERIFIABLE_DEALER_STATUSES.includes(dealer.status)

/** Reassign Sales in Charge: reason ≤ 255 (DB V11 sales_assignment.reason VARCHAR(255); GBR-AC-05 said 500, the DB wins). */
export const SALES_REASSIGN_REASON_MAX = 255
