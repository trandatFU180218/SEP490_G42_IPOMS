import type { PageParams } from './api/common'
import type { OrderStatus } from './order'

/** Branch of the logged-in dealer (UC-DE-06/07). Branches are created by the Sales in charge; the dealer only views them. */
export type BranchStatus = 'ACTIVE' | 'INACTIVE'

export interface BranchResponse {
  /** Optimistic lock (DB V11 `version`): send it back when changing the record; a stale one gets 409. */
  version?: number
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
 * Payments are allocated to the head office's delivered orders (file 00 §6), not shown per branch here.
 */
export interface BranchOrderSummaryResponse {
  totalOrders: number
  byStatus: { status: OrderStatus; count: number }[]
  retailTotal: number
}

/**
 * Credit status, calculated by the server and never stored (file 00 §6): Overdue (≥ 1 overdue order) → Over limit →
 * Near limit (credit used ≥ CREDIT_WARNING_PERCENT of the limit) → Normal. No "Bad debt" / "Overdue > 3 months" any more.
 */
export type CreditStatus = 'NORMAL' | 'NEAR_LIMIT' | 'OVER_LIMIT'

/** Code status of the dealer code: provisional "TMP" + 5 digits until the Accountant verifies it (Verify Dealer Code). */
export type DealerCodeStatus = 'TO_VERIFY' | 'VERIFIED'

/**
 * Credit status of the dealer (UC-DE-05 for the Head Office; staff roles too). Figures of constants/creditRules.ts
 * `creditFigures`: debt per delivered order, payments allocated FIFO, the rest a prepayment. Pending payments are listed
 * apart and never deducted.
 */
export interface CreditStatusResponse {
  dealerId: number
  creditLimit: number
  /** Payment term in force (the dealer's own, or the default). */
  paymentTermDays: number
  currentDebt: number
  /** Submitted orders not delivered yet (not Draft, On Hold – Credit, Returned, Rejected, Cancelled). */
  openOrders: number
  /** currentDebt + openOrders */
  creditUsed: number
  /** creditLimit − creditUsed; can be negative. */
  availableCredit: number
  /** Confirmed money not allocated to an order yet. */
  prepayment: number
  /** Payment requests not confirmed yet (waiting for evidence / evidence submitted / rejected); never deducted. */
  pendingPayments: number
  overdueCount: number
  overdueAmount: number
  dueSoonCount?: number
  dueSoonAmount?: number
  status: CreditStatus
  /** Staff roles only; null for the dealer account. */
  breakdown?: DebtBreakdown | null
}

// ---------------------------------------------------------------------------------------------------------------
// Dealer management by the Sales in charge (UC-SL-01…06), read and updated by the Accountant, read by the Director.

/** Dealer account status (UC-SL-01): Pending Approval = discount above the maximum, waiting for the Director (GBR-SL-08). */
export type DealerAccountStatus = 'ACTIVE' | 'PENDING_APPROVAL' | 'REJECTED' | 'INACTIVE'

/**
 * Row of GET /dealers (UC-SL-01 assigned dealers, UC-SL-05 dealer debt list, View Dealer List of the Accountant / Director):
 * profile + debt figures calculated at load time. One list for every screen, each showing its own columns.
 */
export interface DealerSummaryResponse {
  id: number
  /** dealer.created_at; null when the server does not send it (BE THIẾU FIELD). */
  createdAt?: string | null
  dealerCode: string
  codeStatus: DealerCodeStatus
  dealerName: string
  taxCode: string | null
  /** dealer.contact_person / phone (DB V11 NOT NULL). */
  contactPerson: string
  phone: string
  branchCount: number
  status: DealerAccountStatus
  salesEmployeeId: number | null
  salesName: string | null
  creditLimit: number
  /** The dealer's own payment term; null = default (DEFAULT_PAYMENT_TERM_DAYS parameter). */
  paymentTermDays: number | null
  currentDebt: number
  openOrders: number
  creditUsed: number
  /** creditLimit − creditUsed; can be negative. */
  availableCredit: number
  prepayment: number
  /** Payment requests not confirmed yet; never deducted. */
  pendingPayments: number
  overdueCount: number
  overdueAmount: number
  dueSoonCount?: number
  dueSoonAmount?: number
  creditStatus: CreditStatus
}

/** keyword = code, name, tax code or phone (≤ 100). */
export interface DealerFilter extends PageParams {
  keyword?: string
  status?: DealerAccountStatus
  /** Any of these statuses (sent comma separated); Verify Dealer Code leaves REJECTED out. */
  statuses?: DealerAccountStatus[]
  creditStatus?: CreditStatus
  overdueOnly?: boolean
  dueSoonOnly?: boolean
  codeStatus?: DealerCodeStatus
  /** Accountant / Director: dealers of one Sales in charge. */
  salesEmployeeId?: number
  /** dealerCode (default), availableCredit (lowest first, UC-SL-05) or createdAt (oldest first, Verify Dealer Code AC-14). */
  sort?: 'dealerCode' | 'availableCredit' | 'createdAt'
}

/** One Sales assignment of the dealer; endedAt null = current (employee_has_dealer.end_time). */
export interface SalesAssignment {
  /** sales_assignment.id: sent back as currentAssignmentId when reassigning (AC-04). */
  id: number
  salesEmployeeId: number
  salesName: string
  startedAt: string
  endedAt: string | null
  /** Reason of the change that opened this assignment; null for the first one. */
  reason: string | null
  assignedBy: string | null
}

/** Audit entry of the dealer (credit terms, Sales, code, status). Values are display text. */
export interface DealerHistoryEntry {
  at: string
  by: string
  action: 'CREATED' | 'CREDIT_TERMS' | 'SALES_REASSIGNED' | 'CODE_VERIFIED' | 'STATUS'
  field: string | null
  oldValue: string | null
  newValue: string | null
  reason: string | null
}

/** GET /dealers/{id}: dealer information of UC-SL-02 and View Dealer Detail. */
export interface DealerDetailResponse extends DealerSummaryResponse {
  /** UC-AC-14 step 8: who verified the code and when; null while To verify or for codes verified before init-db 18. */
  verifiedBy: string | null
  verifiedAt: string | null
  debtNote?: string | null
  /** Update Dealer Credit Terms response only: orders auto-released after a limit increase (GBR-AC-16, MSG-AC-42). */
  releasedOrderCodes?: string[] | null
  address: string
  email: string | null
  discountPercent: number
  /** TODO(BE-V11): no dealer.discount_note column in DB V11 (gap B20). */
  discountNote: string | null
  createdBy: string | null
  createdAt: string | null
  /** Login account of the head office: enabled, or locked while Pending Approval / Rejected (GBR-SL-07). */
  loginLocked: boolean
  /** Permitted maximum discount (system parameter, default 65%) shown on the discount request form (UC-SL-14). */
  maxDiscountPercent: number
  /** Business registration image for Verify Dealer Code; null when none was attached. */
  /** TODO(BE-V11): no column; attachment has no dealer owner in DB V11 (gap B20). */
  businessLicenseUrl: string | null
  /** Optimistic lock for Update Dealer Credit Terms (409 when someone else saved first). */
  version: number
  salesAssignments: SalesAssignment[]
  history: DealerHistoryEntry[]
}

/** GET /dealers/creation-defaults: values shown read-only on the Create Dealer form (GBR-SL-02, GBR-SL-04). */
export interface DealerCreationDefaults {
  dealerCode: string
  /** Credit limit of a new dealer (set later by the Accountant) // PENDING. */
  defaultCreditLimit: number
  defaultPaymentTermDays: number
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
}

/** POST /dealers record (DealerCreatedResponse, develop 20d264d): what the screen shows after creating a dealer. */
export interface DealerCreated {
  id: number
  dealerCode: string
  email: string
  status: DealerAccountStatus
}

/** Created dealer or branch; `emailSent` = false → MSG-SL-08 (login information could not be sent). */
export interface CreatedAccountResponse<T> {
  record: T
  emailSent: boolean
  /**
   * Nhóm chốt 25/11: IPOMS sends no e-mail; the temporary password of the new login, shown once to the Sales. Null when the
   * account is not usable yet (dealer waiting for the Director) or while the BE still e-mails it (BE THIẾU FIELD).
   */
  temporaryPassword?: string | null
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

/** A delivered order that still owes money (constants/creditRules DebtOrderFigure). */
export interface DebtOrderRow {
  orderId: number
  orderCode: string | null
  branchName: string | null
  /** yyyy-MM-dd */
  deliveredDate: string
  /** yyyy-MM-dd */
  dueDate: string
  total: number
  allocated: number
  remaining: number
  overdueDays: number
  dueSoon?: boolean
}

/** A Confirmed payment and the orders it paid (FIFO); `unallocated` is what stays as prepayment. */
export interface DebtPaymentRow {
  requestId: number
  requestCode: string
  receivedDate: string
  amount: number
  /**
   * payment_allocation rows of this payment (DB V11: payment_request_id, rx_order_id, amount, allocated_at) plus the order
   * code. Shown as the backend returns them; the FE never recomputes FIFO once connected (the mock does).
   */
  allocations: { paymentRequestId: number; rxOrderId: number; orderCode: string | null; amount: number; allocatedAt: string | null }[]
  unallocated: number
}

/** How the debt is made up (staff roles), added to GET /dealers/{id}/credit-status. */
/** Submitted order not delivered yet, counted in "open orders" (not Draft, On Hold – Credit, Returned, Rejected, Cancelled). */
export interface OpenOrderRow {
  orderId: number
  orderCode: string | null
  branchName: string | null
  status: import('./order').OrderStatus
  total: number
}

export interface DebtBreakdown {
  orders: DebtOrderRow[]
  /** Open orders (AC-02 debt tab); optional until the backend sends them. */
  openOrders?: OpenOrderRow[]
  payments: DebtPaymentRow[]
  pendingPayments: number
  prepayment: number
}

/**
 * PUT /dealers/{id}/verify-code (Verify Dealer Code, AC-14 bản 15; GBR-AC-14): official code from the sales software,
 * digits only, ≤ 10, unique among dealers (409 DUPLICATE_RESOURCE). Code status → Verified; orders keep their codes.
 */
export interface VerifyDealerCodeRequest {
  officialCode: string
  version: number
}

/**
 * PUT /dealers/{id}/credit-terms (Update Dealer Credit Terms, AC-03 bản 15; GBR-AC-04): Active dealer only. creditLimit whole
 * VND within MIN_CREDIT_LIMIT…MAX_CREDIT_LIMIT (dealer.credit_limit); paymentTermDays 1–365 or null = default term
 * (dealer.payment_term_days); at least one of them changed (MSG-AC-04); reason required, ≤ 500 (kept in the audit / history).
 */
export interface UpdateCreditTermsRequest {
  debtNote?: string
  creditLimit: number
  paymentTermDays: number | null
  reason: string
  version?: number
}

/**
 * POST /dealers/{id}/sales-assignment (Reassign Sales in Charge, AC-04 bản 15; GBR-AC-05): Active or Pending Approval dealer;
 * new Sales active, Sales role, not the current one; reason required, ≤ 255 (sales_assignment.reason VARCHAR(255)).
 * Ends the current sales_assignment and starts the new one at the same moment.
 */
export interface ReassignSalesRequest {
  salesEmployeeId: number
  reason: string
  version?: number
  /** Assignment current when the form opened (null: none); another reassignment since → 409 STALE_DATA (MSG-AC-09). */
  currentAssignmentId: number | null
}
