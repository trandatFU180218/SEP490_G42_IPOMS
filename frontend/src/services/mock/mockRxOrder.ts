import type { SeedTechnicalLimit } from './mockShared'
import { getOrderFieldErrors } from '@/utils/zenoptic/orderValidation.mjs'
import { requestReference } from '@/utils/zenoptic/orderRequest'
import { analyzeTechnicalLimits } from '@/utils/zenoptic/technicalLimits.mjs'
import { analyzeSmartThinMcomp } from '@/utils/zenoptic/smartThinMcomp.mjs'
import database from '@/data/mock-data.json'
import type {
  AdditionalServiceResponse, LensCatalogItem, CreateRecallRequest, OrderItemResponse, OrderReturnSource, OrderStatus,
  RxOrderResponse, RxOrderSummaryResponse, SaveRxOrderRequest, SubmitRxOrderRequest,
} from '@/types/order'
import type { BranchOptionResponse, DealerResponse } from '@/types/api'
import { nextDeliveredDate } from '@/constants/creditRules'
import { factoryDate, factoryDateTime, factoryToday, factoryYearMonth } from '@/constants/dateRules'
import { CUSTOMER_NAME_MAX, DISCOUNT_REASON_MAX, EDITABLE_RETURNED_STATUS, MAX_ORDER_ITEMS, ORDER_NOTE_MAX, STORE_STAFF_MAX, ORDER_RETURN_REASON_MAX, pairTypeOf, returnedOrderChanges, salesOrderTotal, type ChangeLabels } from '@/constants/orderRules'
import {
  mockCloseOrderRequests, mockCreateOrderDiscountRequest, mockCreditCheck, mockCreditHold, mockDealerById, mockDealerPaymentTerm, mockSalesDealerIds,
  mockSalesOrderDealer, type DebtOrderSource,
} from './mockDealerFinance'
import { CS_STAFF, DIRECTOR, daysAgo } from './mockFinanceSeed'
import { createRecallRequest, hasPendingRecall, pendingRecallOf, recallRequestsOf } from './mockRecall'
import { MockApiError, requireRole, type MockActor } from './mockShared'

/**
 * RX order entry for dealer accounts and for the Sales on behalf of an assigned dealer (UC-DE-01, flow 1.1; GBR-CM-11…20) on
 * `npm run dev:mock`: order-form master data, drafts and
 * submission. Orders created here live in localStorage next to the production seed; GET /rx-orders merges both
 * (see mockProduction). The backend remains the source of truth.
 */
const KEY = 'ipoms.mock.rx-orders'
const SEED_VERSION = '13'
/** Ids of orders created on the form start here so they never clash with the production seed. */
const FIRST_ID = 9001

interface MockDealer {
  id: number; dealerCode: string; dealerName: string; codeTax: string | null; status: string; address: string
  discountPercent: number; salesName: string | null
  branches: { id: number; branchCode: string; nameBranch: string; address: string; contact: string; status: string }[]
}
const catalog = database.catalog as unknown as {
  lenses: LensCatalogItem[]; additionalServices: (AdditionalServiceResponse & { status: string })[]
  technicalLimits: SeedTechnicalLimit[]
}
/** Dealers come from the same state as the Sales screens (dealers created by a Sales can receive orders). */
const dealerById = (id: number | null | undefined) => mockDealerById(id) as unknown as MockDealer | undefined
const seedCodes = (database.production.orders as { orderCode: string }[]).map(order => order.orderCode)

/** Stored order: the response plus who created it (drafts are visible to their creator only, GBR-CM-18). */
type StoredOrder = RxOrderResponse & {
  creator: string
  /** Sales code of the order code when a Sales placed it (GBR-CM-16). */
  sourceCode?: string | null
  /** Payment term of the dealer frozen when the order was delivered (always set then; a later change applies to later deliveries). */
  paymentTermDays?: number | null
}
/** taken: orders CS received (moved to the production store); their id and code stay used, so new orders never reuse them. */
interface State { seedVersion: string; orders: StoredOrder[]; taken?: { id: number; orderCode: string | null }[] }
/** Id of a new form order: above every order of this store and every order CS already received. */
const nextOrderId = (state: State) => Math.max(FIRST_ID - 1, ...state.orders.map(order => order.id), ...(state.taken ?? []).map(order => order.id)) + 1

function read(): State {
  try {
    const saved = localStorage.getItem(KEY)
    const state = saved ? JSON.parse(saved) as State : null
    if (state?.seedVersion === SEED_VERSION) return state
  } catch { /* fall back to an empty store */ }
  return { seedVersion: SEED_VERSION, orders: seedOrders() }
}
function write(state: State) {
  // The first delivery status sets delivered_date once (debt starts, file 00 §6), whichever handler wrote it.
  const today = factoryToday()
  for (const order of state.orders) {
    const delivered = nextDeliveredDate(order.status, order.deliveredDate, today)
    if (delivered && !order.deliveredDate) Object.assign(order, { deliveredDate: delivered, paymentTermDays: mockDealerPaymentTerm(order.dealerId) })
  }
  try { localStorage.setItem(KEY, JSON.stringify(state)) } catch { throw new MockApiError(507, 'MOCK_STORAGE_FULL', 'Unable to save the order in this browser.') }
}

const creatorOf = (actor: MockActor) => `${actor.dealerId ?? '-'}/${actor.branchId ?? '-'}/${actor.name}`
const isDealer = (actor: MockActor) => actor.roles.includes('DEALER')
const isSales = (actor: MockActor) => actor.roles.includes('SALES')
const salesCodeOf = (dealer: MockDealer) => /\(([^)]+)\)\s*$/.exec(dealer.salesName ?? '')?.[1] ?? null

function dealerOf(actor: MockActor): MockDealer {
  const dealer = dealerById(actor.dealerId)
  if (!dealer) throw new MockApiError(403, 'FORBIDDEN', 'This action is not available for the current role.')
  return dealer
}

/** GBR-CM-23: Branch sees its branch, Head Office its dealer; drafts only their creator. Staff roles are not limited here. */
function visible(order: StoredOrder, actor: MockActor): boolean {
  if (order.status === 'DRAFT' && order.creator !== creatorOf(actor)) return false
  if (isSales(actor)) return mockSalesDealerIds(actor.employeeId).includes(order.dealerId)
  if (actor.dealerId == null) return true
  return order.dealerId === actor.dealerId && (actor.branchId == null || order.branchId === actor.branchId)
}

/** lens_product.lw_code (DB V11 16/11), read through order_item.lens_product_id; the mock catalog keeps it as nameLw. */
const lwCodeOf = (lensId: number) => catalog.lenses.find(lens => lens.id === lensId)?.nameLw || null

/** Dealer screens never receive discount or net amount (GBR-CM-08). */
function forActor<T extends { total: number | null }>(order: T, actor: MockActor): T {
  if (!isDealer(actor)) return order
  if (!('discountPercent' in order)) return { ...order, total: null }
  const full = order as unknown as RxOrderResponse
  const content = full.returnedContent && { ...full.returnedContent, businessPriceMode: undefined, discountPercent: undefined, netAmount: undefined }
  const resubmission = full.lastResubmission && { ...full.lastResubmission, changedFields: full.lastResubmission.changedFields.filter(row => row.field !== 'discount') }
  return { ...order, discountPercent: null, discountAmount: null, total: null, returnedContent: content ?? null, lastResubmission: resubmission ?? null }
}

/** GET /dealers/me (develop DealerController#getMyDealer): DealerResponse + the header fields the FE keeps (GBR-CM-11). */
function myDealer(actor: MockActor): DealerResponse {
  requireRole(actor, 'DEALER')
  const dealer = dealerOf(actor)
  return { id: dealer.id, dealerCode: dealer.dealerCode, name: dealer.dealerName, taxCode: dealer.codeTax, defaultDiscountPct: dealer.discountPercent,
    salesName: dealer.salesName, salesEmployeeCode: salesCodeOf(dealer), address: dealer.address }
}

/**
 * GET /dealers/{id}/branches (develop DealerController#getBranches): ACTIVE branches by code, {id, name} + branchCode,
 * address (FE keeps). Out of scope: 404 like a missing dealer; a Branch account gets its own branch only.
 */
function dealerBranches(actor: MockActor, dealerId: number): BranchOptionResponse[] {
  const dealer = isSales(actor) ? mockSalesOrderDealer(actor, dealerId) as unknown as MockDealer : actor.dealerId === dealerId ? dealerOf(actor) : undefined
  if (!dealer) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
  return dealer.branches.filter(branch => branch.status === 'ACTIVE' && (actor.branchId == null || branch.id === actor.branchId))
    .sort((a, b) => a.branchCode.localeCompare(b.branchCode))
    .map(({ id, branchCode, nameBranch, address }) => ({ id, name: nameBranch, branchCode, address }))
}

const textError = (field: string, max: number) => new MockApiError(400, 'VALIDATION_FAILED', `${field} exceeds ${max} characters.`, [{ field, message: `Max ${max} characters.` }])

/** Builds the stored order from the request: header from the login (GBR-CM-11), prices from the catalog (GBR-CM-15). */
function build(body: SaveRxOrderRequest, actor: MockActor, previous: StoredOrder | null, id: number): StoredOrder {
  // The dealer of an existing order never changes; a new Sales order is for the chosen assigned dealer.
  const dealer = previous ? dealerById(previous.dealerId) ?? dealerOf(actor) : isSales(actor) ? mockSalesOrderDealer(actor, Number(body.dealerId)) as unknown as MockDealer : dealerOf(actor)
  const bySales = previous ? !!previous.sourceCode : isSales(actor)

  // VARCHAR lengths of rx_order (DB V11).
  if ((body.customerName ?? '').length > CUSTOMER_NAME_MAX) throw textError('customerName', CUSTOMER_NAME_MAX)
  if ((body.storeStaffName ?? '').length > STORE_STAFF_MAX) throw textError('storeStaffName', STORE_STAFF_MAX)
  if ((body.note ?? '').length > ORDER_NOTE_MAX) throw textError('note', ORDER_NOTE_MAX)
  const branchId = actor.branchId ?? body.branchId ?? null
  const branch = dealer.branches.find(item => item.id === branchId) ?? null
  if (branchId != null && !branch) throw new MockApiError(403, 'FORBIDDEN', 'Branch outside the dealer.')
  // User 16/11: one lens line per order (MSG-CM-41); the line is one pair or one eye, one lens per eye.
  if ((body.items ?? []).length > MAX_ORDER_ITEMS) {
    throw new MockApiError(400, 'VALIDATION_FAILED', `An order has only ${MAX_ORDER_ITEMS} lens pair. Please create a new order for another pair.`, [{ field: 'items', message: 'MSG-CM-41' }])
  }
  if ((body.items ?? []).some(item => item.eyes.some(eye => eye.quantity !== 0 && eye.quantity !== 1))) {
    throw new MockApiError(400, 'VALIDATION_FAILED', 'One lens per eye: quantity is 0 or 1.', [{ field: 'items', message: 'Invalid quantity.' }])
  }
  const items: OrderItemResponse[] = (body.items ?? []).map((item, index) => {
    const lens = catalog.lenses.find(entry => entry.id === item.lensId)
    if (!lens) throw new MockApiError(400, 'VALIDATION_FAILED', 'Lens not found.', [{ field: `items[${index}].lensId`, message: 'Unknown lens.' }])
    const quantity = (side: string) => item.eyes.find(eye => eye.side === side)?.quantity ?? 0
    const unitPrice = (quantity('R') + quantity('L')) * lens.unitPriceSingle
    return { ...item, pairType: pairTypeOf(quantity('R'), quantity('L')), id: id * 10 + index + 1, lensName: lens.nameDaisy, unitPrice }
  })
  const services = (body.additionalServiceIds ?? []).map(serviceId => catalog.additionalServices.find(service => service.id === serviceId && service.status === 'ACTIVE'))
    .filter(service => !!service)
    .map(service => {
      const quantity=service.serviceCode==='OVER_LIMIT'||service.serviceCode==='SMART_MCOMP'
        ? items.reduce((sum,item)=>{const lens=catalog.lenses.find(l=>l.id===item.lensId);const data=requestReference(body,item,lens,catalog.additionalServices,{dealerName:dealer.dealerName,taxCode:dealer.codeTax??body.taxCode??null,dealerCode:dealer.dealerCode});return sum+(service.serviceCode==='OVER_LIMIT'?analyzeTechnicalLimits(data).count:analyzeSmartThinMcomp(data).count)},0)
        :service.serviceCode==='SMART_THIN'?items.reduce((sum,item)=>sum+item.eyes.reduce((n,eye)=>n+eye.quantity,0),0):1
      return {additionalServiceId:service.id,serviceCode:service.serviceCode,serviceName:service.serviceName,unitPrice:service.retailPrice,quantity,lineTotal:service.retailPrice*quantity}
    })
  const retailTotal = items.reduce((sum, item) => sum + item.unitPrice, 0) + services.reduce((sum, service) => sum + service.lineTotal, 0)
  const exempt=services.filter(service=>service.serviceCode==='RUSH').reduce((sum,service)=>sum+service.lineTotal,0)
  // Sales order (GBR-CM-15): discount %, net amount of the order or gift (total 0); a dealer's own order: the dealer's default discount.
  const mode = bySales ? body.businessPriceMode ?? previous?.businessPriceMode ?? 'PERCENT' : null
  const keep = !isSales(actor) && previous?.businessPriceMode === mode
  const value = mode === 'AMOUNT' ? body.netAmount ?? (keep ? previous?.total ?? null : null)
    : mode === 'PERCENT' ? body.discountPercent ?? (keep ? previous?.discountPercent ?? 0 : 0) : null
  if (mode === 'PERCENT' && !(Number(value) >= 0 && Number(value) <= 100)) throw new MockApiError(400, 'VALIDATION_FAILED', 'Discount must be between 0 and 100%.', [{ field: 'discountPercent', message: 'MSG-CM-04' }])
  if (mode === 'AMOUNT' && !(Number.isInteger(value) && Number(value) >= 0 && Number(value) <= retailTotal)) throw new MockApiError(400, 'VALIDATION_FAILED', 'The net amount must be a whole amount between 0 and the retail total.', [{ field: 'netAmount', message: 'MSG-CM-04' }])
  const priced = mode ? salesOrderTotal(mode, retailTotal, value) : null
  const discount = priced ? priced.discountPercent : dealer.discountPercent
  const discountAmount = priced ? retailTotal - priced.total : Math.round((retailTotal-exempt) * dealer.discountPercent / 100)
  return {
    id, orderCode: previous?.orderCode ?? null, status: previous?.status ?? 'DRAFT', creator: previous?.creator ?? creatorOf(actor), sourceCode: bySales ? previous?.sourceCode ?? salesCodeOf(dealer) : null,
    dealerId: dealer.id, dealerCode: dealer.dealerCode, dealerName: dealer.dealerName, dealerTaxCode: dealer.codeTax??body.taxCode??null,
    branchId: branch?.id ?? null, branchName: branch?.nameBranch ?? null, salesName: dealer.salesName,
    customerName: body.customerName ?? '', storeStaffName: body.storeStaffName ?? '', isUrgent: !!body.isUrgent,
    expectedDate: body.expectedDate ?? null, note: body.note ?? '', items, additionalServices: services, photoNames: body.photoNames ?? [], contactAddress: body.contactAddress ?? '', contactPhone: body.contactPhone ?? '', serviceCode: body.serviceCode ?? '', mirrorColor: body.mirrorColor ?? '',
    retailTotal, discountPercent: discount, discountAmount, businessPriceMode: mode, total: retailTotal - discountAmount,
    photos: previous?.photos ?? [],
    createdAt: previous?.createdAt ?? factoryDateTime(), submittedAt: null, holdDiscount: false, holdCredit: false, deliveredDate: previous?.deliveredDate ?? null, warningCodes: [],
  }
}

/** Server-side re-check on submit (GBR-CM-13, MSG-CM-38): one item at least, an ordered eye, SPH on every ordered eye. */
function validateForSubmit(order: StoredOrder) {
  if(!order.items.length)throw new MockApiError(400, 'VALIDATION_FAILED', 'Add at least one lens.')
  order.items.forEach((item,index)=>{
    const lens=catalog.lenses.find(lens=>lens.id===item.lensId)
    const body:SaveRxOrderRequest={...order,discountPercent:order.discountPercent??undefined,businessPriceMode:order.businessPriceMode??undefined,branchId:order.branchId,additionalServiceIds:order.additionalServices.map(service=>service.additionalServiceId)}
    const errors=getOrderFieldErrors(requestReference(body,item,lens,catalog.additionalServices,{dealerName:order.branchName??order.dealerName,dealerCode:order.dealerCode,taxCode:order.dealerTaxCode,salesName:order.salesName}),{requireSalesStaff:!order.sourceCode&&order.dealerCode==='41001'})
    if(Object.keys(errors).length)throw new MockApiError(400, 'VALIDATION_FAILED', Object.values(errors)[0],Object.entries(errors).map(([field,message])=>({field:`items[${index}].${field}`,message})))
  })
}

/** Order code {Dealer}-{Branch?}-{SalesCode?}-{YYMM}-{Seq} (file 00 §2): Sales code only when a Sales placed it; Seq counts the whole factory in the month. */
function nextCode(order: StoredOrder, state: State): string {
  const yymm = factoryYearMonth()
  const codes = [...seedCodes, ...[...state.orders, ...(state.taken ?? [])].map(item => item.orderCode).filter((code): code is string => !!code)]
  const seq = codes.map(code => code.split('-')).filter(parts => parts.at(-2) === yymm).map(parts => Number(parts.at(-1)) || 0)
  const branchCode = dealerById(order.dealerId)?.branches.find(item => item.id === order.branchId)?.branchCode
  return [order.dealerCode, branchCode, order.sourceCode, yymm, String(Math.max(0, ...seq) + 1).padStart(3, '0')].filter(Boolean).join('-')
}

/**
 * GBR-CM-19 as the backend checks it (RxOrderServiceImpl.checkDiscount): a discount above the dealer's own default discount
 * needs a reason (422 DISCOUNT_APPROVAL_REASON_REQUIRED, MSG-CM-22) and the order is held for the Director.
 */
function discountReason(order: StoredOrder, reason: string | undefined, actor: MockActor): string | null {
  if (!order.sourceCode || (order.discountPercent ?? 0) <= (dealerById(order.dealerId)?.discountPercent ?? 0)) return null
  // A dealer resubmitting a Sales order cannot give the business price: the Sales in charge corrects the discount first.
  if (!isSales(actor)) throw new MockApiError(422, 'DISCOUNT_NEEDS_SALES', 'The discount of this order is above the permitted maximum. The Sales in charge must correct it before it is resubmitted.')
  const text = (reason ?? '').trim()
  if (!text) throw new MockApiError(422, 'DISCOUNT_APPROVAL_REASON_REQUIRED', 'Please enter a reason for the discount above the permitted maximum.')
  if (text.length > DISCOUNT_REASON_MAX) throw new MockApiError(400, 'VALIDATION_FAILED', 'Reason too long.', [{ field: 'discountApprovalReason', message: 'MSG-CM-08' }])
  return text
}
/**
 * MSG-CM-34 (GBR-CM-17): before anything is saved, an order that would be held for credit needs the user's confirmation;
 * without creditApprovalConfirmed = true the call answers 409 CREDIT_APPROVAL_CONFIRMATION_REQUIRED and nothing changes.
 */
/** Optimistic lock (DB V11 rx_order.version): a stale version from the client is a 409. */
function checkVersion(order: StoredOrder, version: number | undefined) {
  if (version !== undefined && version !== (order.version ?? 0)) {
    throw new MockApiError(409, 'OPTIMISTIC_LOCK', `Order ${order.orderCode ?? order.id} was changed by someone else. Reload the page and try again.`)
  }
}

function confirmCredit(order: StoredOrder, confirmed: boolean | undefined) {
  const check = mockCreditCheck({ dealerId: order.dealerId, total: order.total ?? 0, excludeOrderId: order.id })
  if (check.held && confirmed !== true) {
    throw new MockApiError(422, 'CREDIT_APPROVAL_CONFIRMATION_REQUIRED', "The dealer's credit used including this order exceeds the credit limit. This order will be put on hold until the Accountant or the Director approves it. Continue?")
  }
}

/**
 * GBR-CM-02 as the backend does it: an eye over the technical limit answers 422 OVER_LIMIT_CONFIRMATION_REQUIRED (MSG-CM-06)
 * until the user confirms; then the over-limit service is added by the server, never picked on the form.
 */
function applyOverLimit(order: StoredOrder, confirmed: boolean | undefined, actor: MockActor): StoredOrder {
  const content = contentOf(order)
  const context = { dealerName: order.dealerName, dealerCode: order.dealerCode, taxCode: order.dealerTaxCode }
  const warnings = order.items.flatMap(item => Object.values(analyzeTechnicalLimits(requestReference(content, item, catalog.lenses.find(lens => lens.id === item.lensId), catalog.additionalServices, context)).warnings))
  if (!warnings.length) return order
  if (!confirmed) throw new MockApiError(422, 'OVER_LIMIT_CONFIRMATION_REQUIRED', warnings.join(' '))
  const service = catalog.additionalServices.find(entry => entry.serviceCode === 'OVER_LIMIT' && entry.status === 'ACTIVE')
  if (!service || content.additionalServiceIds.includes(service.id)) return order
  return { ...build({ ...content, additionalServiceIds: [...content.additionalServiceIds, service.id] }, actor, order, order.id), version: order.version }
}

/** Submission (POST /rx-orders/submit and /{id}/submit): validation, over limit, discount, credit, code; PENDING with hold flags. */
function submitOrder(order: StoredOrder, request: SubmitRxOrderRequest, actor: MockActor, state: State): StoredOrder {
  validateForSubmit(order)
  const checked = applyOverLimit(order, request.overLimitConfirmed, actor)
  const reason = discountReason(checked, request.discountApprovalReason, actor)
  confirmCredit(checked, request.creditApprovalConfirmed)
  // GBR-CM-17: discount first (gives the frozen total), then the credit check on that total.
  Object.assign(checked, { status: 'PENDING' satisfies OrderStatus, orderCode: nextCode(checked, state), submittedAt: factoryDateTime() })
  holdForDiscount(checked, reason, actor)
  holdForCredit(checked)
  return checked
}

/** Editable content of an order (the request body shape): snapshot at the return, compared at the resubmission. */
function contentOf(order: StoredOrder): SaveRxOrderRequest {
  return {
    branchId: order.branchId, customerName: order.customerName, storeStaffName: order.storeStaffName, isUrgent: order.isUrgent,
    expectedDate: order.expectedDate, note: order.note, additionalServiceIds: order.additionalServices.map(service => service.additionalServiceId),
    photoNames: [...order.photoNames], items: order.items.map(({ id: _id, lensName: _name, unitPrice: _price, ...item }) => structuredClone(item)),
    contactAddress: order.contactAddress, contactPhone: order.contactPhone, serviceCode: order.serviceCode, mirrorColor: order.mirrorColor,
    businessPriceMode: order.businessPriceMode ?? undefined,
    discountPercent: order.businessPriceMode === 'PERCENT' ? order.discountPercent ?? undefined : undefined,
    netAmount: order.businessPriceMode === 'AMOUNT' ? order.total ?? undefined : undefined,
  }
}
const labelsFor = (order: StoredOrder): ChangeLabels => ({
  lens: id => catalog.lenses.find(lens => lens.id === id)?.nameDaisy ?? String(id),
  service: id => catalog.additionalServices.find(service => service.id === id)?.serviceName ?? String(id),
  branch: id => id === null ? null : dealerById(order.dealerId)?.branches.find(branch => branch.id === id)?.nameBranch ?? String(id),
  urgent: flag => flag ? 'Urgent' : 'Normal',
})

/**
 * Shared "Returned for Clarification" (UC-DE-13, nhóm chốt 13/11) for every flow: CS return (UC-CS-01), Director rejects the
 * order discount (DISCOUNT_REJECTED), RECALL_ACCEPTED (PENDING, no flow yet). Status RETURN with the reason / who / when /
 * source, both hold flags removed, the content snapshot kept for the changed fields, and the pending "Release held order" /
 * "Order discount" requests closed in the same call. The order no longer counts in the credit used until it is resubmitted.
 */
function applyReturn(order: StoredOrder, reason: string, by: string, source: OrderReturnSource) {
  Object.assign(order, {
    status: 'RETURNED' satisfies OrderStatus, returnReason: reason, returnInfo: { reason, by, at: factoryDateTime(), source },
    returnedContent: contentOf(order), holdDiscount: false, holdCredit: false, warningCodes: [],
  })
}
export function returnOrder(orderId: number, reason: string, by: string, source: OrderReturnSource, exceptApprovalId?: number): boolean {
  const state = read()
  const order = state.orders.find(item => item.id === orderId)
  if (!order) return false
  applyReturn(order, reason, by, source)
  write(state)
  mockCloseOrderRequests(order.id, 'RETURNED', exceptApprovalId)
  return true
}

/**
 * File 00 §6: held when the credit used including this order reaches the limit ("Release held order" request created);
 * otherwise CREDIT_WARNING (MSG-CM-33) from CREDIT_WARNING_PERCENT of the limit. The order itself is excluded from the credit used.
 */
function holdForCredit(order: StoredOrder) {
  order.warningCodes = order.warningCodes.filter(code => code !== 'CREDIT_WARNING')
  if (!order.orderCode) return
  const check = mockCreditHold({ dealerId: order.dealerId, orderId: order.id, orderCode: order.orderCode, total: order.total ?? 0, excludeOrderId: order.id })
  order.holdCredit = check.held
  if (check.warning) order.warningCodes = [...order.warningCodes, 'CREDIT_WARNING']
}
function holdForDiscount(order: StoredOrder, reason: string | null, actor: MockActor) {
  if (!reason || !order.orderCode) return
  order.holdDiscount = true
  mockCreateOrderDiscountRequest({ dealerId: order.dealerId, orderId: order.id, orderCode: order.orderCode, total: order.total ?? 0, discountPercent: order.discountPercent ?? 0, reason, by: actor.name })
}

function findOwn(state: State, id: number, actor: MockActor): StoredOrder {
  const order = state.orders.find(item => item.id === id)
  if (!order || !visible(order, actor)) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
  return order
}

/** Summary rows of the orders created on the form, for GET /rx-orders (merged with the seed in mockProduction). */
export function rxOrderRows(actor: MockActor): RxOrderSummaryResponse[] {
  return read().orders.filter(order => visible(order, actor)).map(order => forActor({
    id: order.id, orderCode: order.orderCode, status: order.status, createdAt: order.createdAt, submittedAt: order.submittedAt,
    dealerId: order.dealerId, dealerCode: order.dealerCode, dealerName: order.dealerName, branchId: order.branchId, branchName: order.branchName,
    customerName: order.customerName || null, lensNames: order.items.map(item => item.lensName), retailTotal: order.retailTotal, total: order.total,
    salesName: order.salesName, holdDiscount: order.holdDiscount, holdCredit: order.holdCredit, deliveredDate: order.deliveredDate ?? null,
    dueDate: order.expectedDate, itemCount: order.items.length, recallStatus: pendingRecallOf(order.id)?.status ?? null, cannotProduce: null, expectedBlankDate: null,
  }, actor))
}

/**
 * UC-CS-01 Received: the Pending form order leaves this store and continues in the production mock (Lab queue, JOBs,
 * delivery), which keeps its full content as the commercial snapshot. 409 when it is no longer Pending, still held for
 * credit / discount (GBR-CM-20) or has a recall request waiting (MSG-CS-05). Returns undefined for an unknown id.
 */
export function rxTakeForReceive(orderId: number): (RxOrderResponse & { paymentTermDays?: number | null }) | undefined {
  const state = read()
  const order = state.orders.find(item => item.id === orderId)
  if (!order) return undefined
  if (order.status !== 'PENDING' || order.holdCredit || order.holdDiscount) {
    throw new MockApiError(409, 'ORDER_STATE_CHANGED', `The order status has changed to ${order.status}. The screen has been refreshed.`)
  }
  if (hasPendingRecall(order.id)) throw new MockApiError(409, 'RECALL_PENDING', 'This order has a recall request waiting. Process the recall request first.')
  state.orders = state.orders.filter(item => item.id !== orderId)
  state.taken = [...(state.taken ?? []).filter(item => item.id !== orderId), { id: order.id, orderCode: order.orderCode }]
  write(state)
  const { creator: _creator, ...rest } = order
  return { ...rest, recallRequests: recallRequestsOf(order.id) }
}

/**
 * An order the production store creates itself (warranty order, UC-LL-12): its id is above every id of both stores and its code
 * Seq above every code of this store; both are kept as used here. candidateId / candidateSeq: the production store's own next values.
 */
export function rxReserveOrder(candidateId: number, candidateSeq: number, period: string, codeOf: (seq: number) => string): { id: number; orderCode: string } {
  const state = read()
  const seqs = [...state.orders, ...(state.taken ?? [])].map(item => item.orderCode?.split('-') ?? []).filter(parts => parts.at(-2) === period).map(parts => Number(parts.at(-1)) || 0)
  const reserved = { id: Math.max(candidateId, nextOrderId(state)), orderCode: codeOf(Math.max(candidateSeq, Math.max(0, ...seqs) + 1)) }
  state.taken = [...(state.taken ?? []), reserved]
  write(state)
  return reserved
}

/** The form order exists in this store (still before CS receives it). */
export const rxHasOrder = (orderId: number) => read().orders.some(item => item.id === orderId)

/**
 * UC-CS-02 approve recall of a form order already received by CS: the order comes back to this store as Returned for
 * Clarification (source RECALL_ACCEPTED, GBR-DE-03) so the entrant edits and resubmits it (UC-DE-13).
 */
export function rxRestoreAsReturned(order: RxOrderResponse, reason: string, by: string) {
  const state = read()
  const stored = { ...structuredClone(order), creator: '', status: 'PENDING' as OrderStatus } as StoredOrder
  applyReturn(stored, reason, by, 'RECALL_ACCEPTED')
  state.orders = [...state.orders.filter(item => item.id !== order.id), stored]
  write(state)
  mockCloseOrderRequests(order.id, 'RETURNED')
}


/** Hold flags of a form order for the Director's order discount decision (mockDealerFinance ApprovalHooks). */
export function rxOrderFlags(orderId: number) {
  const order = read().orders.find(item => item.id === orderId)
  return order ? { status: order.status, holdDiscount: order.holdDiscount, holdCredit: order.holdCredit } : null
}
/** Order discount approved: the On Hold – Discount flag is removed; the order may still be held for credit. */
export function rxReleaseDiscountHold(orderId: number): boolean {
  const state = read()
  const order = state.orders.find(item => item.id === orderId)
  if (!order) return false
  order.holdDiscount = false
  write(state)
  return true
}
/** Order discount rejected: the order is Returned for Clarification with the Director's reason (UC-DE-13 can resubmit it). */
export const rxReturnOrder = (orderId: number, reason: string, by: string, decidingApprovalId: number) =>
  returnOrder(orderId, reason, by, 'DISCOUNT_REJECTED', decidingApprovalId)

/** Review Credit Request: the form order of a "Release held order" request (flags and the facts shown on the detail). */
export function rxCreditOrderInfo(orderId: number) {
  const order = read().orders.find(item => item.id === orderId)
  return order ? {
    status: order.status, holdCredit: order.holdCredit, holdDiscount: order.holdDiscount, branchName: order.branchName,
    submittedAt: order.submittedAt, pairCount: order.items.length,
  } : null
}
/** Credit request approved: On Hold – Credit removed; the order may still be held for discount (GBR-CM-20). */
export function rxReleaseCreditHold(orderId: number): boolean {
  const state = read()
  const order = state.orders.find(item => item.id === orderId)
  if (!order) return false
  order.holdCredit = false
  write(state)
  return true
}
/** Credit request rejected: the order is Rejected with the reason; its pending discount request is closed (GBR-CM-20). */
export function rxRejectOrder(orderId: number, reason: string): boolean {
  const state = read()
  const order = state.orders.find(item => item.id === orderId)
  if (!order) return false
  Object.assign(order, { status: 'RETURNED' satisfies OrderStatus, holdCredit: false, closeReason: reason })
  write(state)
  mockCloseOrderRequests(order.id, 'RETURNED')
  return true
}

/** Every submitted form order for the debt rules (all dealers, no actor scope). */
export function rxDebtOrders(): DebtOrderSource[] {
  return read().orders.filter(order => order.status !== 'DRAFT').map(order => ({
    orderId: order.id, orderCode: order.orderCode, branchName: order.branchName, status: order.status, total: order.total ?? 0,
    holdCredit: order.holdCredit, deliveredDate: order.deliveredDate ?? null, paymentTermDays: order.paymentTermDays, dealerId: order.dealerId,
  }))
}

/** Returns undefined for requests this module does not handle. */
export function mockRxOrder(method: string | undefined, path: string, body: unknown, actor: MockActor, _params?: URLSearchParams): unknown {
  if (method === 'GET') {
    // GET /rx-orders/{id}/photos/{photoId}: the mock keeps no file content, it answers a placeholder image.
    const photoFile = /^\/rx-orders\/(\d+)\/photos\/(\d+)$/.exec(path)
    if (photoFile && Number(photoFile[1]) >= FIRST_ID) {
      const order = findOwn(read(), Number(photoFile[1]), actor)
      const photo = (order.photos ?? []).find(item => item.id === Number(photoFile[2]))
      if (!photo) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
      const label = photo.fileName.replace(/[<>&"]/g, '')
      return new Blob([`<svg xmlns="http://www.w3.org/2000/svg" width="240" height="180"><rect width="240" height="180" fill="#e0f0fa"/><text x="120" y="96" font-family="sans-serif" font-size="13" fill="#0369a1" text-anchor="middle">${label}</text></svg>`], { type: 'image/svg+xml' })
    }
    // Lenses, services and technical limits: mockAdmin answers in the backend shape (GET /lens-products, /additional-services …).
    if (path === '/dealers/me') return myDealer(actor)
    const branches = /^\/dealers\/(\d+)\/branches$/.exec(path)
    if (branches) return dealerBranches(actor, Number(branches[1]))
    const detail = /^\/rx-orders\/(\d+)$/.exec(path)
    if (detail && Number(detail[1]) >= FIRST_ID && read().orders.some(item => item.id === Number(detail[1]))) {
      const { creator: _creator, paymentTermDays: _term, ...order } = findOwn(read(), Number(detail[1]), actor)
      // LW code per line (decision 14/11): CS / factory accounts only, from the lens product.
      const items = isDealer(actor) ? order.items : order.items.map(item => ({ ...item, lwCode: lwCodeOf(item.lensId) }))
      return forActor({ ...order, items, deliveries: [], recallRequests: recallRequestsOf(order.id) }, actor)
    }
    return undefined
  }
  const state = read()
  const request = (body ?? {}) as SaveRxOrderRequest
  if (method === 'POST' && path === '/rx-orders') {
    requireRole(actor, 'DEALER', 'SALES')
    const id = nextOrderId(state)
    const order = build(request, actor, null, id)
    state.orders.push(order); write(state)
    const { creator: _creator, ...response } = order
    return forActor(response, actor)
  }
  const update = /^\/rx-orders\/(\d+)$/.exec(path)
  if (method === 'PUT' && update) {
    const previous = findOwn(state, Number(update[1]), actor)
    // UC-DE-13: a returned order is saved by anyone in its data scope; it stays RETURN (not in the credit used).
    if (previous.status === EDITABLE_RETURNED_STATUS) {
      requireRole(actor, 'DEALER', 'SALES')
      checkVersion(previous, request.version)
      const order = build({ ...request, branchId: previous.branchId }, actor, previous, previous.id)
      Object.assign(order, { version: (previous.version ?? 0) + 1, status: previous.status, orderCode: previous.orderCode, submittedAt: previous.submittedAt, returnReason: previous.returnReason,
        returnInfo: previous.returnInfo, returnedContent: previous.returnedContent, lastResubmission: previous.lastResubmission })
      state.orders[state.orders.indexOf(previous)] = order; write(state)
      const { creator: _creator, ...response } = order
      return forActor(response, actor)
    }
    if (previous.status !== 'DRAFT' || previous.creator !== creatorOf(actor)) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'Only a draft can be edited by its creator.')
    checkVersion(previous, request.version)
    const order = build(request, actor, previous, previous.id)
    order.version = (previous.version ?? 0) + 1
    state.orders[state.orders.indexOf(previous)] = order; write(state)
    const { creator: _creator, ...response } = order
    return forActor(response, actor)
  }
  // POST /rx-orders/submit: save and submit a new order in one call; nothing is kept when a 422 asks for an answer.
  if (method === 'POST' && path === '/rx-orders/submit') {
    requireRole(actor, 'DEALER', 'SALES')
    const id = nextOrderId(state)
    const order = submitOrder(build(request, actor, null, id), request as unknown as SubmitRxOrderRequest, actor, state)
    state.orders.push(order); write(state)
    const { creator: _creator, ...response } = order
    return forActor(response, actor)
  }
  // POST /rx-orders/{id}/submit: the content of the form replaces the draft, then the draft is submitted.
  const submit = /^\/rx-orders\/(\d+)\/submit$/.exec(path)
  if (method === 'POST' && submit) {
    const previous = findOwn(state, Number(submit[1]), actor)
    if (previous.status !== 'DRAFT' || previous.creator !== creatorOf(actor)) throw new MockApiError(409, 'ORDER_STATUS_CHANGE_NOT_ALLOWED', 'Only a draft can be submitted by its creator.')
    const order = submitOrder(build(request, actor, previous, previous.id), request as unknown as SubmitRxOrderRequest, actor, state)
    state.orders[state.orders.indexOf(previous)] = order; write(state)
    const { creator: _creator, ...response } = order
    return forActor(response, actor)
  }
  // Photos of a draft (BE 5266d7f): POST adds (images only, 10 MB each), DELETE removes, GET returns the file.
  const photos = /^\/rx-orders\/(\d+)\/photos(?:\/(\d+))?$/.exec(path)
  if (photos && method === 'POST') {
    const order = findOwn(state, Number(photos[1]), actor)
    if (order.status !== 'DRAFT' || order.creator !== creatorOf(actor)) throw new MockApiError(409, 'ORDER_STATUS_CHANGE_NOT_ALLOWED', 'Photos can be added to a draft only.')
    const files = ((body ?? {}) as { photoFiles?: { name: string; type: string; size: number }[] }).photoFiles ?? []
    if (!files.length || files.some(file => !file.type.startsWith('image/') || file.size > 10 * 1024 * 1024)) {
      throw new MockApiError(400, 'VALIDATION_FAILED', 'Photos must be images of at most 10 MB.', [{ field: 'photos', message: 'MSG-CM-03' }])
    }
    const nextId = Math.max(0, ...state.orders.flatMap(item => item.photos ?? []).map(photo => photo.id)) + 1
    const added = files.map((file, index) => ({ id: nextId + index, fileName: file.name, mimeType: file.type, fileSize: file.size, uploadedAt: factoryDateTime() }))
    order.photos = [...(order.photos ?? []).filter(photo => !added.some(item => item.fileName === photo.fileName)), ...added]
    order.photoNames = order.photos.map(photo => photo.fileName)
    write(state)
    return added
  }
  if (photos && photos[2] && method === 'DELETE') {
    const order = findOwn(state, Number(photos[1]), actor)
    if (order.status !== 'DRAFT' || order.creator !== creatorOf(actor)) throw new MockApiError(409, 'ORDER_STATUS_CHANGE_NOT_ALLOWED', 'Photos can be removed from a draft only.')
    order.photos = (order.photos ?? []).filter(photo => photo.id !== Number(photos[2]))
    order.photoNames = order.photos.map(photo => photo.fileName)
    write(state)
    return null
  }
  // DELETE /rx-orders/{id}: a draft, by its creator.
  const remove = /^\/rx-orders\/(\d+)$/.exec(path)
  if (method === 'DELETE' && remove) {
    const order = findOwn(state, Number(remove[1]), actor)
    if (order.status !== 'DRAFT' || order.creator !== creatorOf(actor)) throw new MockApiError(409, 'ORDER_STATUS_CHANGE_NOT_ALLOWED', 'Only a draft can be deleted by its creator.')
    state.orders = state.orders.filter(item => item !== order); write(state)
    return null
  }
  // UC-DE-13: resubmit a returned order: same code, full re-validation, new price snapshot, back to PENDING (GBR-DE-12).
  const resubmit = /^\/rx-orders\/(\d+)\/resubmit$/.exec(path)
  if (method === 'POST' && resubmit) {
    requireRole(actor, 'DEALER', 'SALES')
    const previous = findOwn(state, Number(resubmit[1]), actor)
    if (previous.status !== EDITABLE_RETURNED_STATUS) throw new MockApiError(409, 'ORDER_STATE_CHANGED', `Order ${previous.orderCode} can no longer be edited because its status is ${previous.status}.`)
    checkVersion(previous, request.version)
    // Header is read only (GBR-DE-12): the branch stays the order's branch whatever the body says.
    const order = build({ ...request, branchId: previous.branchId }, actor, previous, previous.id)
    order.version = (previous.version ?? 0) + 1
    validateForSubmit(order)
    const submitBody = request as SaveRxOrderRequest & SubmitRxOrderRequest
    const reason = discountReason(order, submitBody.discountApprovalReason, actor)
    confirmCredit(order, submitBody.creditApprovalConfirmed)
    // The return is kept (returnInfo); the fields edited since the return are recorded for CS / Lab (nhóm chốt 13/11).
    const at = factoryDateTime()
    const changedFields = returnedOrderChanges(previous.returnedContent ?? contentOf(previous), contentOf(order), labelsFor(order), !!order.sourceCode)
    Object.assign(order, { status: 'PENDING' satisfies OrderStatus, submittedAt: at, returnReason: previous.returnReason, returnInfo: previous.returnInfo,
      returnedContent: null, lastResubmission: { at, by: actor.name, changedFields }, holdDiscount: false, holdCredit: false })
    holdForDiscount(order, reason, actor)
    holdForCredit(order)
    state.orders[state.orders.indexOf(previous)] = order; write(state)
    const { creator: _creator, ...response } = order
    return forActor(response, actor)
  }
  // UC-CS-01 Return (mock only, no CS button yet): a Pending order without hold flags goes back to the dealer with a reason.
  const back = /^\/rx-orders\/(\d+)\/return$/.exec(path)
  if (method === 'POST' && back && state.orders.some(item => item.id === Number(back[1]))) {
    requireRole(actor, 'CS')
    const order = findOwn(state, Number(back[1]), actor)
    if (order.status !== 'PENDING' || order.holdCredit || order.holdDiscount) {
      throw new MockApiError(409, 'ORDER_STATE_CHANGED', `Order ${order.orderCode} can no longer be returned because its status is ${order.status}.`)
    }
    if (hasPendingRecall(order.id)) throw new MockApiError(409, 'RECALL_PENDING', 'This order has a recall request waiting. Process the recall request first.')
    const text = String((body as { reason?: string } | undefined)?.reason ?? '').trim()
    if (!text) throw new MockApiError(400, 'VALIDATION_FAILED', 'Please enter the reason for returning the order.', [{ field: 'reason', message: 'Required.' }])
    if (text.length > ORDER_RETURN_REASON_MAX) throw textError('reason', ORDER_RETURN_REASON_MAX)
    applyReturn(order, text, actor.name, 'CS_RETURN')
    write(state)
    mockCloseOrderRequests(order.id, 'RETURNED')
    const { creator: _creator, ...response } = order
    return response
  }
  const recall = /^\/rx-orders\/(\d+)\/recall-requests$/.exec(path)
  if (method === 'POST' && recall && state.orders.some(item => item.id === Number(recall[1]))) {
    const { creator: _creator, ...order } = findOwn(state, Number(recall[1]), actor)
    return createRecallRequest(order, body as CreateRecallRequest, actor)
  }
  return undefined
}

/**
 * Form orders of the seed (all data made up):
 * - a returned order (UC-DE-13) so Edit Returned Order can be tried, branch District 3 of dealer 41001;
 * - FINANCE_ORDER_SEED: delivered / open orders that make the sample debt of mockFinanceSeed (credit statuses, overdue
 *   orders, prepayment) and one order with both hold flags. Totals are frozen at submission as on the real server.
 */
interface FinanceOrderSeed {
  /** eyes: 1 = eye ordered, 0 = not (one lens per eye, decision 15/11); lines: identical lens lines, default 1 (user 16/11: one line per order, MAX_ORDER_ITEMS; seeds go through build(), so more lines fail). */
  id: number; dealerId: number; branchId: number | null; lensId: number; eyes: [number, number]; lines?: number; status: OrderStatus; orderCode: string
  /** Days ago; null = not delivered. */
  delivered: number | null
  /** Sales order with its own discount (GBR-CM-15). */
  salesDiscount?: number; holdCredit?: boolean; holdDiscount?: boolean; returnReason?: string
  /** RETURNED: who returned it and from which flow (UC-DE-13). */
  returned?: { by: string; source: OrderReturnSource; daysAgo: number }
  /** Resubmitted after a return: the reason of that return and the content before the correction (changed fields for CS). */
  resubmitted?: { reason: string; by: string; daysAgo: number; before(body: SaveRxOrderRequest): SaveRxOrderRequest }
}
const FINANCE_ORDER_SEED: FinanceOrderSeed[] = [
  { id: 9002, dealerId: 1, branchId: 1, lensId: 107, eyes: [1, 1], status: 'SUCCESS_DELIVERY', delivered: 52, orderCode: '41001-179-2609-118' },
  { id: 9003, dealerId: 1, branchId: 2, lensId: 104, eyes: [1, 1], status: 'SUCCESS_DELIVERY', delivered: 41, orderCode: '41001-182-2610-027' },
  { id: 9004, dealerId: 1, branchId: null, lensId: 106, eyes: [1, 1], status: 'SUCCESS_DELIVERY', delivered: 18, orderCode: '41001-2610-064' },
  { id: 9005, dealerId: 1, branchId: 1, lensId: 105, eyes: [1, 1], status: 'ON_DELIVERING', delivered: 1, orderCode: '41001-179-2611-030' },
  { id: 9006, dealerId: 2, branchId: null, lensId: 104, eyes: [1, 1], status: 'SUCCESS_DELIVERY', delivered: 25, orderCode: '41002-2610-071' },
  { id: 9007, dealerId: 2, branchId: null, lensId: 107, eyes: [1, 1], status: 'SUCCESS_DELIVERY', delivered: 9, orderCode: '41002-KD002-2611-024' },
  { id: 9008, dealerId: 3, branchId: null, lensId: 104, eyes: [1, 1], status: 'SUCCESS_DELIVERY', delivered: 12, orderCode: '41003-2610-088' },
  { id: 9009, dealerId: 3, branchId: null, lensId: 106, eyes: [1, 1], status: 'SUCCESS_DELIVERY', delivered: 6, orderCode: '41003-2611-026' },
  { id: 9010, dealerId: 5, branchId: null, lensId: 105, eyes: [1, 1], status: 'SUCCESS_DELIVERY', delivered: 200, orderCode: '41005-2604-015' },
  { id: 9011, dealerId: 6, branchId: null, lensId: 104, eyes: [1, 1], status: 'SUCCESS_DELIVERY', delivered: 20, orderCode: '41006-2610-079' },
  { id: 9012, dealerId: 6, branchId: null, lensId: 107, eyes: [1, 1], status: 'SUCCESS_DELIVERY', delivered: 8, orderCode: '41006-2611-025' },
  // Order discount approved by the Director (Sales order, 68%).
  { id: 9013, dealerId: 6, branchId: null, lensId: 106, eyes: [1, 1], status: 'IN_PROCESS', delivered: null, orderCode: '41006-KD001-2611-031', salesDiscount: 68 },
  { id: 9014, dealerId: 7, branchId: null, lensId: 105, eyes: [1, 1], status: 'SUCCESS_DELIVERY', delivered: 10, orderCode: 'TMP41007-2611-027' },
  { id: 9015, dealerId: 7, branchId: null, lensId: 113, eyes: [1, 1], status: 'RECEIVED', delivered: null, orderCode: 'TMP41007-2611-032' },
  { id: 9016, dealerId: 9, branchId: null, lensId: 104, eyes: [1, 1], status: 'SUCCESS_DELIVERY', delivered: 30, orderCode: '41009-2610-085' },
  { id: 9017, dealerId: 9, branchId: null, lensId: 106, eyes: [1, 1], status: 'READY_FOR_PRODUCTION', delivered: null, orderCode: '41009-2611-033' },
  { id: 9018, dealerId: 10, branchId: null, lensId: 104, eyes: [1, 1], status: 'SUCCESS_DELIVERY', delivered: 7, orderCode: 'TMP41010-2611-028' },
  // Both hold flags: Sales discount above 65% (Director) and over the credit limit (Accountant / Director).
  { id: 9019, dealerId: 10, branchId: null, lensId: 107, eyes: [1, 1], status: 'PENDING', delivered: null, orderCode: 'TMP41010-KD001-2611-034', salesDiscount: 70, holdCredit: true, holdDiscount: true },
  { id: 9020, dealerId: 2, branchId: null, lensId: 105, eyes: [1, 1], status: 'CANCELLED', delivered: null, orderCode: '41002-2611-029' },
  // Order discount rejected by the Director: back to Returned for Clarification with the reason.
  { id: 9021, dealerId: 1, branchId: null, lensId: 104, eyes: [1, 1], status: 'RETURNED', delivered: null, orderCode: '41001-KD001-2611-036', salesDiscount: 70,
    returnReason: 'Chiết khấu 70% cho đơn lẻ không phù hợp chính sách. Đề nghị áp chiết khấu mặc định của đại lý.',
    returned: { by: DIRECTOR, source: 'DISCOUNT_REJECTED', daysAgo: 2 } },
  // Returned by CS for a dealer near its limit (41003): not in the credit used; resubmitting it reaches the limit (MSG-CM-34, held).
  { id: 9022, dealerId: 3, branchId: null, lensId: 106, eyes: [1, 1], status: 'RETURNED', delivered: null, orderCode: '41003-2611-038',
    returnReason: 'Đơn thiếu ngày mong muốn giao và ghi chú màu tròng. Vui lòng bổ sung rồi gửi lại.', returned: { by: CS_STAFF, source: 'CS_RETURN', daysAgo: 1 } },
  // Resubmitted after a CS return: the changed fields are shown to CS / Lab on the order detail.
  { id: 9023, dealerId: 1, branchId: 1, lensId: 104, eyes: [1, 1], status: 'PENDING', delivered: null, orderCode: '41001-179-2611-037',
    resubmitted: { reason: 'Mắt L ghi SPH -1.25 nhưng phiếu đo là -1.75; thiếu ghi chú cho kỹ thuật.', by: CS_STAFF, daysAgo: 1,
      before: body => ({ ...body, note: '', items: body.items.map(item => ({ ...item, eyes: item.eyes.map(eye => eye.side === 'L' ? { ...eye, sph: -1.25 } : eye) })) }) } },
]

function seedOrders(): StoredOrder[] {
  const eye = (side: 'R' | 'L', sph: number, quantity = 1) => ({ side, sph, cyl: -0.5, axis: 90, addPower: null, pdFar: 31.5, pdNear: null, decentration: null, base: null, dia: null, prism: null, prismBase: null, quantity })
  const lens = catalog.lenses[0]
  if (!lens) return []
  const returnedBody: SaveRxOrderRequest = {
    branchId: 1, customerName: 'Trịnh Thu Phương', storeStaffName: 'Phạm Thu Trang', isUrgent: false, expectedDate: '2026-11-18',
    note: '', items: [{ lensId: lens.id, eyes: [eye('R', -2.25), eye('L', -2.0)], frame: null, tint: null }], additionalServiceIds: [], photoNames: [],
  }
  const returned = build(returnedBody, { name: 'Dealer Branch', employeeId: null, roles: ['DEALER'], dealerId: 1, branchId: 1 }, null, FIRST_ID)
  const firstReason = 'Mắt R thiếu thông số AXIS khớp với đơn kính của khách (đơn ghi 90, phiếu đo ghi 95). Vui lòng kiểm tra lại và gửi lại.'
  const orders: StoredOrder[] = [{ ...returned, orderCode: '41001-179-2611-021', status: 'RETURNED', submittedAt: '2026-11-09T10:20:00', returnReason: firstReason,
    returnInfo: { reason: firstReason, by: CS_STAFF, at: '2026-11-10T09:15:00', source: 'CS_RETURN' }, returnedContent: structuredClone(returnedBody) }]
  for (const seed of FINANCE_ORDER_SEED) {
    const actor: MockActor = { name: 'Dealer', employeeId: null, roles: ['DEALER'], dealerId: seed.dealerId, branchId: seed.branchId }
    const body: SaveRxOrderRequest = {
      branchId: seed.branchId, customerName: `Khách mẫu ${seed.id}`, storeStaffName: 'Nhân viên mẫu', isUrgent: false,
      // Returned / resubmitted samples are complete enough to be resubmitted (expected date not before today).
      expectedDate: seed.returned || seed.resubmitted ? daysAgo(-7).slice(0, 10) : null,
      note: seed.resubmitted ? 'Khách cần tròng gấp trước cuối tuần.' : '',
      items: Array.from({ length: seed.lines ?? 1 }, () => ({ lensId: seed.lensId, eyes: [eye('R', -1.5, seed.eyes[0]), eye('L', -1.75, seed.eyes[1])], frame: null, tint: null })), additionalServiceIds: [], photoNames: [],
    }
    const order = build(body, actor, null, seed.id)
    const submitted = daysAgo((seed.delivered ?? 0) + 6, 10)
    if (seed.salesDiscount !== undefined) {
      const discountAmount = Math.round(order.retailTotal * seed.salesDiscount / 100)
      Object.assign(order, { sourceCode: 'KD001', businessPriceMode: 'PERCENT', discountPercent: seed.salesDiscount, discountAmount, total: order.retailTotal - discountAmount })
    }
    orders.push({ ...order, orderCode: seed.orderCode, status: seed.status, submittedAt: submitted, createdAt: submitted,
      deliveredDate: seed.delivered === null ? null : factoryDate(daysAgo(seed.delivered, 15)), paymentTermDays: seed.delivered === null ? null : mockDealerPaymentTerm(seed.dealerId), holdCredit: !!seed.holdCredit, holdDiscount: !!seed.holdDiscount, returnReason: seed.returnReason ?? null })
    const stored = orders[orders.length - 1]
    if (seed.returned) {
      stored.returnInfo = { reason: seed.returnReason ?? '', by: seed.returned.by, at: daysAgo(seed.returned.daysAgo, 14), source: seed.returned.source }
      stored.returnedContent = contentOf(stored)
    }
    if (seed.resubmitted) {
      const before = seed.resubmitted.before(contentOf(stored))
      Object.assign(stored, {
        returnReason: seed.resubmitted.reason,
        returnInfo: { reason: seed.resubmitted.reason, by: seed.resubmitted.by, at: daysAgo(seed.resubmitted.daysAgo + 1, 15), source: 'CS_RETURN' },
        lastResubmission: { at: daysAgo(seed.resubmitted.daysAgo, 10), by: 'Dealer Branch', changedFields: returnedOrderChanges(before, contentOf(stored), labelsFor(stored), false) },
      })
    }
  }
  return orders
}
