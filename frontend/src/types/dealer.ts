import type { PageParams } from './api'
import type { OrderStatus } from './order'

/** Branch of the logged-in dealer (UC-DE-06/07). Branches are created by the Sales in charge; the dealer only views them. */
export type BranchStatus = 'ACTIVE' | 'INACTIVE'

export interface BranchResponse {
  id: number
  branchCode: string
  branchName: string
  deliveryAddress: string
  receiverName: string | null
  phone: string | null
  email: string | null
  status: BranchStatus
  /** User name of the branch login account (Branch information tab); null when no account exists yet. */
  loginUsername: string | null
}

/** GBR-DE-06: keyword = branch code or name, partial, case-insensitive, ≤ 100; filter status; sorted by code. */
export interface BranchFilter extends PageParams {
  keyword?: string
  status?: BranchStatus
  /** Sales: branches of one assigned dealer (UC-SL-02 Branches tab). Ignored for a dealer account. */
  dealerId?: number
}

/**
 * "Order summary" tab (GBR-DE-07): submitted orders of the branch (drafts not counted) by status and the retail total.
 * No paid amount: payments are not allocated to orders (GBR-CM-25, file 00 §6).
 */
export interface BranchOrderSummaryResponse {
  totalOrders: number
  byStatus: { status: OrderStatus; count: number }[]
  retailTotal: number
}

/** GBR-DE-05: credit status values, calculated by the server. */
export type CreditStatus = 'NORMAL' | 'NEAR_LIMIT' | 'OVER_LIMIT' | 'OVERDUE' | 'BAD_DEBT'

/** Credit status of the dealer (UC-DE-05), Head Office only (GBR-DE-04). Pending payments are listed apart, never deducted. */
export interface CreditStatusResponse {
  dealerId: number
  creditLimit: number
  currentDebt: number
  /** creditLimit − currentDebt; can be negative. */
  availableCredit: number
  overdueOver3Months: number
  status: CreditStatus
  /** yyyy-MM-dd of the last debt import; null when no balance has been imported yet (MSG-DE-11). */
  lastCutoffDate: string | null
  /** The last import shows an overdue amount or a warning: the debt warning stays visible (MSG-DE-12). */
  debtWarning: boolean
  /** Staff roles only (UC-SL-06); null for the dealer account. */
  breakdown?: DebtBreakdown | null
}

// ---------------------------------------------------------------------------------------------------------------
// Dealer management by the Sales in charge (UC-SL-01…06). Also read later by the Accountant / Director (UC-AC-01…).

/** Dealer account status (UC-SL-01): Pending Approval = discount above the maximum, waiting for the Director (GBR-SL-08). */
export type DealerAccountStatus = 'ACTIVE' | 'PENDING_APPROVAL' | 'REJECTED' | 'INACTIVE'

/** Credit tier (A/B/C): the credit limit of a dealer is the limit of its tier (GBR-SL-11). Set by the Accountant. */
export interface DealerTier {
  code: string
  /** 1 = lowest. A tier request must ask for a higher rank (GBR-SL-25). */
  rank: number
  creditLimit: number
  /** Tier given to a new dealer (system setting). */
  isDefault: boolean
}

/**
 * Row of GET /dealers (UC-SL-01 assigned dealers, UC-SL-05 dealer debt list): profile + debt figures calculated at load
 * time (GBR-SL-26). One list for both screens, each showing its own columns.
 */
export interface DealerSummaryResponse {
  id: number
  dealerCode: string
  /** Provisional code until the Accountant verifies it on the sales software (UC-AC-16). */
  codeVerified: boolean
  dealerName: string
  taxCode: string
  contactPerson: string | null
  phone: string | null
  branchCount: number
  status: DealerAccountStatus
  tierCode: string
  creditLimit: number
  currentDebt: number
  /** creditLimit − currentDebt; can be negative. */
  availableCredit: number
  /** Remaining debt overdue more than 3 months (GBR-SL-26). */
  overdueOver3Months: number
  /** Payment requests not confirmed yet (waiting for evidence / evidence submitted); never deducted. */
  pendingPayments: number
  creditStatus: CreditStatus
  /** Stays on while the last import shows an overdue amount or a warning (GBR-SL-27). */
  debtWarning: boolean
  lastCutoffDate: string | null
}

/** GBR-CM-21 / GBR-SL-28: keyword = code, name, tax code or phone (≤ 100). */
export interface DealerFilter extends PageParams {
  keyword?: string
  status?: DealerAccountStatus
  creditStatus?: CreditStatus
  debtWarningOnly?: boolean
  /** dealerCode (default, UC-SL-01) or availableCredit (lowest first, UC-SL-05). */
  sort?: 'dealerCode' | 'availableCredit'
}

/** GET /dealers/{id}: dealer information tab of UC-SL-02. */
export interface DealerDetailResponse extends DealerSummaryResponse {
  address: string
  email: string | null
  discountPercent: number
  discountNote: string | null
  salesName: string | null
  createdBy: string | null
  createdAt: string | null
  /** Login account of the head office: enabled, or locked while Pending Approval / Rejected (GBR-SL-07). */
  loginLocked: boolean
  /** Permitted maximum discount (system parameter, default 65%) shown on the discount request form (UC-SL-14). */
  maxDiscountPercent: number
}

/** GET /dealers/creation-defaults: values shown read-only on the Create Dealer form (GBR-SL-02, GBR-SL-04, GBR-SL-11). */
export interface DealerCreationDefaults {
  dealerCode: string
  defaultTier: DealerTier
  /** Permitted maximum discount, system parameter (default 65%). */
  maxDiscountPercent: number
}

/** POST /dealers (UC-SL-03). Required fields and formats: GBR-SL-03; discount: GBR-SL-04. */
export interface CreateDealerRequest {
  dealerName: string
  taxCode: string
  address: string
  contactPerson: string
  phone: string
  email: string
  discountPercent: number
  discountNote?: string
  /** Required when the discount is above the maximum: the account waits for the Director (flow 9.1). */
  overMaxReason?: string
  /** The user confirmed MSG-SL-05 (similar dealer by phone or name + address). */
  confirmSimilar?: boolean
}

/** Created dealer or branch; `emailSent` = false → MSG-SL-08 (login information could not be sent). */
export interface CreatedAccountResponse<T> {
  record: T
  emailSent: boolean
}

/** POST /branches (UC-SL-04). Same formats as the dealer (GBR-SL-05). */
export interface CreateBranchRequest {
  dealerId: number
  branchName: string
  deliveryAddress: string
  receiverName: string
  phone: string
  email: string
}

/** Debt movements of the current period (UC-SL-06), added to GET /dealers/{id}/credit-status for staff roles. */
export interface DebtBreakdown {
  debtAtCutoff: number
  shippedAfterCutoff: number
  confirmedAfterCutoff: number
  pendingPayments: number
  orders: { orderId: number; orderCode: string; branchName: string | null; shippedDate: string; wholesaleTotal: number }[]
  payments: { requestId: number; requestCode: string; receivedDate: string; amount: number }[]
}
