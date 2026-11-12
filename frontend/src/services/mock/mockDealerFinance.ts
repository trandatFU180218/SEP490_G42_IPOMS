import database from '@/data/mock-data.json'
import type { PageResponse } from '@/types/api'
import type {
  BranchOrderSummaryResponse, BranchResponse, BranchStatus, CreateBranchRequest, CreateDealerRequest, CreatedAccountResponse, CreditStatus,
  CreditStatusResponse, DealerAccountStatus, DealerCreationDefaults, DealerDetailResponse, DealerSummaryResponse, DealerTier,
} from '@/types/dealer'
import type {
  CreateDiscountRequest, CreatePaymentRequest, CreateTierRequest, CreditRequestResponse, DealerPaymentStatus, DiscountRequestResponse,
  FactoryBankAccount, PaymentEvidence, PaymentRequestPageResponse, PaymentRequestResponse, PaymentRequestStatus, SubmitEvidenceRequest,
} from '@/types/finance'
import type { OrderStatus, RxOrderSummaryResponse } from '@/types/order'
import { MockApiError, page, requireRole, type MockActor } from './mockShared'

/**
 * Dealer management and finance on `npm run dev:mock`:
 * - Dealer account (UC-DE-05…10): branches, credit status, payment requests of its own dealer; a Branch account gets 403 (GBR-DE-04).
 * - Sales (UC-SL-01…17): assigned dealers (salesEmployeeId = the Sales' employee id), create dealer / branch, debt,
 *   payment requests (CR-07: create, evidence, cancel), tier and discount requests.
 * - Accountant / Director: every dealer (read only here).
 * Changes are kept in localStorage so they survive a reload; the backend remains the source of truth.
 */
interface MockBranch { id: number; branchCode: string; nameBranch: string; address: string; contact: string; status: string; receiverName: string | null; email: string | null }
interface MockDealer {
  id: number; dealerCode: string; dealerName: string; codeTax: string; status: DealerAccountStatus; address: string; discountPercent: number
  codeVerified: boolean; contactPerson: string | null; phone: string | null; email: string | null; tierCode: string; discountNote: string | null
  salesEmployeeId: number; createdBy: string | null; createdAt: string | null; salesName: string | null; branches: MockBranch[]
}
interface MockCredit {
  dealerId: number; debtAtCutoff: number; overdueAtCutoff: number; lastCutoffDate: string | null; badDebt: boolean; debtWarning: boolean
  shippedOrders: { orderId: number; orderCode: string; branchName: string | null; shippedDate: string; wholesaleTotal: number }[]
}
type MockPaymentRequest = Omit<PaymentRequestResponse, 'dealerCode' | 'dealerName' | 'dealerStatus' | 'salesName' | 'salesPhone' | 'bankAccount' | 'evidenceSubmittedAt'>
type MockCreditRequest = Omit<CreditRequestResponse, 'dealerCode' | 'dealerName'>
type MockDiscountRequest = Omit<DiscountRequestResponse, 'dealerCode' | 'dealerName'>
interface State {
  dealers: MockDealer[]; credit: MockCredit[]; paymentRequests: MockPaymentRequest[]; creditRequests: MockCreditRequest[]; discountRequests: MockDiscountRequest[]
}

const db = database as unknown as State & { dealerTiers: DealerTier[]; settings: { maxDiscountPercent: number; factoryBankAccount: FactoryBankAccount | null } }
const accounts = database.accounts as { username: string; email: string; dealerId: number | null; branchId: number | null; employeeId: number | null; fullName: string }[]
const STORE = 'ipoms.mock.dealer-finance'
const SEED_VERSION = '1'
const TIERS = [...db.dealerTiers].sort((a, b) => a.rank - b.rank)

function load(): State {
  const seed = () => structuredClone({ dealers: db.dealers, credit: db.credit, paymentRequests: db.paymentRequests, creditRequests: db.creditRequests, discountRequests: db.discountRequests })
  try {
    const saved = JSON.parse(localStorage.getItem(STORE) ?? 'null') as { version: string; state: State } | null
    if (saved?.version === SEED_VERSION) return saved.state
  } catch { /* storage unavailable: start from the seed */ }
  return seed()
}
let state = load()
function save() { try { localStorage.setItem(STORE, JSON.stringify({ version: SEED_VERSION, state })) } catch { /* ignore */ } }

/** System parameter (GBR-CM-17): debt warning level, default 80% of the limit. */
const WARNING_LEVEL = 0.8
const NOT_FOUND = () => new MockApiError(404, 'NOT_FOUND', 'The record does not exist or you do not have access to it.')
const FORBIDDEN = () => new MockApiError(403, 'FORBIDDEN', 'You do not have permission to perform this action.')
const invalid = (field: string, message: string) => new MockApiError(400, 'VALIDATION_FAILED', message, [{ field, message }])
const now = () => new Date().toISOString()
const today = () => new Date().toLocaleDateString('sv-SE')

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
  if (!dealer || dealer.salesEmployeeId !== actor.employeeId) throw new MockApiError(403, 'OUT_OF_SCOPE', 'This dealer is not assigned to you.')
  return dealer
}

// ---- Debt figures (GBR-SL-26) -----------------------------------------------------------------------------------

const tierOf = (code: string) => TIERS.find(tier => tier.code === code) ?? TIERS[0]
function figures(dealer: MockDealer) {
  const credit = state.credit.find(row => row.dealerId === dealer.id)
  const cutoff = credit?.lastCutoffDate ?? null
  const confirmedAfter = state.paymentRequests.filter(row => row.dealerId === dealer.id && row.status === 'CONFIRMED' && (!cutoff || (row.receivedDate ?? '') > cutoff))
  const shipped = credit?.shippedOrders ?? []
  const debtAtCutoff = credit?.debtAtCutoff ?? 0
  const shippedTotal = shipped.reduce((sum, row) => sum + row.wholesaleTotal, 0)
  const confirmedTotal = confirmedAfter.reduce((sum, row) => sum + (row.confirmedAmount ?? 0), 0)
  const currentDebt = debtAtCutoff + shippedTotal - confirmedTotal
  const creditLimit = tierOf(dealer.tierCode).creditLimit
  const overdue = Math.max(0, (credit?.overdueAtCutoff ?? 0) - confirmedTotal)
  const pending = state.paymentRequests.filter(row => row.dealerId === dealer.id && ['WAITING_FOR_EVIDENCE', 'EVIDENCE_SUBMITTED', 'REJECTED'].includes(row.status))
  // GBR-DE-05 / GBR-SL-27: overdue and bad debt first, they hold every order.
  const status: CreditStatus = credit?.badDebt ? 'BAD_DEBT' : overdue > 0 ? 'OVERDUE' : currentDebt >= creditLimit ? 'OVER_LIMIT'
    : currentDebt >= creditLimit * WARNING_LEVEL ? 'NEAR_LIMIT' : 'NORMAL'
  return {
    creditLimit, currentDebt, availableCredit: creditLimit - currentDebt, overdueOver3Months: overdue, status, cutoff,
    debtWarning: !!credit && (credit.debtWarning || credit.overdueAtCutoff > 0), pendingTotal: pending.reduce((sum, row) => sum + row.amount, 0),
    breakdown: {
      debtAtCutoff, shippedAfterCutoff: shippedTotal, confirmedAfterCutoff: confirmedTotal, pendingPayments: pending.reduce((sum, row) => sum + row.amount, 0),
      orders: shipped, payments: confirmedAfter.map(row => ({ requestId: row.id, requestCode: row.requestCode, receivedDate: row.receivedDate ?? '', amount: row.confirmedAmount ?? 0 })),
    },
  }
}

function toSummary(dealer: MockDealer): DealerSummaryResponse {
  const f = figures(dealer)
  return {
    id: dealer.id, dealerCode: dealer.dealerCode, codeVerified: dealer.codeVerified, dealerName: dealer.dealerName, taxCode: dealer.codeTax,
    contactPerson: dealer.contactPerson, phone: dealer.phone, branchCount: dealer.branches.length, status: dealer.status, tierCode: dealer.tierCode,
    creditLimit: f.creditLimit, currentDebt: f.currentDebt, availableCredit: f.availableCredit, overdueOver3Months: f.overdueOver3Months,
    pendingPayments: f.pendingTotal, creditStatus: f.status, debtWarning: f.debtWarning, lastCutoffDate: f.cutoff,
  }
}
function toDetail(dealer: MockDealer): DealerDetailResponse {
  return {
    ...toSummary(dealer), address: dealer.address, email: dealer.email, discountPercent: dealer.discountPercent, discountNote: dealer.discountNote,
    salesName: dealer.salesName, createdBy: dealer.createdBy, createdAt: dealer.createdAt, loginLocked: dealer.status !== 'ACTIVE', maxDiscountPercent: db.settings.maxDiscountPercent,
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

function listDealers(params: URLSearchParams, actor: MockActor): PageResponse<DealerSummaryResponse> {
  const keyword = keywordOf(params)
  const status = params.get('status'), creditStatus = params.get('creditStatus'), warningOnly = params.get('debtWarningOnly') === 'true'
  const rows = visibleDealers(actor).map(toSummary)
    .filter(row => !keyword || has(row.dealerCode, keyword) || has(row.dealerName, keyword) || has(row.taxCode, keyword) || has(row.phone, keyword))
    .filter(row => (!status || row.status === status) && (!creditStatus || row.creditStatus === creditStatus) && (!warningOnly || row.debtWarning))
  if (params.get('sort') === 'availableCredit') rows.sort((a, b) => a.availableCredit - b.availableCredit || a.dealerCode.localeCompare(b.dealerCode))
  else rows.sort((a, b) => a.dealerCode.localeCompare(b.dealerCode))
  return page(rows, params)
}

// ---- Create dealer / branch (UC-SL-03/04) ------------------------------------------------------------------------

const TAX = /^(\d{10}|\d{13})$/, PHONE = /^0\d{9}$/, EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/
const emailTaken = (email: string) => {
  const value = email.trim().toLowerCase()
  return accounts.some(account => account.email.toLowerCase() === value)
    || state.dealers.some(dealer => dealer.email?.toLowerCase() === value || dealer.branches.some(branch => branch.email?.toLowerCase() === value))
}
function required(body: Record<string, unknown>, fields: string[]) {
  for (const field of fields) if (!String(body[field] ?? '').trim()) throw invalid(field, 'This field is required.')
  for (const field of fields) if (String(body[field]).length > 255) throw invalid(field, 'Max 255 characters.')
}
const nextDealerCode = () => `TMP${41000 + Math.max(...state.dealers.map(dealer => dealer.id)) + 1}`

function createDealer(body: CreateDealerRequest, actor: MockActor): CreatedAccountResponse<DealerDetailResponse> {
  requireRole(actor, 'SALES')
  required(body as unknown as Record<string, unknown>, ['dealerName', 'taxCode', 'address', 'contactPerson', 'phone', 'email'])
  if (!TAX.test(body.taxCode)) throw invalid('taxCode', 'Invalid tax code.')
  if (!PHONE.test(body.phone)) throw invalid('phone', 'Invalid phone.')
  if (!EMAIL.test(body.email)) throw invalid('email', 'Invalid email.')
  if (!(body.discountPercent >= 0 && body.discountPercent <= 100)) throw invalid('discountPercent', 'Out of range.')
  if ((body.discountNote ?? '').length > 255) throw invalid('discountNote', 'Max 255 characters.')
  // GBR-SL-06: tax code and email block; same phone or same name + address only warn.
  if (state.dealers.some(dealer => dealer.codeTax === body.taxCode)) throw new MockApiError(409, 'DUPLICATE_TAX_CODE', 'Tax code already registered.', [{ field: 'taxCode', message: 'duplicate' }])
  if (emailTaken(body.email)) throw new MockApiError(409, 'DUPLICATE_EMAIL', 'Email already used.', [{ field: 'email', message: 'duplicate' }])
  const similar = state.dealers.find(dealer => dealer.phone === body.phone
    || (dealer.dealerName.trim().toLowerCase() === body.dealerName.trim().toLowerCase() && dealer.address.trim().toLowerCase() === body.address.trim().toLowerCase()))
  if (similar && !body.confirmSimilar) throw new MockApiError(409, 'SIMILAR_DEALER', similar.dealerCode)
  const overMax = body.discountPercent > db.settings.maxDiscountPercent
  if (overMax && !(body.overMaxReason ?? '').trim()) throw new MockApiError(422, 'DISCOUNT_REASON_REQUIRED', 'A reason is required above the maximum discount.')
  const id = Math.max(...state.dealers.map(dealer => dealer.id)) + 1
  const defaultTier = TIERS.find(tier => tier.isDefault) ?? TIERS[0]
  const dealer: MockDealer = {
    id, dealerCode: nextDealerCode(), dealerName: body.dealerName.trim(), codeTax: body.taxCode, status: overMax ? 'PENDING_APPROVAL' : 'ACTIVE',
    address: body.address.trim(), discountPercent: body.discountPercent, codeVerified: false, contactPerson: body.contactPerson.trim(), phone: body.phone,
    email: body.email.trim(), tierCode: defaultTier.code, discountNote: body.discountNote?.trim() || null, salesEmployeeId: actor.employeeId ?? 0,
    createdBy: actor.name, createdAt: now(), salesName: actor.name, branches: [],
  }
  state.dealers.push(dealer)
  state.credit.push({ dealerId: id, debtAtCutoff: 0, overdueAtCutoff: 0, lastCutoffDate: null, badDebt: false, debtWarning: false, shippedOrders: [] })
  if (overMax) state.discountRequests.unshift({
    id: Math.max(0, ...state.discountRequests.map(row => row.id)) + 1, requestCode: code('CK', state.discountRequests.map(row => row.requestCode)),
    type: 'NEW_DEALER_TERMS', status: 'PENDING', dealerId: id, requestedBy: actor.name, requestedAt: now(), reason: body.overMaxReason!.trim(),
    currentDiscount: null, maxDiscount: db.settings.maxDiscountPercent, requestedDiscount: body.discountPercent, defaultCreditLimit: defaultTier.creditLimit,
    order: null, decidedBy: null, decidedAt: null, decisionNote: null, closedReason: null,
  })
  save()
  return { record: toDetail(dealer), emailSent: !overMax }
}

function createBranch(body: CreateBranchRequest, actor: MockActor): CreatedAccountResponse<BranchResponse> {
  const dealer = assignedDealer(actor, Number(body.dealerId))
  if (!['ACTIVE', 'PENDING_APPROVAL'].includes(dealer.status)) throw new MockApiError(409, 'DEALER_STATUS_NOT_ALLOWED', dealer.status)
  required(body as unknown as Record<string, unknown>, ['branchName', 'deliveryAddress', 'receiverName', 'phone', 'email'])
  if (!PHONE.test(body.phone)) throw invalid('phone', 'Invalid phone.')
  if (!EMAIL.test(body.email)) throw invalid('email', 'Invalid email.')
  if (dealer.branches.some(branch => branch.nameBranch.trim().toLowerCase() === body.branchName.trim().toLowerCase()))
    throw new MockApiError(409, 'DUPLICATE_BRANCH_NAME', 'Branch name already used.', [{ field: 'branchName', message: 'duplicate' }])
  if (emailTaken(body.email)) throw new MockApiError(409, 'DUPLICATE_EMAIL', 'Email already used.', [{ field: 'email', message: 'duplicate' }])
  const id = Math.max(0, ...state.dealers.flatMap(item => item.branches.map(branch => branch.id))) + 1
  const branchCode = String(Math.max(100, ...dealer.branches.map(branch => Number(branch.branchCode) || 0)) + 1)
  const branch: MockBranch = { id, branchCode, nameBranch: body.branchName.trim(), address: body.deliveryAddress.trim(), contact: body.phone,
    status: 'ACTIVE', receiverName: body.receiverName.trim(), email: body.email.trim() }
  dealer.branches.push(branch)
  save()
  return { record: toBranch(branch), emailSent: dealer.status === 'ACTIVE' }
}

// ---- Payment requests (CR-07) -------------------------------------------------------------------------------------

/** GBR-DE-09: Evidence submitted and Rejected are both "Under review" for the dealer. */
const dealerStatus = (status: PaymentRequestStatus): DealerPaymentStatus =>
  status === 'EVIDENCE_SUBMITTED' || status === 'REJECTED' ? 'UNDER_REVIEW' : status
const code = (prefix: string, existing: string[]) => {
  const yymm = new Date().toISOString().slice(2, 7).replace('-', '')
  const n = Math.max(0, ...existing.filter(value => value.startsWith(`${prefix}-${yymm}-`)).map(value => Number(value.split('-').at(-1)) || 0)) + 1
  return `${prefix}-${yymm}-${String(n).padStart(3, '0')}`
}

function toRequest(row: MockPaymentRequest, actor: MockActor): PaymentRequestResponse {
  const dealer = state.dealers.find(item => item.id === row.dealerId)!
  const forDealer = actor.roles.includes('DEALER')
  const salesAccount = accounts.find(account => account.employeeId === dealer.salesEmployeeId)
  const full: PaymentRequestResponse = {
    ...row, dealerCode: dealer.dealerCode, dealerName: dealer.dealerName, dealerStatus: dealerStatus(row.status), salesName: dealer.salesName,
    salesPhone: salesAccount ? '0909 000 004' : null, bankAccount: db.settings.factoryBankAccount,
    evidenceSubmittedAt: row.evidences[0]?.submittedAt ?? null,
  }
  // GBR-DE-09: evidence, reasons, internal notes and the debt at creation are not sent to the dealer.
  return forDealer ? { ...full, status: full.dealerStatus === 'UNDER_REVIEW' ? 'EVIDENCE_SUBMITTED' : row.status, debtAtCreation: null, cancelReason: null, evidences: [] } : full
}
function findRequest(actor: MockActor, id: number): MockPaymentRequest {
  const ids = new Set(visibleDealers(actor).map(dealer => dealer.id))
  const row = state.paymentRequests.find(item => item.id === id && ids.has(item.dealerId))
  if (!row) throw NOT_FOUND()
  return row
}

function listRequests(params: URLSearchParams, actor: MockActor): PaymentRequestPageResponse {
  const keyword = keywordOf(params)
  const forDealer = actor.roles.includes('DEALER')
  const status = params.get('status'), dealerId = params.get('dealerId')
  const from = params.get('fromDate'), to = params.get('toDate')
  if (from && to && from > to) throw invalid('fromDate', 'The start date cannot be later than the end date.')
  const dealers = visibleDealers(actor)
  if (dealerId && !dealers.some(dealer => dealer.id === Number(dealerId))) throw new MockApiError(403, 'OUT_OF_SCOPE', 'This dealer is not assigned to you.')
  const ids = new Set(dealers.map(dealer => dealer.id))
  const rows = state.paymentRequests.filter(row => ids.has(row.dealerId) && (!dealerId || row.dealerId === Number(dealerId))).map(row => toRequest(row, actor))
    .filter(row => !keyword || has(row.requestCode, keyword) || has(row.transferContent, keyword) || (!forDealer && (has(row.dealerCode, keyword) || has(row.dealerName, keyword))))
    .filter(row => (!from || row.createdAt.slice(0, 10) >= from) && (!to || row.createdAt.slice(0, 10) <= to))
  const statusOf = (row: PaymentRequestResponse) => forDealer ? row.dealerStatus : row.status
  const filtered = rows.filter(row => !status || statusOf(row) === status).sort((a, b) => b.createdAt.localeCompare(a.createdAt))
  const states: string[] = forDealer ? ['WAITING_FOR_EVIDENCE', 'UNDER_REVIEW', 'CONFIRMED', 'CANCELLED'] : ['WAITING_FOR_EVIDENCE', 'EVIDENCE_SUBMITTED', 'CONFIRMED', 'REJECTED', 'CANCELLED']
  // Summary of the filtered rows (keyword + dealer + dates); the status filter itself is applied to the list only, so the tiles keep their figures.
  const summary = states.map(state => {
    const group = rows.filter(row => statusOf(row) === state)
    return { status: state as PaymentRequestStatus, count: group.length, amount: group.reduce((sum, row) => sum + row.amount, 0) }
  })
  return { ...page(filtered, params), summary }
}

function createRequest(body: CreatePaymentRequest, actor: MockActor): PaymentRequestResponse {
  const dealer = assignedDealer(actor, Number(body.dealerId))
  if (dealer.status !== 'ACTIVE') throw new MockApiError(403, 'OUT_OF_SCOPE', 'The dealer is not active.')
  if (!db.settings.factoryBankAccount) throw new MockApiError(409, 'BANK_ACCOUNT_NOT_SET', 'The factory bank account has not been set up.')
  const amount = Number(body.amount)
  if (!Number.isInteger(amount)) throw invalid('amount', 'Whole number required.')
  if (amount <= 0 || amount > 999_999_999_999) throw invalid('amount', 'Out of range.')
  if ((body.note ?? '').length > 255) throw invalid('note', 'Max 255 characters.')
  const debt = figures(dealer).currentDebt
  if (amount > debt && !body.confirmAboveDebt) throw new MockApiError(409, 'AMOUNT_ABOVE_DEBT', String(debt))
  const requestCode = code('YC', state.paymentRequests.map(row => row.requestCode))
  const row: MockPaymentRequest = {
    id: Math.max(0, ...state.paymentRequests.map(item => item.id)) + 1, dealerId: dealer.id, requestCode, amount, note: body.note?.trim() || null,
    transferContent: `${requestCode} ${dealer.dealerCode} THANH TOAN CONG NO`, status: 'WAITING_FOR_EVIDENCE', createdBy: actor.name, createdAt: now(),
    debtAtCreation: debt, confirmedAmount: null, receivedDate: null, confirmedBy: null, confirmedAt: null, cancelledBy: null, cancelledAt: null, cancelReason: null, evidences: [],
  }
  state.paymentRequests.unshift(row)
  save()
  return toRequest(row, actor)
}

function submitEvidence(id: number, body: SubmitEvidenceRequest & { fileNames?: string[] }, actor: MockActor): PaymentRequestResponse {
  const row = findRequest(actor, id)
  assignedDealer(actor, row.dealerId)
  if (!['WAITING_FOR_EVIDENCE', 'REJECTED'].includes(row.status)) throw new MockApiError(409, 'PAYMENT_REQUEST_STATE_CHANGED', row.status)
  if (!body.transferDate) throw invalid('transferDate', 'This field is required.')
  if (body.transferDate > today() || body.transferDate < row.createdAt.slice(0, 10)) throw invalid('transferDate', 'Out of range.')
  const reference = (body.bankReference ?? '').trim()
  if (!reference) throw invalid('bankReference', 'This field is required.')
  if (reference.length > 50) throw invalid('bankReference', 'Max 50 characters.')
  if ((body.note ?? '').length > 255) throw invalid('note', 'Max 255 characters.')
  const files = body.fileNames ?? []
  if (files.length < 1 || files.length > 5) throw invalid('files', 'Attach 1 to 5 files.')
  if (state.paymentRequests.some(other => other.id !== row.id && other.dealerId === row.dealerId && other.evidences.some(item => item.bankReference === reference)))
    throw new MockApiError(409, 'DUPLICATE_BANK_REFERENCE', 'Bank reference already used.', [{ field: 'bankReference', message: 'duplicate' }])
  const evidence: PaymentEvidence = {
    id: Math.max(0, ...state.paymentRequests.flatMap(item => item.evidences.map(e => e.id))) + 1, submittedBy: actor.name, submittedAt: now(),
    transferDate: body.transferDate, bankReference: reference, note: body.note?.trim() || null,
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
  if (!['WAITING_FOR_EVIDENCE', 'REJECTED'].includes(row.status)) throw new MockApiError(409, 'PAYMENT_REQUEST_STATE_CHANGED', row.status)
  const reason = (body.reason ?? '').trim()
  if (!reason) throw invalid('reason', 'This field is required.')
  if (reason.length > 255) throw invalid('reason', 'Max 255 characters.')
  Object.assign(row, { status: 'CANCELLED', cancelledBy: actor.name, cancelledAt: now(), cancelReason: reason })
  save()
  return toRequest(row, actor)
}

// ---- Tier and discount requests (UC-SL-12…15) -----------------------------------------------------------------------

const withDealer = <T extends { dealerId: number }>(row: T) => {
  const dealer = state.dealers.find(item => item.id === row.dealerId)!
  return { ...row, dealerCode: dealer.dealerCode, dealerName: dealer.dealerName }
}
function listApprovals<T extends { dealerId: number; requestedAt: string; status: string }>(rows: T[], params: URLSearchParams, actor: MockActor) {
  const ids = new Set(visibleDealers(actor).map(dealer => dealer.id))
  const dealerId = params.get('dealerId'), status = params.get('status')
  return page(rows.filter(row => ids.has(row.dealerId) && (!dealerId || row.dealerId === Number(dealerId)) && (!status || row.status === status))
    .sort((a, b) => b.requestedAt.localeCompare(a.requestedAt)).map(withDealer), params)
}
function findApproval<T extends { id: number; dealerId: number }>(rows: T[], id: number, actor: MockActor) {
  const ids = new Set(visibleDealers(actor).map(dealer => dealer.id))
  const row = rows.find(item => item.id === id && ids.has(item.dealerId))
  if (!row) throw NOT_FOUND()
  return withDealer(row)
}

function createTierRequest(body: CreateTierRequest, actor: MockActor): CreditRequestResponse {
  const dealer = assignedDealer(actor, Number(body.dealerId))
  if (dealer.status !== 'ACTIVE') throw new MockApiError(409, 'DEALER_NOT_ACTIVE', dealer.status)
  const current = tierOf(dealer.tierCode), wanted = TIERS.find(tier => tier.code === body.tierCode)
  if (!wanted || wanted.rank <= current.rank) throw invalid('tierCode', 'The tier must be higher than the current tier.')
  const reason = (body.reason ?? '').trim()
  if (!reason) throw invalid('reason', 'This field is required.')
  if (reason.length > 500) throw invalid('reason', 'Max 500 characters.')
  const pending = state.creditRequests.find(row => row.dealerId === dealer.id && row.type === 'RAISE_TIER' && row.status === 'PENDING')
  if (pending) throw new MockApiError(409, 'TIER_REQUEST_PENDING', pending.requestCode)
  const f = figures(dealer)
  const row: MockCreditRequest = {
    id: Math.max(0, ...state.creditRequests.map(item => item.id)) + 1, requestCode: code('HM', state.creditRequests.map(item => item.requestCode)),
    type: 'RAISE_TIER', status: 'PENDING', dealerId: dealer.id, requestedBy: actor.name, requestedAt: now(), reason,
    snapshot: { tierCode: current.code, creditLimit: f.creditLimit, currentDebt: f.currentDebt, availableCredit: f.availableCredit },
    requestedTier: { code: wanted.code, creditLimit: wanted.creditLimit }, heldOrder: null, decidedBy: null, decidedAt: null, decisionNote: null, closedReason: null,
  }
  state.creditRequests.unshift(row)
  save()
  return withDealer(row)
}

function createDiscountRequest(body: CreateDiscountRequest, actor: MockActor): DiscountRequestResponse {
  const dealer = assignedDealer(actor, Number(body.dealerId))
  if (dealer.status !== 'ACTIVE') throw new MockApiError(409, 'DEALER_NOT_ACTIVE', dealer.status)
  const value = Number(body.discountPercent)
  if (!Number.isFinite(value) || value < 0 || value > 100) throw invalid('discountPercent', 'Out of range.')
  if (value === dealer.discountPercent) throw invalid('discountPercent', 'Same as the current discount.')
  const reason = (body.reason ?? '').trim()
  if (!reason) throw invalid('reason', 'This field is required.')
  if (reason.length > 500) throw invalid('reason', 'Max 500 characters.')
  const pending = state.discountRequests.find(row => row.dealerId === dealer.id && row.type === 'DEALER_DISCOUNT' && row.status === 'PENDING')
  if (pending) throw new MockApiError(409, 'DISCOUNT_REQUEST_PENDING', pending.requestCode)
  const row: MockDiscountRequest = {
    id: Math.max(0, ...state.discountRequests.map(item => item.id)) + 1, requestCode: code('CK', state.discountRequests.map(item => item.requestCode)),
    type: 'DEALER_DISCOUNT', status: 'PENDING', dealerId: dealer.id, requestedBy: actor.name, requestedAt: now(), reason,
    currentDiscount: dealer.discountPercent, maxDiscount: db.settings.maxDiscountPercent, requestedDiscount: value, defaultCreditLimit: null, order: null,
    decidedBy: null, decidedAt: null, decisionNote: null, closedReason: null,
  }
  state.discountRequests.unshift(row)
  save()
  return withDealer(row)
}

// ---- Router ----------------------------------------------------------------------------------------------------

/** Returns undefined for requests this module does not handle. `orders` lists the actor's orders (for the branch summary). */
export function mockDealerFinance(method: string | undefined, path: string, params: URLSearchParams, body: unknown, actor: MockActor,
  orders: (params: URLSearchParams) => PageResponse<RxOrderSummaryResponse>): unknown {
  const input = (body ?? {}) as never
  if (method === 'POST') {
    if (path === '/dealers') return createDealer(input, actor)
    if (path === '/branches') return createBranch(input, actor)
    if (path === '/payment-requests') return createRequest(input, actor)
    const action = /^\/payment-requests\/(\d+)\/(evidence|cancel)$/.exec(path)
    if (action) return action[2] === 'evidence' ? submitEvidence(Number(action[1]), input, actor) : cancelRequest(Number(action[1]), input, actor)
    if (path === '/credit-requests') return createTierRequest(input, actor)
    if (path === '/discount-requests') return createDiscountRequest(input, actor)
    return undefined
  }
  if (method !== 'GET') return undefined

  if (path === '/catalog/dealer-tiers') return TIERS
  if (path === '/settings/factory-bank-account') return db.settings.factoryBankAccount
  if (path === '/dealers') return listDealers(params, actor)
  if (path === '/dealers/creation-defaults') {
    requireRole(actor, 'SALES')
    const defaults: DealerCreationDefaults = { dealerCode: nextDealerCode(), defaultTier: TIERS.find(tier => tier.isDefault) ?? TIERS[0], maxDiscountPercent: db.settings.maxDiscountPercent }
    return defaults
  }
  const dealerPath = /^\/dealers\/(\d+)(\/credit-status)?$/.exec(path)
  if (dealerPath) {
    const dealer = findDealer(actor, Number(dealerPath[1]))
    if (!dealerPath[2]) { if (actor.roles.includes('DEALER')) throw FORBIDDEN(); return toDetail(dealer) }
    const f = figures(dealer)
    const response: CreditStatusResponse = {
      dealerId: dealer.id, creditLimit: f.creditLimit, currentDebt: f.currentDebt, availableCredit: f.availableCredit, overdueOver3Months: f.overdueOver3Months,
      status: f.status, lastCutoffDate: f.cutoff, debtWarning: f.debtWarning, breakdown: actor.roles.includes('DEALER') ? null : f.breakdown,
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
    // GBR-DE-07: submitted orders only (no drafts), by status, with the retail total; no paid amount (GBR-CM-25).
    const rows = orders(new URLSearchParams({ branchId: String(found.id), page: '0', size: '10000' })).content.filter(row => row.status !== 'DRAFT')
    const counts = new Map<OrderStatus, number>()
    rows.forEach(row => counts.set(row.status, (counts.get(row.status) ?? 0) + 1))
    const summary: BranchOrderSummaryResponse = {
      totalOrders: rows.length, byStatus: [...counts].map(([status, count]) => ({ status, count })),
      retailTotal: rows.reduce((sum, row) => sum + row.retailTotal, 0),
    }
    return summary
  }

  if (path === '/payment-requests') return listRequests(params, actor)
  const request = /^\/payment-requests\/(\d+)$/.exec(path)
  if (request) return toRequest(findRequest(actor, Number(request[1])), actor)

  if (path === '/credit-requests') return listApprovals(state.creditRequests, params, actor)
  if (path === '/discount-requests') return listApprovals(state.discountRequests, params, actor)
  const approval = /^\/(credit|discount)-requests\/(\d+)$/.exec(path)
  if (approval) return approval[1] === 'credit' ? findApproval(state.creditRequests, Number(approval[2]), actor) : findApproval(state.discountRequests, Number(approval[2]), actor)
  return undefined
}

/** Dealers assigned to a Sales (for the order list / order form scope of the Sales, GBR-CM-23). */
export function mockSalesDealerIds(employeeId: number | null): number[] {
  return state.dealers.filter(dealer => dealer.salesEmployeeId === employeeId).map(dealer => dealer.id)
}

/** GBR-CM-19: an order of a Sales above the permitted maximum creates an "Order discount" request for the Director. */
export function mockCreateOrderDiscountRequest(input: { dealerId: number; orderId: number; orderCode: string; total: number; discountPercent: number; reason: string; by: string }) {
  state.discountRequests.unshift({
    id: Math.max(0, ...state.discountRequests.map(row => row.id)) + 1, requestCode: code('CK', state.discountRequests.map(row => row.requestCode)),
    type: 'ORDER_DISCOUNT', status: 'PENDING', dealerId: input.dealerId, requestedBy: input.by, requestedAt: now(), reason: input.reason,
    currentDiscount: null, maxDiscount: db.settings.maxDiscountPercent, requestedDiscount: input.discountPercent, defaultCreditLimit: null,
    order: { orderId: input.orderId, orderCode: input.orderCode, total: input.total }, decidedBy: null, decidedAt: null, decisionNote: null, closedReason: null,
  })
  save()
}

/** Dealer record for the RX order mock (header, branches, default discount), from the same state as the Sales screens. */
export function mockDealerById(id: number | null | undefined) {
  return state.dealers.find(dealer => dealer.id === id)
}

/**
 * Dealer a Sales may order for (UC-DE-01 flow 1.1, GBR-CM-11): assigned to them and Active; otherwise 403 (MSG-CM-23).
 * The Sales code of the order code (GBR-CM-16) is the code in brackets of the Sales name on the mock data, e.g. KD001.
 */
export function mockSalesOrderDealer(actor: MockActor, id: number) {
  const dealer = assignedDealer(actor, id)
  if (dealer.status !== 'ACTIVE') throw new MockApiError(403, 'OUT_OF_SCOPE', 'The dealer is not active.')
  return dealer
}
