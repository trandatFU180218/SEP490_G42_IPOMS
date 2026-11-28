import database from '@/data/mock-data.json'
import { factoryDateTime, factoryYearMonth } from '@/constants/dateRules'
import {
  CLOSES_ORDER_REQUESTS, isOpenOrder, previewAllocation, creditLimitMax, creditLimitMin, defaultPaymentTermDays, newDealerCreditLimit, creditFigures, effectiveTerm, factoryDate, holdsForCredit, warnsForCredit,
  type CreditFigures, type DebtOrder,
} from '@/constants/creditRules'
import { APPROVAL_TYPES, CREDIT_KEYWORD_MAX, CREDIT_REQUEST_TYPES, creditDecisionErrors, decisionError } from '@/constants/approvalRules'
import { salesDiscountMax } from '@/constants/orderRules'
import type { DealerResponse } from '@/types/api'
import type { PageResponse } from '@/types/api'
import type {
  BranchOrderSummaryResponse, BranchResponse, BranchStatus, CreateBranchRequest, CreateDealerRequest, CreatedAccountResponse, CreditStatusResponse,
  DealerCreationDefaults, DealerDetailResponse, DealerSummaryResponse, DebtBreakdown,
} from '@/types/dealer'
import type {
  ApprovalRequestPageResponse, ApprovalRequestResponse, ApproveCreditRequest, ApproveRequest, CreditRequestPageResponse, CreateDiscountRequest, RejectRequest, CreatePaymentRequest, CreateCreditLimitRequest, CreditRequestResponse, CreditSnapshot, DealerPaymentStatus,
  ConfirmPaymentRequest, FactoryBankAccount, PaymentAllocationPreview, PaymentEvidence, PaymentRequestPageResponse, RejectPaymentRequest, PaymentRequestResponse, PaymentRequestStatus, SubmitEvidenceRequest,
} from '@/types/finance'
import type { OrderStatus, RxOrderSummaryResponse } from '@/types/order'
import {
  APPROVAL_REQUEST_SEED, CREDIT_REQUEST_SEED, DEALER_SEED, PAYMENT_SEED,
  type MockApprovalRequest, type MockBranch, type MockCreditRequest, type MockDealer, type MockPaymentRequest,
} from './mockFinanceSeed'
import { mockActiveSales } from './mockAdmin'
import { MockApiError, page, requireRole, type MockActor } from './mockShared'

/**
 * Dealer management and finance on `npm run dev:mock`:
 * - Dealer account (UC-DE-05…10): branches, credit status, payment requests of its own dealer; a Branch account gets 403 (GBR-DE-04).
 * - Sales (UC-SL-01…17): assigned dealers (salesEmployeeId = the Sales' employee id), create dealer / branch, debt,
 *   payment requests (create, evidence, cancel), credit limit and discount requests.
 * - Accountant / Director: every dealer.
 * Debt per delivered order with FIFO allocation of confirmed payments (constants/creditRules.ts, file 00 §6). The orders
 * come from the order mocks through `setDebtOrderSource` (mockAdapter), so this module does not import them.
 * Changes are kept in localStorage so they survive a reload; the backend remains the source of truth.
 */
interface State { dealers: MockDealer[]; paymentRequests: MockPaymentRequest[]; creditRequests: MockCreditRequest[]; approvalRequests: MockApprovalRequest[] }

const db = database as unknown as { settings: { factoryBankAccount: FactoryBankAccount | null } }
const accounts = database.accounts as { username: string; email: string; dealerId: number | null; branchId: number | null; employeeId: number | null; fullName: string }[]
const STORE = 'ipoms.mock.dealer-finance'
/** Bump when the seed changes: the stored state is then rebuilt. */
const SEED_VERSION = '12'

function load(): State {
  const seed = (): State => structuredClone({ dealers: DEALER_SEED, paymentRequests: PAYMENT_SEED, creditRequests: CREDIT_REQUEST_SEED, approvalRequests: APPROVAL_REQUEST_SEED })
  try {
    const saved = JSON.parse(localStorage.getItem(STORE) ?? 'null') as { version: string; state: State } | null
    if (saved?.version === SEED_VERSION) return saved.state
  } catch { /* storage unavailable: start from the seed */ }
  return seed()
}
let state = load()
function save() { try { localStorage.setItem(STORE, JSON.stringify({ version: SEED_VERSION, state })) } catch { /* ignore */ } }

const NOT_FOUND = () => new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
const FORBIDDEN = () => new MockApiError(403, 'FORBIDDEN', 'You do not have permission to perform this action.')
const invalid = (field: string, message: string) => new MockApiError(400, 'VALIDATION_FAILED', message, [{ field, message }])
const now = () => factoryDateTime()
const today = () => factoryDate(new Date())

// ---- Orders of every order mock -------------------------------------------------------------------------------

/** One commercial order as the debt rules need it, with its dealer. */
export type DebtOrderSource = DebtOrder & { dealerId: number }
let debtOrderSource: () => DebtOrderSource[] = () => []
/** Called once by mockAdapter: production seed orders + orders created on the RX form. */
export function setDebtOrderSource(source: () => DebtOrderSource[]) { debtOrderSource = source }

/**
 * What a decision of the Director changes in the other mocks (orders, warranty requests). Set once by mockAdapter so
 * this module does not import them.
 */
export interface ApprovalHooks {
  /** Current status and hold flags of an order; null when the order does not exist. */
  orderFlags(orderId: number): { status: OrderStatus; holdDiscount: boolean; holdCredit: boolean } | null
  /** Approve an order discount: remove the On Hold – Discount flag. */
  releaseDiscountHold(orderId: number): boolean
  /**
   * Reject an order discount: the order goes back to Returned for Clarification with the reason (shared returnOrder,
   * source DISCOUNT_REJECTED). `decidingApprovalId` = the request being decided, left for decideApproval to set Rejected.
   */
  returnOrder(orderId: number, reason: string, by: string, decidingApprovalId: number): boolean
  /** The warranty request still waits for a decision on its preferential price (Chargeable, proposal Pending). */
  warrantyPriceOpen(requestId: number): boolean
  /** Set the preferential proposal Approved (it becomes the remake price) or Rejected (standard price, PENDING). */
  decideWarrantyPrice(requestId: number, approved: boolean, by: string): boolean
  /** Order of a "Release held order" request, form or production order: status, hold flags and the detail facts. */
  creditOrderInfo(orderId: number): { status: OrderStatus; holdCredit: boolean; holdDiscount: boolean; branchName: string | null; submittedAt: string | null; pairCount: number } | null
  /** Credit request approved: remove On Hold – Credit (the order stays Pending; it enters the CS queue when no hold remains). */
  releaseCreditHold(orderId: number): boolean
  /** Credit request rejected: the order becomes Rejected with the reason (GBR-AC-08); its pending discount request closes. */
  rejectOrder(orderId: number, reason: string, by: string): boolean
}
let hooks: ApprovalHooks = {
  orderFlags: () => null, releaseDiscountHold: () => false, returnOrder: () => false, warrantyPriceOpen: () => false, decideWarrantyPrice: () => false,
  creditOrderInfo: () => null, releaseCreditHold: () => false, rejectOrder: () => false,
}
export function setApprovalHooks(value: ApprovalHooks) { hooks = value }

/**
 * A pending credit / order discount request is closed when its order is cancelled, returned or rejected (file 00 §6,
 * Review Approval Request (c): the Director's reject returns the order, which closes its credit request here).
 * A pending approval request is also closed when its dealer is inactive or its warranty request no longer waits.
 */
function closeOrderRequests(orders: DebtOrderSource[]) {
  const ended = new Map(orders.filter(order => CLOSES_ORDER_REQUESTS.includes(order.status)).map(order => [order.orderId, order.status]))
  let changed = false
  const close = (row: { status: string; closedReason: string | null }, orderId: number | undefined) => {
    const status = orderId === undefined ? undefined : ended.get(orderId)
    if (row.status !== 'PENDING' || !status) return
    Object.assign(row, { status: 'CLOSED', closedReason: CLOSED_REASON[status] ?? status })
    changed = true
  }
  state.creditRequests.forEach(row => close(row, row.heldOrder?.orderId))
  state.approvalRequests.filter(row => row.type === 'ORDER_DISCOUNT').forEach(row => close(row, row.order?.orderId))
  for (const row of state.approvalRequests.filter(item => item.status === 'PENDING')) {
    const dealer = state.dealers.find(item => item.id === row.dealerId)
    const reason = dealer?.status === 'INACTIVE' ? 'Đại lý đã ngừng hoạt động.'
      : row.type === 'WARRANTY_PRICE' && row.warranty && !hooks.warrantyPriceOpen(row.warranty.warrantyRequestId) ? 'Yêu cầu bảo hành không còn chờ duyệt giá.' : null
    if (reason) { Object.assign(row, { status: 'CLOSED', closedReason: reason }); changed = true }
  }
  if (changed) save()
}
/**
 * Closes at once the pending requests of an order that left the queue (returned, rejected, cancelled): its "Release held
 * order" credit request and its "Order discount" approval request, with the closed reason. Called by the order mocks in
 * the same call as the status change (BE: same transaction). `exceptApprovalId`: the request being decided right now.
 */
export function mockCloseOrderRequests(orderId: number, status: OrderStatus, exceptApprovalId?: number) {
  const reason = CLOSED_REASON[status] ?? status
  let changed = false
  for (const row of state.creditRequests) {
    if (row.status === 'PENDING' && row.heldOrder?.orderId === orderId) { Object.assign(row, { status: 'CLOSED', closedReason: reason }); changed = true }
  }
  for (const row of state.approvalRequests) {
    if (row.status === 'PENDING' && row.type === 'ORDER_DISCOUNT' && row.order?.orderId === orderId && row.id !== exceptApprovalId) {
      Object.assign(row, { status: 'CLOSED', closedReason: reason }); changed = true
    }
  }
  if (changed) save()
}
const CLOSED_REASON: Partial<Record<OrderStatus, string>> = { CANCELLED: 'Đơn đã bị huỷ.', RETURNED: 'Đơn đã bị trả về để làm rõ.' }

// ---- Scope -------------------------------------------------------------------------------------------------------

/** GBR-DE-04: only the Head Office account of a dealer; a Branch account is refused. Staff roles: null (not a dealer). */
function headOfficeDealer(actor: MockActor): number | null {
  if (!actor.roles.includes('DEALER')) return null
  if (actor.branchId != null || actor.dealerId == null) throw FORBIDDEN()
  return actor.dealerId
}
const isSales = (actor: MockActor) => actor.roles.includes('SALES')

/** Dealers the actor may read: own dealer (Head Office), assigned dealers (Sales, GBR-SL-01), all (Accountant, Director). */
function visibleDealers(actor: MockActor): MockDealer[] {
  const own = headOfficeDealer(actor)
  if (own != null) return state.dealers.filter(dealer => dealer.id === own)
  if (isSales(actor)) return state.dealers.filter(dealer => dealer.salesEmployeeId === actor.employeeId)
  requireRole(actor, 'ACCOUNTANT', 'DIRECTOR', 'ADMIN')
  return state.dealers
}
function findDealer(actor: MockActor, id: number): MockDealer {
  const dealer = visibleDealers(actor).find(item => item.id === id)
  // Another Sales' dealer answers like a missing one (MSG-CM-24).
  if (!dealer) throw NOT_FOUND()
  return dealer
}
/** Writes by the Sales: the dealer must still be assigned to them (MSG-CM-23 otherwise). */
function assignedDealer(actor: MockActor, id: number): MockDealer {
  requireRole(actor, 'SALES')
  const dealer = state.dealers.find(item => item.id === id)
  if (!dealer || dealer.salesEmployeeId !== actor.employeeId) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
  return dealer
}

// ---- Debt figures (file 00 §6) ------------------------------------------------------------------------------------

/**
 * Payments still on their way: waiting for evidence or evidence under review. A Rejected request is not counted: its
 * evidence was refused and nothing is expected until the Sales submits new evidence (it then becomes EVIDENCE_SUBMITTED).
 */
const PENDING_PAYMENT: readonly PaymentRequestStatus[] = ['WAITING_EVIDENCE', 'EVIDENCE_SUBMITTED']

function figures(dealer: MockDealer, orders = debtOrderSource()): CreditFigures & { pendingTotal: number } {
  const own = orders.filter(order => order.dealerId === dealer.id)
  const payments = state.paymentRequests.filter(row => row.dealerId === dealer.id && row.status === 'CONFIRMED' && row.receivedDate)
    .map(row => ({ paymentId: row.id, requestCode: row.requestCode, receivedDate: row.receivedDate!, amount: row.confirmedAmount ?? row.amount }))
  const pendingTotal = state.paymentRequests.filter(row => row.dealerId === dealer.id && PENDING_PAYMENT.includes(row.status)).reduce((sum, row) => sum + row.amount, 0)
  return { ...creditFigures({ creditLimit: dealer.creditLimit, paymentTermDays: dealer.paymentTermDays, orders: own, payments, today: today() }), pendingTotal }
}
const snapshotOf = (dealer: MockDealer, f = figures(dealer)): CreditSnapshot =>
  ({ creditLimit: f.creditLimit, currentDebt: f.currentDebt, openOrders: f.openOrders, creditUsed: f.creditUsed, availableCredit: f.availableCredit,
    overdueCount: f.overdueCount, overdueAmount: f.overdueAmount })

function breakdownOf(dealer: MockDealer, f: ReturnType<typeof figures>): DebtBreakdown {
  const codes = new Map(debtOrderSource().map(order => [order.orderId, order.orderCode]))
  const openOrders = debtOrderSource().filter(order => order.dealerId === dealer.id && isOpenOrder(order))
    .map(order => ({ orderId: order.orderId, orderCode: order.orderCode, branchName: order.branchName, status: order.status, total: order.total }))
  return {
    orders: f.debtOrders, openOrders, prepayment: f.prepayment, pendingPayments: f.pendingTotal,
    payments: state.paymentRequests.filter(row => row.dealerId === dealer.id && row.status === 'CONFIRMED').sort((a, b) => (a.receivedDate ?? '').localeCompare(b.receivedDate ?? ''))
      .map(row => {
        const allocations = f.allocations.filter(item => item.paymentRequestId === row.id)
          .map(item => ({ ...item, orderCode: codes.get(item.rxOrderId) ?? null, allocatedAt: row.confirmedAt }))
        const amount = row.confirmedAmount ?? row.amount
        return { requestId: row.id, requestCode: row.requestCode, receivedDate: row.receivedDate ?? '', amount, allocations, unallocated: amount - allocations.reduce((sum, item) => sum + item.amount, 0) }
      }),
  }
}

function toSummary(dealer: MockDealer, orders?: DebtOrderSource[]): DealerSummaryResponse {
  const f = figures(dealer, orders)
  return {
    id: dealer.id, dealerCode: dealer.dealerCode, codeStatus: dealer.codeStatus, dealerName: dealer.dealerName, taxCode: dealer.codeTax,
    contactPerson: dealer.contactPerson, phone: dealer.phone, branchCount: dealer.branches.length, status: dealer.status,
    salesEmployeeId: dealer.salesEmployeeId, salesName: dealer.salesName, creditLimit: dealer.creditLimit, paymentTermDays: dealer.paymentTermDays,
    currentDebt: f.currentDebt, openOrders: f.openOrders, creditUsed: f.creditUsed, availableCredit: f.availableCredit, prepayment: f.prepayment,
    pendingPayments: f.pendingTotal, overdueCount: f.overdueCount, overdueAmount: f.overdueAmount, creditStatus: f.status, createdAt: dealer.createdAt,
    dueSoonCount: f.dueSoonCount, dueSoonAmount: f.dueSoonAmount,
  }
}
function toDetail(dealer: MockDealer): DealerDetailResponse {
  return {
    ...toSummary(dealer), address: dealer.address, email: dealer.email, discountPercent: dealer.discountPercent, discountNote: dealer.discountNote,
    createdBy: dealer.createdBy, createdAt: dealer.createdAt, loginLocked: dealer.status !== 'ACTIVE', maxDiscountPercent: salesDiscountMax(),
    businessLicenseUrl: dealer.businessLicenseUrl, version: dealer.version, debtNote: dealer.debtNote ?? null,
    salesAssignments: dealer.salesAssignments, history: dealer.history,
  }
}

function toBranch(branch: MockBranch): BranchResponse {
  return {
    id: branch.id, branchCode: branch.branchCode, branchName: branch.nameBranch, deliveryAddress: branch.address,
    receiverName: branch.receiverName, phone: branch.contact || null, email: branch.email, status: branch.status as BranchStatus,
    loginUsername: accounts.find(account => account.branchId === branch.id)?.username ?? null,
  }
}

const keywordOf = (params: URLSearchParams) => {
  const keyword = (params.get('keyword') ?? '').trim().toLowerCase()
  if (keyword.length > 100) throw invalid('keyword', 'Keyword exceeds 100 characters.')
  return keyword
}
const has = (value: string | null | undefined, keyword: string) => (value ?? '').toLowerCase().includes(keyword)

function listDealers(params: URLSearchParams, actor: MockActor): PageResponse<DealerResponse> {
  const keyword = keywordOf(params)
  const status = params.get('status'), creditStatus = params.get('creditStatus'), codeStatus = params.get('codeStatus'), sales = params.get('salesEmployeeId')
  const orders = debtOrderSource()
  const rows = visibleDealers(actor).map(dealer => toSummary(dealer, orders))
    .filter(row => !keyword || has(row.dealerCode, keyword) || has(row.dealerName, keyword) || has(row.taxCode, keyword) || has(row.phone, keyword))
    .filter(row => (!status || row.status === status) && (!creditStatus || row.creditStatus === creditStatus) && (!codeStatus || row.codeStatus === codeStatus))
    .filter(row => params.get('overdueOnly') !== 'true' || row.overdueCount > 0)
    .filter(row => params.get('dueSoonOnly') !== 'true' || (row.dueSoonCount ?? 0) > 0)
    .filter(row => !sales || String(row.salesEmployeeId) === sales)
  if (params.get('sort') === 'availableCredit') rows.sort((a, b) => a.availableCredit - b.availableCredit || a.dealerCode.localeCompare(b.dealerCode))
  else if (params.get('sort') === 'createdAt') rows.sort((a, b) => (a.createdAt ?? '').localeCompare(b.createdAt ?? '') || a.id - b.id)
  else rows.sort((a, b) => a.dealerCode.localeCompare(b.dealerCode))
  // Backend DealerResponse (develop): name instead of dealerName, defaultDiscountPct; the other fields are kept by the FE.
  return page(rows.map(({ dealerName, ...row }): DealerResponse => ({ ...row, name: dealerName, defaultDiscountPct: state.dealers.find(dealer => dealer.id === row.id)?.discountPercent ?? null })), params)
}

// ---- Verify Dealer Code (AC-14 bản 15), Accountant -------------------------------------------------------------------

/** GBR-AC-14: official code = digits only, ≤ 10 (dealer_code VARCHAR(20) holds it), unique among dealers. */
const OFFICIAL_CODE = /^\d{1,10}$/
function verifyDealerCode(id: number, body: { dealerCode?: string; version?: number }, actor: MockActor): DealerDetailResponse {
  requireRole(actor, 'ACCOUNTANT')
  const dealer = state.dealers.find(item => item.id === id)
  if (!dealer) throw NOT_FOUND()
  if (body.version !== undefined && body.version !== dealer.version) throw new MockApiError(409, 'OPTIMISTIC_LOCK', 'The dealer was changed by someone else.')
  if (dealer.codeStatus !== 'TO_VERIFY') throw new MockApiError(409, 'DEALER_CODE_VERIFIED', 'The dealer code is already verified.')
  const value = (body.dealerCode ?? '').trim()
  if (!value) throw invalid('dealerCode', 'This field is required.')
  if (!OFFICIAL_CODE.test(value)) throw invalid('dealerCode', 'Digits only, up to 10.')
  if (state.dealers.some(item => item.id !== dealer.id && item.dealerCode === value))
    throw new MockApiError(409, 'DUPLICATE_RESOURCE', 'The dealer code is already used.', [{ field: 'dealerCode', message: 'duplicate' }])
  // Audit (GBR-AC-13): old → new code in the dealer history. Orders and payment requests keep the codes they were given.
  dealer.history.push({ at: now(), by: actor.name, action: 'CODE_VERIFIED', field: 'dealerCode', oldValue: dealer.dealerCode, newValue: value, reason: null })
  Object.assign(dealer, { dealerCode: value, codeStatus: 'VERIFIED', version: dealer.version + 1 })
  save()
  return toDetail(dealer)
}

// ---- Update Dealer Credit Terms (AC-03), Reassign Sales in Charge (AC-04), Accountant ---------------------------------

function editableDealer(id: number, version: number | undefined, actor: MockActor, statuses: readonly string[]): MockDealer {
  requireRole(actor, 'ACCOUNTANT')
  const dealer = state.dealers.find(item => item.id === id)
  if (!dealer) throw NOT_FOUND()
  if (version !== undefined && version !== dealer.version) throw new MockApiError(409, 'OPTIMISTIC_LOCK', 'The dealer was changed by someone else.')
  // MSG-CM-24: the dealer is no longer editable (deactivated / rejected since the form was opened).
  if (!statuses.includes(dealer.status)) throw new MockApiError(409, 'DEALER_STATUS_NOT_ALLOWED', dealer.status)
  return dealer
}
const reasonOf = (value: unknown, max: number) => {
  const reason = String(value ?? '').trim()
  if (!reason) throw invalid('reason', 'This field is required.')
  if (reason.length > max) throw invalid('reason', `Max ${max} characters.`)
  return reason
}

/** GBR-AC-04 (⚠ bản 15): Active only; limit whole VND within MIN…MAX_CREDIT_LIMIT; term 1–365 or default; something changed; reason ≤ 500. */
function updateCreditTerms(id: number, body: { creditLimit?: number; paymentTermDays?: number | null; debtNote?: string; reason?: string; version?: number }, actor: MockActor): DealerDetailResponse {
  const dealer = editableDealer(id, body.version, actor, ['ACTIVE'])
  const limit = Number(body.creditLimit)
  if (!Number.isInteger(limit)) throw invalid('creditLimit', 'Whole number required.')
  if (limit < creditLimitMin() || limit > creditLimitMax()) throw invalid('creditLimit', `Between ${creditLimitMin()} and ${creditLimitMax()}.`)
  const term = body.paymentTermDays ?? null
  if (term !== null && (!Number.isInteger(term) || term < 1 || term > 365)) throw invalid('paymentTermDays', 'Between 1 and 365.')
  const previousNote = dealer.debtNote ?? null
  const debtNote = body.debtNote == null ? previousNote : body.debtNote.trim() || null
  if ((debtNote?.length ?? 0) > 500) throw invalid('debtNote', 'Maximum 500 characters.')
  if (limit === dealer.creditLimit && term === dealer.paymentTermDays && debtNote === previousNote) throw invalid('creditLimit', 'MSG-AC-04: the new value is the same as the current value.')
  const reason = reasonOf(body.reason, 500)
  const at = now()
  const show = (days: number | null) => days === null ? `Mặc định (${defaultPaymentTermDays()} ngày)` : `${days} ngày`
  if (limit !== dealer.creditLimit) dealer.history.push({ at, by: actor.name, action: 'CREDIT_TERMS', field: 'creditLimit', oldValue: String(dealer.creditLimit), newValue: String(limit), reason })
  if (term !== dealer.paymentTermDays) dealer.history.push({ at, by: actor.name, action: 'CREDIT_TERMS', field: 'paymentTermDays', oldValue: show(dealer.paymentTermDays), newValue: show(term), reason })
  if (debtNote !== previousNote) dealer.history.push({ at, by: actor.name, action: 'CREDIT_TERMS', field: 'debtNote', oldValue: previousNote, newValue: debtNote, reason })
  // New limit: orders submitted afterwards; new term: orders delivered afterwards (delivered orders keep their frozen term).
  const limitRaised = limit > dealer.creditLimit
  Object.assign(dealer, { creditLimit: limit, paymentTermDays: term, debtNote, version: dealer.version + 1 })
  // GBR-AC-16, UC-AC-03 step 7.1: a higher limit may release held orders.
  const releasedOrderCodes = limitRaised ? releaseHeldOrders(dealer) : []
  save()
  return { ...toDetail(dealer), releasedOrderCodes }
}

/** GBR-AC-05: Active / Pending Approval; new Sales active with the Sales role, not the current one; reason ≤ 255 (sales_assignment.reason). */
function reassignSales(id: number, body: { salesEmployeeId?: number; reason?: string; version?: number }, actor: MockActor): DealerDetailResponse {
  const dealer = editableDealer(id, body.version, actor, ['ACTIVE', 'PENDING_APPROVAL'])
  const sales = mockActiveSales().find(row => row.id === Number(body.salesEmployeeId))
  if (!sales) throw invalid('salesEmployeeId', 'The Sales must be active with the Sales role.')
  if (sales.id === dealer.salesEmployeeId) throw invalid('salesEmployeeId', 'Choose a Sales other than the current one.')
  const reason = reasonOf(body.reason, 255)
  const at = now()
  const current = dealer.salesAssignments.find(row => row.endedAt === null)
  if (current) current.endedAt = at
  dealer.salesAssignments.push({ salesEmployeeId: sales.id, salesName: sales.name, startedAt: at, endedAt: null, reason, assignedBy: actor.name })
  dealer.history.push({ at, by: actor.name, action: 'SALES_REASSIGNED', field: 'salesEmployeeId', oldValue: dealer.salesName, newValue: sales.name, reason })
  // Orders, payments and credit requests keep their Sales; from now on the dealer belongs to the new Sales (GBR-CM-23).
  Object.assign(dealer, { salesEmployeeId: sales.id, salesName: sales.name, version: dealer.version + 1 })
  save()
  return toDetail(dealer)
}

// ---- Create dealer / branch (UC-SL-03/04) ------------------------------------------------------------------------

const TAX = /^(\d{10}|\d{13})$/, PHONE = /^0\d{9}$/, EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const emailTaken = (email: string) => {
  const value = email.trim().toLowerCase()
  return accounts.some(account => account.email.toLowerCase() === value)
    || state.dealers.some(dealer => dealer.email?.toLowerCase() === value || dealer.branches.some(branch => branch.email?.toLowerCase() === value))
}
/** VARCHAR lengths of DB V11 dealer / branch columns; other text fields 255. */
const FIELD_MAX: Record<string, number> = { dealerName: 150, branchName: 150, taxCode: 13, contactPerson: 100, receiverName: 100, phone: 15, email: 100 }
function required(body: Record<string, unknown>, fields: string[]) {
  for (const field of fields) if (!String(body[field] ?? '').trim()) throw invalid(field, 'This field is required.')
  for (const field of fields) {
    const max = FIELD_MAX[field] ?? 255
    if (String(body[field]).length > max) throw invalid(field, `Max ${max} characters.`)
  }
}
/** Nhóm chốt 25/11 (no e-mail): the temporary password of a new login, shown once to the Sales. */
const mockTemporaryPassword = () => `Tmp${Math.random().toString(36).slice(2, 6)}${Math.floor(100 + Math.random() * 900)}`
const nextDealerCode = () => `TMP${41000 + Math.max(...state.dealers.map(dealer => dealer.id)) + 1}`

function createDealer(body: CreateDealerRequest, actor: MockActor): CreatedAccountResponse<DealerDetailResponse> {
  requireRole(actor, 'SALES')
  required(body as unknown as Record<string, unknown>, ['dealerName', 'taxCode', 'address', 'contactPerson', 'phone', 'email'])
  if (!TAX.test(body.taxCode)) throw invalid('taxCode', 'Invalid tax code.')
  if (!PHONE.test(body.phone)) throw invalid('phone', 'Invalid phone.')
  if (!EMAIL.test(body.email)) throw invalid('email', 'Invalid email.')
  if (!(body.discountPercent >= 0 && body.discountPercent <= 100)) throw invalid('discountPercent', 'Out of range.')
  if ((body.discountNote ?? '').length > 255) throw invalid('discountNote', 'Max 255 characters.')
  // GBR-SL-06 (SRS 23/11): a duplicate tax code, phone or head office e-mail blocks the creation; the error names every duplicated
  // field and carries the existing dealer code (MSG-SL-05), as the BE does (SIMILAR_DEALER).
  const byTax = state.dealers.find(dealer => dealer.codeTax === body.taxCode)
  const byPhone = state.dealers.find(dealer => dealer.phone === body.phone)
  const byEmail = emailTaken(body.email)
  const duplicated = [byTax && 'taxCode', byPhone && 'phone', byEmail && 'email'].filter((field): field is string => !!field)
  if (duplicated.length) {
    const existing = byTax ?? byPhone ?? state.dealers.find(dealer => dealer.email?.toLowerCase() === body.email.toLowerCase())
    throw new MockApiError(409, existing ? 'SIMILAR_DEALER' : 'DUPLICATE_RESOURCE', existing?.dealerCode ?? 'Email already used.', duplicated.map(field => ({ field, message: 'duplicate' })))
  }
  const overMax = body.discountPercent > salesDiscountMax()
  if (overMax && !(body.overMaxReason ?? '').trim()) throw new MockApiError(422, 'DISCOUNT_REASON_REQUIRED', 'A reason is required above the maximum discount.')
  const id = Math.max(...state.dealers.map(dealer => dealer.id)) + 1
  const at = now()
  const dealer: MockDealer = {
    id, dealerCode: nextDealerCode(), codeStatus: 'TO_VERIFY', dealerName: body.dealerName.trim(), codeTax: body.taxCode, status: overMax ? 'PENDING_APPROVAL' : 'ACTIVE',
    address: body.address.trim(), discountPercent: body.discountPercent, contactPerson: body.contactPerson.trim(), phone: body.phone,
    email: body.email.trim(), discountNote: body.discountNote?.trim() || null,
    salesEmployeeId: actor.employeeId ?? 0, salesName: actor.name, createdBy: actor.name, createdAt: at, branches: [],
    creditLimit: newDealerCreditLimit(), paymentTermDays: null, businessLicenseUrl: null, version: 1,
    salesAssignments: [{ salesEmployeeId: actor.employeeId ?? 0, salesName: actor.name, startedAt: at, endedAt: null, reason: null, assignedBy: actor.name }],
    history: [{ at, by: actor.name, action: 'CREATED', field: null, oldValue: null, newValue: null, reason: null }],
  }
  state.dealers.push(dealer)
  if (overMax) state.approvalRequests.unshift({
    id: nextId(state.approvalRequests), requestCode: code('AP', state.approvalRequests.map(row => row.requestCode)),
    type: 'NEW_DEALER_TERMS', status: 'PENDING', dealerId: id, requestedBy: actor.name, requestedAt: at, reason: body.overMaxReason!.trim(),
    currentDiscount: null, maxDiscount: salesDiscountMax(), requestedDiscount: body.discountPercent, order: null, warranty: null,
    decidedBy: null, decidedAt: null, decisionNote: null, closedReason: null,
  })
  save()
  return { record: toDetail(dealer), emailSent: false, temporaryPassword: overMax ? null : mockTemporaryPassword() }
}

function createBranch(body: CreateBranchRequest, actor: MockActor): CreatedAccountResponse<BranchResponse> {
  const dealer = assignedDealer(actor, Number(body.dealerId))
  if (!['ACTIVE', 'PENDING_APPROVAL'].includes(dealer.status)) throw new MockApiError(409, 'DEALER_STATUS_NOT_ALLOWED', dealer.status)
  required(body as unknown as Record<string, unknown>, ['branchName', 'deliveryAddress', 'receiverName', 'phone', 'email'])
  if (!PHONE.test(body.phone)) throw invalid('phone', 'Invalid phone.')
  if (!EMAIL.test(body.email)) throw invalid('email', 'Invalid email.')
  if (dealer.branches.some(branch => branch.nameBranch.trim().toLowerCase() === body.branchName.trim().toLowerCase()))
    throw new MockApiError(409, 'DUPLICATE_RESOURCE', 'Branch name already used.', [{ field: 'branchName', message: 'duplicate' }])
  if (emailTaken(body.email)) throw new MockApiError(409, 'DUPLICATE_RESOURCE', 'Email already used.', [{ field: 'email', message: 'duplicate' }])
  const id = Math.max(0, ...state.dealers.flatMap(item => item.branches.map(branch => branch.id))) + 1
  const branchCode = String(Math.max(100, ...dealer.branches.map(branch => Number(branch.branchCode) || 0)) + 1)
  const branch: MockBranch = { id, branchCode, nameBranch: body.branchName.trim(), address: body.deliveryAddress.trim(), contact: body.phone,
    status: 'ACTIVE', receiverName: body.receiverName.trim(), email: body.email.trim() }
  dealer.branches.push(branch)
  save()
  return { record: toBranch(branch), emailSent: false, temporaryPassword: dealer.status === 'ACTIVE' ? mockTemporaryPassword() : null }
}

/**
 * New temporary password of a dealer head office / branch (BE develop 3a0b706): Sales of an Active assigned dealer. The mock has
 * no sign-in account per created dealer, so the "already changed its first password" check (409) is not modelled.
 */
function issueTemporaryPassword(kind: 'dealer' | 'branch', id: number, actor: MockActor): CreatedAccountResponse<DealerDetailResponse | BranchResponse> {
  requireRole(actor, 'SALES')
  const dealer = kind === 'dealer' ? state.dealers.find(item => item.id === id) : state.dealers.find(item => item.branches.some(branch => branch.id === id))
  if (!dealer) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
  assignedDealer(actor, dealer.id)
  if (dealer.status !== 'ACTIVE') throw new MockApiError(403, 'FORBIDDEN', 'The dealer is not active.')
  const record = kind === 'dealer' ? toDetail(dealer) : toBranch(dealer.branches.find(branch => branch.id === id)!)
  return { record, emailSent: false, temporaryPassword: mockTemporaryPassword() }
}

// ---- Payment requests ---------------------------------------------------------------------------------------------

/** GBR-DE-09: Evidence submitted and Rejected are both "Under review" for the dealer. */
const dealerStatus = (status: PaymentRequestStatus): DealerPaymentStatus =>
  status === 'EVIDENCE_SUBMITTED' || status === 'REJECTED' ? 'UNDER_REVIEW' : status
const code = (prefix: string, existing: string[]) => {
  const yymm = factoryYearMonth()
  const n = Math.max(0, ...existing.filter(value => value.startsWith(`${prefix}-${yymm}-`)).map(value => Number(value.split('-').at(-1)) || 0)) + 1
  return `${prefix}-${yymm}-${String(n).padStart(3, '0')}`
}
const nextId = (rows: { id: number }[]) => Math.max(0, ...rows.map(row => row.id)) + 1

function toRequest(row: MockPaymentRequest, actor: MockActor): PaymentRequestResponse {
  const dealer = state.dealers.find(item => item.id === row.dealerId)!
  const forDealer = actor.roles.includes('DEALER')
  const salesAccount = accounts.find(account => account.employeeId === dealer.salesEmployeeId)
  const full: PaymentRequestResponse = {
    ...row, dealerCode: dealer.dealerCode, dealerName: dealer.dealerName, dealerStatus: dealerStatus(row.status), salesName: dealer.salesName,
    salesPhone: salesAccount ? '0900 000 004' : null, bankAccount: db.settings.factoryBankAccount,
    evidenceSubmittedAt: row.evidences[0]?.submittedAt ?? null, version: row.version ?? 0, canDecide: canDecide(row, actor),
  }
  // GBR-DE-09: evidence, reasons, internal notes and the debt at creation are not sent to the dealer.
  return forDealer ? { ...full, status: full.dealerStatus === 'UNDER_REVIEW' ? 'EVIDENCE_SUBMITTED' : row.status, debtAtCreation: null, cancelReason: null, evidences: [] } : full
}
/**
 * GBR-AC-09 four-eyes (DB V11 chk_payment_request_four_eyes): the Accountant decides an Evidence submitted request, but not
 * one they created or whose evidence they submitted (the seed has one submitted by the sample Accountant).
 */
const isOwnPayment = (row: MockPaymentRequest, actor: MockActor) => row.createdBy === actor.name || row.evidences[0]?.submittedBy === actor.name
const canDecide = (row: MockPaymentRequest, actor: MockActor) => actor.roles.includes('ACCOUNTANT') && row.status === 'EVIDENCE_SUBMITTED' && !isOwnPayment(row, actor)

function findRequest(actor: MockActor, id: number): MockPaymentRequest {
  const ids = new Set(visibleDealers(actor).map(dealer => dealer.id))
  const row = state.paymentRequests.find(item => item.id === id && ids.has(item.dealerId))
  if (!row) throw NOT_FOUND()
  return row
}

/** UC-AC-11 like the BE: every matching request; 422 EXPORT_NO_DATA / EXPORT_LIMIT_EXCEEDED. The mock writes CSV, the BE .xlsx. */
function exportRequests(params: URLSearchParams, actor: MockActor): Blob {
  const all = new URLSearchParams(params); all.set('page', '0'); all.set('size', '10001')
  const rows = listRequests(all, actor).content
  if (!rows.length) throw new MockApiError(422, 'EXPORT_NO_DATA', 'There is no data to export for the selected filters.')
  if (rows.length > 10000) throw new MockApiError(422, 'EXPORT_LIMIT_EXCEEDED', 'The export contains too many rows. Narrow the filters and try again.')
  const cell = (value: unknown) => `"${String(value ?? '').replaceAll('"', '""')}"`
  const header = ['Request code', 'Dealer code', 'Dealer', 'Sales', 'Amount', 'Status', 'Evidence submitted at', 'Transfer content']
  const lines = rows.map(row => [row.requestCode, row.dealerCode, row.dealerName, row.salesName, row.amount, row.status,
    row.evidenceSubmittedAt, row.transferContent].map(cell).join(','))
  return new Blob(['\uFEFF' + [header.map(cell).join(','), ...lines].join('\r\n')], { type: 'text/csv;charset=utf-8' })
}

function listRequests(params: URLSearchParams, actor: MockActor): PaymentRequestPageResponse {
  const keyword = keywordOf(params)
  const forDealer = actor.roles.includes('DEALER')
  const status = params.get('status'), dealerId = params.get('dealerId')
  const from = params.get('fromDate'), to = params.get('toDate')
  if (from && to && from > to) throw invalid('fromDate', 'The start date cannot be later than the end date.')
  const dealers = visibleDealers(actor)
  if (dealerId && !dealers.some(dealer => dealer.id === Number(dealerId))) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
  const ids = new Set(dealers.map(dealer => dealer.id))
  const sales = params.get('salesEmployeeId')
  const salesOf = new Map(dealers.map(dealer => [dealer.id, dealer.salesEmployeeId]))
  const rows = state.paymentRequests.filter(row => ids.has(row.dealerId) && (!dealerId || row.dealerId === Number(dealerId)) && (!sales || salesOf.get(row.dealerId) === Number(sales)))
    .map(row => toRequest(row, actor))
    .filter(row => !keyword || has(row.requestCode, keyword) || has(row.transferContent, keyword) || (!forDealer && (has(row.dealerCode, keyword) || has(row.dealerName, keyword))))
    .filter(row => {
      if (!from && !to) return true
      // Evidence date (UC-AC-08): the day the evidence was submitted, Vietnam time.
      const evidenceDate = row.evidenceSubmittedAt?.slice(0, 10)
      return evidenceDate != null && (!from || evidenceDate >= from) && (!to || evidenceDate <= to)
    })
  const statusOf = (row: PaymentRequestResponse) => forDealer ? row.dealerStatus : row.status
  // sort=evidenceSubmittedAt,asc (Accountant, AC-08: oldest first; a request without evidence by its creation time); default newest first.
  const oldestFirst = params.get('sort') === 'evidenceSubmittedAt,asc'
  const at = (row: PaymentRequestResponse) => row.evidenceSubmittedAt ?? row.createdAt
  const filtered = rows.filter(row => !status || statusOf(row) === status)
    .sort((a, b) => oldestFirst ? at(a).localeCompare(at(b)) || a.id - b.id : b.createdAt.localeCompare(a.createdAt))
  const states: string[] = forDealer ? ['WAITING_EVIDENCE', 'UNDER_REVIEW', 'CONFIRMED', 'CANCELLED'] : ['WAITING_EVIDENCE', 'EVIDENCE_SUBMITTED', 'CONFIRMED', 'REJECTED', 'CANCELLED']
  // Summary of the filtered rows (keyword + dealer + dates); the status filter itself is applied to the list only, so the tiles keep their figures.
  const summary = states.map(state => {
    const group = rows.filter(row => statusOf(row) === state)
    return { status: state as PaymentRequestStatus, count: group.length, amount: group.reduce((sum, row) => sum + row.amount, 0) }
  })
  return { ...page(filtered, params), summary }
}

function createRequest(body: CreatePaymentRequest, actor: MockActor): PaymentRequestResponse {
  const dealer = assignedDealer(actor, Number(body.dealerId))
  if (dealer.status !== 'ACTIVE') throw new MockApiError(403, 'FORBIDDEN', 'The dealer is not active.')
  if (!db.settings.factoryBankAccount) throw new MockApiError(409, 'BANK_ACCOUNT_NOT_SET', 'The factory bank account has not been set up.')
  const amount = Number(body.amount)
  if (!Number.isInteger(amount)) throw invalid('amount', 'Whole number required.')
  if (amount <= 0 || amount > 999_999_999_999) throw invalid('amount', 'Out of range.')
  if ((body.note ?? '').length > 255) throw invalid('note', 'Max 255 characters.')
  const debt = figures(dealer).currentDebt
  if (amount > debt && !body.confirmAboveDebt) throw new MockApiError(409, 'AMOUNT_ABOVE_DEBT', String(debt))
  const requestCode = code('PR', state.paymentRequests.map(row => row.requestCode))
  const row: MockPaymentRequest = {
    id: nextId(state.paymentRequests), dealerId: dealer.id, requestCode, amount, note: body.note?.trim() || null,
    // payment_request.transfer_content "PR{YYMM}{Seq} {DealerCode}", letters / digits / one space only (DB V11 CHECK, GBR-CM-28).
    transferContent: `${requestCode.replace(/-/g, '')} ${dealer.dealerCode}`, status: 'WAITING_EVIDENCE', createdBy: actor.name, createdAt: now(),
    debtAtCreation: debt, confirmedAmount: null, receivedDate: null, confirmedBy: null, confirmedAt: null, cancelledBy: null, cancelledAt: null, cancelReason: null, evidences: [],
  }
  state.paymentRequests.unshift(row)
  save()
  return toRequest(row, actor)
}

function submitEvidence(id: number, body: SubmitEvidenceRequest & { fileNames?: string[] }, actor: MockActor): PaymentRequestResponse {
  const row = findRequest(actor, id)
  assignedDealer(actor, row.dealerId)
  if (!['WAITING_EVIDENCE', 'REJECTED'].includes(row.status)) throw new MockApiError(409, 'PAYMENT_EVIDENCE_NOT_ACCEPTED', `Evidence can no longer be submitted for payment request ${row.requestCode} because its status is ${row.status}.`)
  // SRS 23/11 (UC-SL-10): the evidence is only the receipt files; no transfer date, reference or note is entered.
  const files = body.fileNames ?? []
  if (files.length < 1 || files.length > 5) throw invalid('files', 'Attach 1 to 5 files.')
  const evidence: PaymentEvidence = {
    id: Math.max(0, ...state.paymentRequests.flatMap(item => item.evidences.map(e => e.id))) + 1, submittedBy: actor.name, submittedAt: now(),
    transferDate: body.transferDate ?? null, bankReference: body.bankReference?.trim() ?? '', note: body.note?.trim() || null,
    files: files.map((name, index) => ({ id: Date.now() + index, name, type: name.toLowerCase().endsWith('.pdf') ? 'PDF' : 'IMAGE', url: '' })),
    rejectedBy: null, rejectedAt: null, rejectReason: null,
  }
  row.evidences.unshift(evidence)
  row.status = 'EVIDENCE_SUBMITTED'
  save()
  return toRequest(row, actor)
}

function cancelRequest(id: number, body: { reason?: string }, actor: MockActor): PaymentRequestResponse {
  const row = findRequest(actor, id)
  assignedDealer(actor, row.dealerId)
  if (!['WAITING_EVIDENCE', 'REJECTED'].includes(row.status)) throw new MockApiError(409, 'PAYMENT_REQUEST_STATE_CHANGED', row.status)
  const reason = (body.reason ?? '').trim()
  if (!reason) throw invalid('reason', 'This field is required.')
  if (reason.length > 255) throw invalid('reason', 'Max 255 characters.')
  Object.assign(row, { status: 'CANCELLED', cancelledBy: actor.name, cancelledAt: now(), cancelReason: reason })
  save()
  return toRequest(row, actor)
}

// ---- Reconcile Payment Request (AC-10 bản 15), Accountant ---------------------------------------------------------------

/** Evidence submitted request the actor may decide: 403 for another role or the four-eyes case, 409 when no longer submitted / stale. */
function decidable(id: number, version: number | undefined, actor: MockActor): MockPaymentRequest {
  requireRole(actor, 'ACCOUNTANT')
  const row = findRequest(actor, id)
  if (version !== undefined && version !== (row.version ?? 0)) throw new MockApiError(409, 'OPTIMISTIC_LOCK', 'The request was changed by someone else.')
  if (row.status !== 'EVIDENCE_SUBMITTED') throw new MockApiError(409, 'PAYMENT_REQUEST_STATE_CHANGED', row.status)
  if (isOwnPayment(row, actor)) throw new MockApiError(403, 'PAYMENT_SELF_DECISION', 'The person who recorded this payment cannot confirm or reject it.')
  return row
}

function allocationPreview(id: number, params: URLSearchParams, actor: MockActor): PaymentAllocationPreview {
  requireRole(actor, 'ACCOUNTANT')
  const row = findRequest(actor, id)
  const amount = Number(params.get('actualAmount'))
  if (!Number.isInteger(amount) || amount <= 0) throw invalid('actualAmount', 'Whole number above 0 required.')
  const dealer = state.dealers.find(item => item.id === row.dealerId)!
  const f = figures(dealer)
  const preview = previewAllocation(f, amount)
  return { rows: preview.rows, prepayment: preview.prepayment, after: preview.after,
    before: { currentDebt: f.currentDebt, creditUsed: f.creditUsed, availableCredit: f.availableCredit, overdueCount: f.overdueCount, status: f.status } }
}

function confirmPayment(id: number, body: ConfirmPaymentRequest, actor: MockActor): PaymentRequestResponse {
  const row = decidable(id, body.version, actor)
  const amount = Number(body.actualAmount)
  if (!Number.isInteger(amount) || amount <= 0 || amount > 999_999_999_999) throw invalid('actualAmount', 'Whole number above 0 required.')
  if (!body.receivedDate || !/^\d{4}-\d{2}-\d{2}$/.test(body.receivedDate)) throw invalid('receivedDate', 'This field is required.')
  if (body.receivedDate > today()) throw invalid('receivedDate', 'The receipt date cannot be after today.')
  const reference = (body.bankRef ?? '').trim()
  if (!reference) throw invalid('bankRef', 'This field is required.')
  if (reference.length > 50) throw invalid('bankRef', 'Max 50 characters.')
  // DB V11 uq_payment_request_bank_ref: unique among Confirmed requests.
  if (state.paymentRequests.some(other => other.id !== row.id && other.status === 'CONFIRMED' && (other.bankRef ?? other.evidences[0]?.bankReference) === reference))
    throw new MockApiError(409, 'DUPLICATE_RESOURCE', 'Bank reference already used by another confirmed request.', [{ field: 'bankRef', message: 'duplicate' }])
  const dealer = state.dealers.find(item => item.id === row.dealerId)!
  // payment_allocation stored at the confirmation: FIFO on the balance of this moment (oldest due date first, GBR-AC-09).
  const allocations = previewAllocation(figures(dealer), amount).rows.map(item => ({ rxOrderId: item.orderId, orderCode: item.orderCode, amount: item.amount }))
  Object.assign(row, { status: 'CONFIRMED', confirmedAmount: amount, receivedDate: body.receivedDate, bankRef: reference, confirmedBy: actor.name,
    confirmedAt: now(), allocations, version: (row.version ?? 0) + 1 })
  const releasedOrderCodes = releaseHeldOrders(dealer)
  save()
  return { ...toRequest(row, actor), releasedOrderCodes }
}

/**
 * GBR-AC-16 (same rule as the backend CreditCalculationService.releaseHeldOrders): orders On Hold – Credit, oldest
 * submission first, are released while credit used stays strictly below the limit; stop at the first that does not
 * fit. The order stays Pending; its pending "Release held order" request is closed by the system.
 */
function releaseHeldOrders(dealer: MockDealer): string[] {
  let base = figures(dealer).creditUsed
  const held = debtOrderSource()
    .filter(order => order.dealerId === dealer.id && order.holdCredit && isOpenOrder({ ...order, holdCredit: false }))
    .map(order => ({ order, submittedAt: hooks.creditOrderInfo(order.orderId)?.submittedAt ?? '' }))
    .sort((a, b) => a.submittedAt.localeCompare(b.submittedAt) || a.order.orderId - b.order.orderId)
  const released: string[] = []
  for (const { order } of held) {
    if (base + order.total >= dealer.creditLimit || !hooks.releaseCreditHold(order.orderId)) break
    base += order.total
    state.creditRequests
      .filter(request => request.type === 'RELEASE_HELD_ORDER' && request.status === 'PENDING' && request.heldOrder?.orderId === order.orderId)
      .forEach(request => Object.assign(request, { status: 'CLOSED', closedReason: 'Auto-released: back within the credit limit', version: (request.version ?? 0) + 1 }))
    released.push(order.orderCode ?? String(order.orderId))
  }
  return released
}

function rejectPayment(id: number, body: RejectPaymentRequest, actor: MockActor): PaymentRequestResponse {
  const row = decidable(id, body.version, actor)
  const reason = (body.reason ?? '').trim()
  if (!reason) throw invalid('reason', 'This field is required.')
  if (reason.length > 255) throw invalid('reason', 'Max 255 characters.')
  const evidence = row.evidences[0]
  if (evidence) Object.assign(evidence, { rejectedBy: actor.name, rejectedAt: now(), rejectReason: reason })
  Object.assign(row, { status: 'REJECTED', version: (row.version ?? 0) + 1 })
  save()
  return toRequest(row, actor)
}

// ---- Credit and approval requests ----------------------------------------------------------------------------------

const withDealer = <T extends { dealerId: number }>(row: T) => {
  const dealer = state.dealers.find(item => item.id === row.dealerId)!
  return { ...row, dealerCode: dealer.dealerCode, dealerName: dealer.dealerName }
}
function findApproval<T extends { id: number; dealerId: number }>(rows: T[], id: number, actor: MockActor) {
  const ids = new Set(visibleDealers(actor).map(dealer => dealer.id))
  const row = rows.find(item => item.id === id && ids.has(item.dealerId))
  if (!row) throw NOT_FOUND()
  return withDealer(row)
}

/** UC-SL-12 Create Credit Limit Request (POST /credit-requests, requestType RAISE_LIMIT). */
function createCreditLimitRequest(body: CreateCreditLimitRequest, actor: MockActor): CreditRequestResponse {
  const dealer = assignedDealer(actor, Number(body.dealerId))
  if (dealer.status !== 'ACTIVE') throw new MockApiError(409, 'DEALER_NOT_ACTIVE', dealer.status)
  if (body.requestType !== 'RAISE_LIMIT') throw invalid('requestType', 'Only RAISE_LIMIT can be requested by the Sales.')
  const proposedLimit = Number(body.proposedLimit)
  if (!Number.isInteger(proposedLimit) || proposedLimit <= dealer.creditLimit || proposedLimit > creditLimitMax()) throw invalid('proposedLimit', 'The proposed limit must be higher than the current limit and at most MAX_CREDIT_LIMIT.')
  const reason = (body.reason ?? '').trim()
  if (!reason) throw invalid('reason', 'This field is required.')
  if (reason.length > 500) throw invalid('reason', 'Max 500 characters.')
  const pending = state.creditRequests.find(row => row.dealerId === dealer.id && row.type === 'RAISE_LIMIT' && row.status === 'PENDING')
  if (pending) throw new MockApiError(409, 'CREDIT_REQUEST_PENDING', pending.requestCode)
  const row: MockCreditRequest = {
    id: nextId(state.creditRequests), requestCode: code('CR', state.creditRequests.map(item => item.requestCode)),
    type: 'RAISE_LIMIT', status: 'PENDING', dealerId: dealer.id, requestedBy: actor.name, requestedAt: now(), reason, snapshot: snapshotOf(dealer),
    proposedLimit, approvedLimit: null, heldOrder: null, decidedBy: null, decidedAt: null, decisionNote: null, closedReason: null,
  }
  state.creditRequests.unshift(row)
  save()
  return withDealer(row)
}

function createDiscountRequest(body: CreateDiscountRequest, actor: MockActor): ApprovalRequestResponse {
  const dealer = assignedDealer(actor, Number(body.dealerId))
  if (dealer.status !== 'ACTIVE') throw new MockApiError(409, 'DEALER_NOT_ACTIVE', dealer.status)
  const value = Number(body.discountPercent)
  if (!Number.isFinite(value) || value < 0 || value > 100) throw invalid('discountPercent', 'Out of range.')
  if (value === dealer.discountPercent) throw invalid('discountPercent', 'Same as the current discount.')
  const reason = (body.reason ?? '').trim()
  if (!reason) throw invalid('reason', 'This field is required.')
  if (reason.length > 500) throw invalid('reason', 'Max 500 characters.')
  const pending = state.approvalRequests.find(row => row.dealerId === dealer.id && row.type === 'DEALER_DISCOUNT' && row.status === 'PENDING')
  if (pending) throw new MockApiError(409, 'DISCOUNT_REQUEST_PENDING', pending.requestCode)
  const row: MockApprovalRequest = {
    id: nextId(state.approvalRequests), requestCode: code('AP', state.approvalRequests.map(item => item.requestCode)),
    type: 'DEALER_DISCOUNT', status: 'PENDING', dealerId: dealer.id, requestedBy: actor.name, requestedAt: now(), reason,
    currentDiscount: dealer.discountPercent, maxDiscount: salesDiscountMax(), requestedDiscount: value, order: null, warranty: null,
    decidedBy: null, decidedAt: null, decisionNote: null, closedReason: null,
  }
  state.approvalRequests.unshift(row)
  save()
  return withDealer(row)
}

// ---- Approval requests (Director) ----------------------------------------------------------------------------

function toApproval(row: MockApprovalRequest): ApprovalRequestResponse {
  const dealer = state.dealers.find(item => item.id === row.dealerId)!
  const flags = row.order ? hooks.orderFlags(row.order.orderId) : null
  return {
    ...row, dealerCode: dealer.dealerCode, dealerName: dealer.dealerName, salesName: dealer.salesName,
    order: row.order ? { ...row.order, holdDiscount: flags?.holdDiscount ?? false, holdCredit: flags?.holdCredit ?? false } : null,
  }
}

/**
 * Approval Request List: type, status, Sales of the dealer, requested date range; `sort=requestedAt,asc` = oldest first
 * (Director default) else newest first (Sales). pendingByType counts the Pending requests of every type within the same
 * scope, Sales and dates (not the type / status filters), so the tiles keep their figures.
 */
function listApprovalRequests(params: URLSearchParams, actor: MockActor): ApprovalRequestPageResponse {
  const ids = new Set(visibleDealers(actor).map(dealer => dealer.id))
  const dealerId = params.get('dealerId'), status = params.get('status'), type = params.get('type'), sales = params.get('salesEmployeeId')
  const from = params.get('fromDate'), to = params.get('toDate')
  if (from && to && from > to) throw invalid('fromDate', 'The start date cannot be later than the end date.')
  const salesOf = (row: MockApprovalRequest) => state.dealers.find(dealer => dealer.id === row.dealerId)?.salesEmployeeId
  const scoped = state.approvalRequests.filter(row => ids.has(row.dealerId) && (!dealerId || row.dealerId === Number(dealerId)) && (!sales || String(salesOf(row)) === sales))
    .filter(row => (!from || factoryDate(row.requestedAt) >= from) && (!to || factoryDate(row.requestedAt) <= to))
  const ascending = params.get('sort') === 'requestedAt,asc'
  const rows = scoped.filter(row => (!status || row.status === status) && (!type || row.type === type))
    .sort((a, b) => ascending ? a.requestedAt.localeCompare(b.requestedAt) : b.requestedAt.localeCompare(a.requestedAt))
  return {
    ...page(rows.map(toApproval), params),
    pendingByType: APPROVAL_TYPES.map(item => ({ type: item, count: scoped.filter(row => row.type === item && row.status === 'PENDING').length })),
  }
}

const stateChanged = (message: string) => new MockApiError(409, 'APPROVAL_REQUEST_STATE_CHANGED', message)
/** The request can no longer be decided because what it is about changed: it is closed, then 409. */
function closeAnd409(row: MockApprovalRequest, reason: string): never {
  Object.assign(row, { status: 'CLOSED', closedReason: reason })
  save()
  throw stateChanged(reason)
}

/**
 * Review Approval Request (Director). The first decision is final (409 when the request is no longer Pending). Approve:
 * new dealer → Active and unlocked; dealer discount → new default discount for orders submitted afterwards; order
 * discount → On Hold – Discount removed (the order may still be held for credit); warranty remake price → the
 * preferential price becomes the remake price. Reject (reason ≤ 500): new dealer → Rejected, stays locked; dealer
 * discount unchanged; order → Returned for Clarification (its pending credit request is then closed); warranty → the
 * standard price stays (PENDING: the Sales may propose again). Each decision is written to the dealer / warranty history.
 */
function decideApproval(id: number, approve: boolean, body: ApproveRequest & RejectRequest, actor: MockActor): ApprovalRequestResponse {
  requireRole(actor, 'DIRECTOR')
  const row = state.approvalRequests.find(item => item.id === id)
  if (!row) throw NOT_FOUND()
  if (row.status !== 'PENDING') throw stateChanged(row.status)
  // Optimistic lock (DB V11 approval_request.version).
  if (body.version !== undefined && body.version !== (row.version ?? 0)) throw new MockApiError(409, 'OPTIMISTIC_LOCK', 'The request was changed by someone else.')
  const text = String((approve ? body.note : body.reason) ?? '')
  const error = decisionError(approve ? 'APPROVE' : 'REJECT', text)
  if (error) throw invalid(approve ? 'note' : 'reason', error)
  const note = text.trim() || null
  const dealer = state.dealers.find(item => item.id === row.dealerId)!
  const at = now()
  const record = (action: 'STATUS' | 'CREDIT_TERMS', field: string, oldValue: string, newValue: string) =>
    dealer.history.push({ at, by: actor.name, action, field, oldValue, newValue, reason: `${row.requestCode}: ${note ?? (approve ? 'Duyệt' : 'Từ chối')}` })
  if (row.type === 'NEW_DEALER_TERMS') {
    if (dealer.status !== 'PENDING_APPROVAL') closeAnd409(row, 'Đại lý không còn chờ duyệt.')
    const next = approve ? 'ACTIVE' : 'REJECTED'
    record('STATUS', 'status', dealer.status, next)
    dealer.status = next
  } else if (row.type === 'DEALER_DISCOUNT') {
    if (dealer.status !== 'ACTIVE') closeAnd409(row, 'Đại lý không còn hoạt động.')
    if (approve && row.requestedDiscount !== null) {
      record('CREDIT_TERMS', 'discountPercent', `${dealer.discountPercent}%`, `${row.requestedDiscount}%`)
      dealer.discountPercent = row.requestedDiscount
    }
  } else if (row.type === 'ORDER_DISCOUNT') {
    const flags = row.order ? hooks.orderFlags(row.order.orderId) : null
    if (!row.order || !flags || flags.status !== 'PENDING' || !flags.holdDiscount) closeAnd409(row, 'Đơn không còn chờ duyệt chiết khấu.')
    if (approve) hooks.releaseDiscountHold(row.order.orderId)
    else hooks.returnOrder(row.order.orderId, note!, actor.name, row.id)
  } else {
    if (!row.warranty || !hooks.warrantyPriceOpen(row.warranty.warrantyRequestId)) closeAnd409(row, 'Yêu cầu bảo hành không còn chờ duyệt giá.')
    hooks.decideWarrantyPrice(row.warranty.warrantyRequestId, approve, actor.name)
  }
  Object.assign(row, { status: approve ? 'APPROVED' : 'REJECTED', decidedBy: actor.name, decidedAt: at, decisionNote: note, version: (row.version ?? 0) + 1 })
  // PENDING(notification): báo kết quả cho Sales phụ trách và Kế toán khi có module thông báo (mock chưa có); toast không nói "đã thông báo".
  save()
  // A returned order closes its pending credit request.
  closeOrderRequests(debtOrderSource())
  return toApproval(row)
}

// ---- Credit requests (Accountant / Director: View Credit Request List / Detail, Review Credit Request) ----------

/** Credit request with the dealer, its Sales, the overdue tag and the held order as it is now. */
function toCredit(row: MockCreditRequest): CreditRequestResponse {
  const dealer = state.dealers.find(item => item.id === row.dealerId)!
  const info = row.heldOrder ? hooks.creditOrderInfo(row.heldOrder.orderId) : null
  return {
    ...row, dealerCode: dealer.dealerCode, dealerName: dealer.dealerName, salesName: dealer.salesName, dealerOverdue: figures(dealer).overdueCount > 0,
    heldOrder: row.heldOrder ? { ...row.heldOrder, ...(info ? { branchName: info.branchName, submittedAt: info.submittedAt, pairCount: info.pairCount, holdCredit: info.holdCredit, holdDiscount: info.holdDiscount } : {}) } : null,
  }
}

/**
 * Credit Request List (AC-05 bản 15): type, status, dealer, Sales of the dealer, requested date range, keyword (request
 * code, order code, dealer code or name). `sort=requestedAt,asc` = oldest first (Accountant / Director default), else
 * newest first (Sales). pendingByType counts the Pending requests within the same scope, dealer, Sales, dates and keyword.
 */
function listCreditRequests(params: URLSearchParams, actor: MockActor): CreditRequestPageResponse {
  const ids = new Set(visibleDealers(actor).map(dealer => dealer.id))
  const dealerId = params.get('dealerId'), status = params.get('status'), type = params.get('type'), sales = params.get('salesEmployeeId')
  const from = params.get('fromDate'), to = params.get('toDate')
  const keyword = (params.get('keyword') ?? '').trim().toLowerCase()
  if (from && to && from > to) throw invalid('fromDate', 'The start date cannot be later than the end date.')
  if (keyword.length > CREDIT_KEYWORD_MAX) throw invalid('keyword', `Max ${CREDIT_KEYWORD_MAX} characters.`)
  const dealerOf = (row: MockCreditRequest) => state.dealers.find(dealer => dealer.id === row.dealerId)!
  const scoped = state.creditRequests
    .filter(row => ids.has(row.dealerId) && (!dealerId || row.dealerId === Number(dealerId)) && (!sales || String(dealerOf(row).salesEmployeeId) === sales))
    .filter(row => (!from || factoryDate(row.requestedAt) >= from) && (!to || factoryDate(row.requestedAt) <= to))
    .filter(row => !keyword || [row.requestCode, row.heldOrder?.orderCode, dealerOf(row).dealerCode, dealerOf(row).dealerName].some(value => has(value, keyword)))
  const ascending = params.get('sort') === 'requestedAt,asc'
  const rows = scoped.filter(row => (!status || row.status === status) && (!type || row.type === type))
    .sort((a, b) => ascending ? a.requestedAt.localeCompare(b.requestedAt) : b.requestedAt.localeCompare(a.requestedAt))
  return {
    ...page(rows.map(toCredit), params),
    pendingByType: CREDIT_REQUEST_TYPES.map(item => ({ type: item, count: scoped.filter(row => row.type === item && row.status === 'PENDING').length })),
  }
}

const creditStateChanged = (message: string) => new MockApiError(409, 'CREDIT_REQUEST_STATE_CHANGED', message)

/**
 * Review Credit Request (AC-07 bản 15, GBR-AC-08, GBR-CM-20). Accountant or Director; the first decision is final (409).
 * Release held order: approve removes On Hold – Credit (the order stays Pending; still held for discount → MSG-AC-21 on the
 * screen); reject (reason ≤ 500) sets the order Rejected and closes its pending discount request. An order no longer on hold
 * (cancelled, recalled, returned) closes the request (MSG-AC-24). Raise credit limit: approve sets the dealer's limit to the
 * approved amount (MIN…MAX_CREDIT_LIMIT, default = proposed); reject keeps the limit. Written to the dealer history.
 */
function decideCredit(id: number, approve: boolean, body: ApproveCreditRequest & RejectRequest, actor: MockActor): CreditRequestResponse {
  requireRole(actor, 'ACCOUNTANT', 'DIRECTOR')
  const row = state.creditRequests.find(item => item.id === id)
  if (!row) throw NOT_FOUND()
  if (row.status !== 'PENDING') throw creditStateChanged(`${row.status} ${row.decidedBy ?? ''} ${row.decidedAt ?? ''}`.trim())
  // Optimistic lock (DB V11 credit_request.version).
  if (body.version !== undefined && body.version !== (row.version ?? 0)) throw new MockApiError(409, 'OPTIMISTIC_LOCK', 'The request was changed by someone else.')
  const errors = creditDecisionErrors({
    decision: approve ? 'APPROVE' : 'REJECT', type: row.type, text: String((approve ? body.note : body.reason) ?? ''),
    approvedLimit: approve && row.type === 'RAISE_LIMIT' ? String(body.approvedLimit ?? row.proposedLimit ?? '') : '', min: creditLimitMin(), max: creditLimitMax(),
  })
  if (errors.approvedLimit) throw invalid('approvedLimit', errors.approvedLimit)
  if (errors.text) throw invalid(approve ? 'note' : 'reason', errors.text)
  const note = String((approve ? body.note : body.reason) ?? '').trim() || null
  const dealer = state.dealers.find(item => item.id === row.dealerId)!
  const at = now()
  const close = (reason: string): never => { Object.assign(row, { status: 'CLOSED', closedReason: reason, version: (row.version ?? 0) + 1 }); save(); throw creditStateChanged(reason) }
  let approvedLimit: number | null = null
  if (row.type === 'RELEASE_HELD_ORDER') {
    const info = row.heldOrder ? hooks.creditOrderInfo(row.heldOrder.orderId) : null
    if (!row.heldOrder || !info || !info.holdCredit || CLOSES_ORDER_REQUESTS.includes(info.status)) close('Đơn không còn bị giữ vì hạn mức.')
  } else {
    if (dealer.status !== 'ACTIVE') close('Đại lý không còn hoạt động.')
    if (approve) {
      approvedLimit = Number(body.approvedLimit ?? row.proposedLimit)
      dealer.history.push({ at, by: actor.name, action: 'CREDIT_TERMS', field: 'creditLimit', oldValue: String(dealer.creditLimit), newValue: String(approvedLimit), reason: `${row.requestCode}: ${note ?? 'Duyệt'}` })
      dealer.creditLimit = approvedLimit
    }
  }
  Object.assign(row, { status: approve ? 'APPROVED' : 'REJECTED', decidedBy: actor.name, decidedAt: at, decisionNote: note, approvedLimit, version: (row.version ?? 0) + 1 })
  save()
  // The order changes after the request is decided, so closing the order's other pending requests leaves this one as is.
  if (row.type === 'RELEASE_HELD_ORDER' && row.heldOrder) {
    if (approve) hooks.releaseCreditHold(row.heldOrder.orderId)
    else hooks.rejectOrder(row.heldOrder.orderId, note!, actor.name)
  }
  closeOrderRequests(debtOrderSource())
  return toCredit(row)
}

// ---- Router ----------------------------------------------------------------------------------------------------

/** Returns undefined for requests this module does not handle. `orders` lists the actor's orders (for the branch summary). */
export function mockDealerFinance(method: string | undefined, path: string, params: URLSearchParams, body: unknown, actor: MockActor,
  orders: (params: URLSearchParams) => PageResponse<RxOrderSummaryResponse>): unknown {
  if (!/^\/(dealers|branches|payment-requests|credit-requests|approval-requests|settings\/factory-bank-account)(\/|$)/.test(path)) return undefined
  closeOrderRequests(debtOrderSource())
  const input = (body ?? {}) as never
  if (method === 'POST') {
    if (path === '/dealers') return createDealer(input, actor)
    if (path === '/branches') return createBranch(input, actor)
    const reissue = /^\/(dealers|branches)\/(\d+)\/temporary-password$/.exec(path)
    if (reissue) return issueTemporaryPassword(reissue[1] === 'dealers' ? 'dealer' : 'branch', Number(reissue[2]), actor)
    const assign = /^\/dealers\/(\d+)\/sales-assignment$/.exec(path)
    if (assign) return reassignSales(Number(assign[1]), input, actor)
    if (path === '/payment-requests') return createRequest(input, actor)
    const action = /^\/payment-requests\/(\d+)\/(evidence|cancel)$/.exec(path)
    if (action) return action[2] === 'evidence' ? submitEvidence(Number(action[1]), input, actor) : cancelRequest(Number(action[1]), input, actor)
    const reconcile = /^\/payment-requests\/(\d+)\/(confirm|reject)$/.exec(path)
    if (reconcile) return reconcile[2] === 'confirm' ? confirmPayment(Number(reconcile[1]), input, actor) : rejectPayment(Number(reconcile[1]), input, actor)
    if (path === '/credit-requests') return createCreditLimitRequest(input, actor)
    if (path === '/approval-requests') return createDiscountRequest(input, actor)
    const decision = /^\/approval-requests\/(\d+)\/(approve|reject)$/.exec(path)
    if (decision) return decideApproval(Number(decision[1]), decision[2] === 'approve', input, actor)
    const credit = /^\/credit-requests\/(\d+)\/(approve|reject)$/.exec(path)
    if (credit) return decideCredit(Number(credit[1]), credit[2] === 'approve', input, actor)
    return undefined
  }
  if (method === 'PUT') {
    const verify = /^\/dealers\/(\d+)\/verify-code$/.exec(path)
    if (verify) return verifyDealerCode(Number(verify[1]), input, actor)
    const terms = /^\/dealers\/(\d+)\/credit-terms$/.exec(path)
    return terms ? updateCreditTerms(Number(terms[1]), input, actor) : undefined
  }
  if (method !== 'GET') return undefined

  if (path === '/settings/factory-bank-account') return db.settings.factoryBankAccount
  if (path === '/dealers') return listDealers(params, actor)
  // BE GET /dealers/{id}/sales-detail (Sales): FE reads only "created by" from it.
  const salesDetail = /^\/dealers\/(\d+)\/sales-detail$/.exec(path)
  if (salesDetail) return toDetail(assignedDealer(actor, Number(salesDetail[1])))
  if (path === '/dealers/by-code') {
    // BE develop 3ca57b3: exact code (case-insensitive) of a dealer assigned to the Sales; else 404; not Active → 409.
    requireRole(actor, 'SALES')
    const code = (params.get('dealerCode') ?? '').trim().toLowerCase()
    if (!code) throw new MockApiError(400, 'BAD_REQUEST', 'Enter a dealer code.')
    const found = state.dealers.find(dealer => dealer.dealerCode.toLowerCase() === code && dealer.salesEmployeeId === actor.employeeId)
    if (!found) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
    if (found.status !== 'ACTIVE') throw new MockApiError(409, 'DEALER_STATUS_NOT_ALLOWED', found.status)
    return toDetail(found)
  }
  if (path === '/dealers/creation-defaults') {
    requireRole(actor, 'SALES')
    const defaults: DealerCreationDefaults = {
      dealerCode: nextDealerCode(), defaultCreditLimit: newDealerCreditLimit(), defaultPaymentTermDays: defaultPaymentTermDays(),
 maxDiscountPercent: salesDiscountMax(),
    }
    return defaults
  }
  const dealerPath = /^\/dealers\/(\d+)(\/credit-status)?$/.exec(path)
  if (dealerPath) {
    const dealer = findDealer(actor, Number(dealerPath[1]))
    if (!dealerPath[2]) { if (actor.roles.includes('DEALER')) throw FORBIDDEN(); return toDetail(dealer) }
    const f = figures(dealer)
    const response: CreditStatusResponse = {
      dealerId: dealer.id, creditLimit: f.creditLimit, paymentTermDays: f.paymentTermDays, currentDebt: f.currentDebt, openOrders: f.openOrders,
      creditUsed: f.creditUsed, availableCredit: f.availableCredit, prepayment: f.prepayment, pendingPayments: f.pendingTotal,
      overdueCount: f.overdueCount, overdueAmount: f.overdueAmount, status: f.status,
      dueSoonCount: f.dueSoonCount, dueSoonAmount: f.dueSoonAmount,
      breakdown: actor.roles.includes('DEALER') ? null : breakdownOf(dealer, f),
    }
    return response
  }

  if (path === '/branches') {
    const keyword = keywordOf(params)
    const status = params.get('status'), dealerId = params.get('dealerId')
    const scope = visibleDealers(actor).filter(dealer => !dealerId || dealer.id === Number(dealerId))
    if (dealerId && !scope.length) throw NOT_FOUND()
    const rows = scope.flatMap(dealer => dealer.branches)
      .filter(branch => !keyword || has(branch.branchCode, keyword) || has(branch.nameBranch, keyword))
      .filter(branch => !status || branch.status === status)
      .sort((a, b) => a.branchCode.localeCompare(b.branchCode))
    return page(rows.map(toBranch), params)
  }
  const branch = /^\/branches\/(\d+)(\/order-summary)?$/.exec(path)
  if (branch) {
    const found = visibleDealers(actor).flatMap(dealer => dealer.branches).find(item => item.id === Number(branch[1]))
    if (!found) throw NOT_FOUND()
    if (!branch[2]) return toBranch(found)
    // GBR-DE-07: submitted orders only (no drafts), by status, with the retail total.
    const rows = orders(new URLSearchParams({ branchId: String(found.id), page: '0', size: '10000' })).content.filter(row => row.status !== 'DRAFT')
    const counts = new Map<OrderStatus, number>()
    rows.forEach(row => counts.set(row.status, (counts.get(row.status) ?? 0) + 1))
    const summary: BranchOrderSummaryResponse = {
      totalOrders: rows.length, byStatus: [...counts].map(([status, count]) => ({ status, count })),
      retailTotal: rows.reduce((sum, row) => sum + row.retailTotal, 0),
    }
    return summary
  }

  if (path === '/payment-requests/export') return exportRequests(params, actor)
  if (path === '/payment-requests') return listRequests(params, actor)
  const preview = /^\/payment-requests\/(\d+)\/allocation-preview$/.exec(path)
  if (preview) return allocationPreview(Number(preview[1]), params, actor)
  const request = /^\/payment-requests\/(\d+)$/.exec(path)
  if (request) return toRequest(findRequest(actor, Number(request[1])), actor)

  if (path === '/credit-requests') return listCreditRequests(params, actor)
  if (path === '/approval-requests') return listApprovalRequests(params, actor)
  const approval = /^\/(credit|approval)-requests\/(\d+)$/.exec(path)
  if (approval) return approval[1] === 'credit' ? toCredit(findApproval(state.creditRequests, Number(approval[2]), actor)) : toApproval(findApproval(state.approvalRequests, Number(approval[2]), actor))
  return undefined
}

/** Dealers assigned to a Sales (for the order list / order form scope of the Sales, GBR-CM-23). */
export function mockSalesDealerIds(employeeId: number | null): number[] {
  return state.dealers.filter(dealer => dealer.salesEmployeeId === employeeId).map(dealer => dealer.id)
}

/** GBR-CM-19: an order of a Sales above the permitted maximum creates an "Order discount" request for the Director. */
export function mockCreateOrderDiscountRequest(input: { dealerId: number; orderId: number; orderCode: string; total: number; discountPercent: number; reason: string; by: string }) {
  state.approvalRequests.unshift({
    id: nextId(state.approvalRequests), requestCode: code('AP', state.approvalRequests.map(row => row.requestCode)),
    type: 'ORDER_DISCOUNT', status: 'PENDING', dealerId: input.dealerId, requestedBy: input.by, requestedAt: now(), reason: input.reason,
    currentDiscount: state.dealers.find(dealer => dealer.id === input.dealerId)?.discountPercent ?? null, maxDiscount: salesDiscountMax(),
    requestedDiscount: input.discountPercent, order: { orderId: input.orderId, orderCode: input.orderCode, total: input.total }, warranty: null,
    decidedBy: null, decidedAt: null, decisionNote: null, closedReason: null,
  })
  save()
}

/**
 * Credit check on submission / resubmission without writing anything (file 00 §6): mockCreditCheck tells whether the
 * order would be held, so the order mock can ask for MSG-CM-34 first.
 *
 * Credit check on submission / resubmission (file 00 §6): the order is held when the credit used including it reaches the
 * limit; a "Release held order" request is then created by the system. Not held but at CREDIT_WARNING_PERCENT or more → warning
 * CREDIT_WARNING (MSG-CM-33). `excludeOrderId` (the order being submitted) is left out of the credit used whatever its
 * stored state, so the result does not depend on when the caller writes the order.
 */
export function mockCreditCheck(input: { dealerId: number; total: number; excludeOrderId: number }): { held: boolean; warning: boolean } {
  const dealer = state.dealers.find(item => item.id === input.dealerId)
  if (!dealer) return { held: false, warning: false }
  const f = figures(dealer, debtOrderSource().filter(order => order.orderId !== input.excludeOrderId))
  return { held: holdsForCredit(f, input.total), warning: warnsForCredit(f, input.total) }
}

/** Same check, and when held creates the "Release held order" request (call only once the user confirmed MSG-CM-34). */
export function mockCreditHold(input: { dealerId: number; orderId: number; orderCode: string; total: number; excludeOrderId: number }): { held: boolean; warning: boolean } {
  const dealer = state.dealers.find(item => item.id === input.dealerId)
  if (!dealer) return { held: false, warning: false }
  const f = figures(dealer, debtOrderSource().filter(order => order.orderId !== input.excludeOrderId))
  if (!holdsForCredit(f, input.total)) return { held: false, warning: warnsForCredit(f, input.total) }
  state.creditRequests.unshift({
    id: nextId(state.creditRequests), requestCode: code('CR', state.creditRequests.map(row => row.requestCode)),
    type: 'RELEASE_HELD_ORDER', status: 'PENDING', dealerId: dealer.id, requestedBy: 'Hệ thống', requestedAt: now(), reason: null,
    snapshot: snapshotOf(dealer, f), proposedLimit: null, approvedLimit: null,
    heldOrder: { orderId: input.orderId, orderCode: input.orderCode, total: input.total, holdReasons: ['OVER_LIMIT'] },
    decidedBy: null, decidedAt: null, decisionNote: null, closedReason: null,
  })
  save()
  return { held: true, warning: false }
}

/** Credit limits of the dealers that are not inactive: System Parameters warns when a new min / max excludes some (UC-SA-13 flow 4.1). */
export const mockDealerCreditLimits = () => state.dealers.filter(dealer => dealer.status !== 'INACTIVE').map(dealer => dealer.creditLimit)

/** Dealer record for the order mocks (header, branches, default discount), from the same state as the Sales screens. */
export function mockDealerById(id: number | null | undefined) {
  return state.dealers.find(dealer => dealer.id === id)
}

/** Payment term frozen on a newly delivered order: the dealer's term at that moment, default when it has none (always a number). */
export const mockDealerPaymentTerm = (id: number) => effectiveTerm(state.dealers.find(dealer => dealer.id === id)?.paymentTermDays)

/**
 * Dealer a Sales may order for (UC-DE-01 flow 1.1, GBR-CM-11): assigned to them and Active; otherwise 403 (MSG-CM-23).
 * The Sales code of the order code (GBR-CM-16) is the code in brackets of the Sales name on the mock data, e.g. KD001.
 */
export function mockSalesOrderDealer(actor: MockActor, id: number) {
  const dealer = assignedDealer(actor, id)
  if (dealer.status !== 'ACTIVE') throw new MockApiError(403, 'FORBIDDEN', 'The dealer is not active.')
  return dealer
}
