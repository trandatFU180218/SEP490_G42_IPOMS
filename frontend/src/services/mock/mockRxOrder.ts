import { getOrderFieldErrors } from '@/utils/zenoptic/orderValidation.mjs'
import { requestReference } from '@/utils/zenoptic/orderRequest'
import { analyzeTechnicalLimits } from '@/utils/zenoptic/technicalLimits.mjs'
import { analyzeSmartThinMcomp } from '@/utils/zenoptic/smartThinMcomp.mjs'
import database from '@/data/mock-data.json'
import type {
  AdditionalServiceResponse, DealerContextResponse, LensCatalogItem, OrderItemResponse, OrderStatus, PriorityResponse, RxOrderResponse,
  RxOrderSummaryResponse, SaveRxOrderRequest, SubmitRxOrderRequest, TechnicalLimitResponse,
} from '@/types/order'
import { MockApiError, requireRole, type MockActor } from './mockShared'

/**
 * RX order entry for dealer accounts (UC-DE-01, GBR-CM-11…20) on `npm run dev:mock`: order-form master data, drafts and
 * submission. Orders created here live in localStorage next to the production seed; GET /rx-orders merges both
 * (see mockProduction). The backend remains the source of truth.
 */
const KEY = 'ipoms.mock.rx-orders'
const SEED_VERSION = '1'
/** Ids of orders created on the form start here so they never clash with the production seed. */
const FIRST_ID = 9001

interface MockDealer {
  id: number; dealerCode: string; dealerName: string; codeTax: string | null; status: string; address: string
  discountPercent: number; salesName: string | null
  branches: { id: number; branchCode: string; nameBranch: string; address: string; contact: string; status: string }[]
}
const catalog = database.catalog as unknown as {
  lenses: LensCatalogItem[]; additionalServices: (AdditionalServiceResponse & { status: string })[]
  technicalLimits: TechnicalLimitResponse[]; priorities: PriorityResponse[]
}
const dealers = database.dealers as unknown as MockDealer[]
const seedCodes = (database.production.orders as { orderCode: string }[]).map(order => order.orderCode)

/** Stored order: the response plus who created it (drafts are visible to their creator only, GBR-CM-18). */
type StoredOrder = RxOrderResponse & { creator: string }
interface State { seedVersion: string; orders: StoredOrder[] }

function read(): State {
  try {
    const saved = localStorage.getItem(KEY)
    const state = saved ? JSON.parse(saved) as State : null
    if (state?.seedVersion === SEED_VERSION) return state
  } catch { /* fall back to an empty store */ }
  return { seedVersion: SEED_VERSION, orders: [] }
}
function write(state: State) {
  try { localStorage.setItem(KEY, JSON.stringify(state)) } catch { throw new MockApiError(507, 'MOCK_STORAGE_FULL', 'Unable to save the order in this browser.') }
}

const creatorOf = (actor: MockActor) => `${actor.dealerId ?? '-'}/${actor.branchId ?? '-'}/${actor.name}`
const isDealer = (actor: MockActor) => actor.roles.includes('DEALER')

function dealerOf(actor: MockActor): MockDealer {
  const dealer = dealers.find(item => item.id === actor.dealerId)
  if (!dealer) throw new MockApiError(403, 'FORBIDDEN', 'This action is not available for the current role.')
  return dealer
}

/** GBR-CM-23: Branch sees its branch, Head Office its dealer; drafts only their creator. Staff roles are not limited here. */
function visible(order: StoredOrder, actor: MockActor): boolean {
  if (order.status === 'DRAFT' && order.creator !== creatorOf(actor)) return false
  if (actor.dealerId == null) return true
  return order.dealerId === actor.dealerId && (actor.branchId == null || order.branchId === actor.branchId)
}

/** Dealer screens never receive discount or net amount (GBR-CM-08). */
function forActor<T extends { total: number | null }>(order: T, actor: MockActor): T {
  if (!isDealer(actor)) return order
  return 'discountPercent' in order ? { ...order, discountPercent: null, discountAmount: null, total: null } : { ...order, total: null }
}

function context(actor: MockActor): DealerContextResponse {
  requireRole(actor, 'DEALER')
  const dealer = dealerOf(actor)
  const branches = dealer.branches.filter(branch => branch.status === 'ACTIVE' && (actor.branchId == null || branch.id === actor.branchId))
    .map(({ id, branchCode, nameBranch, address }) => ({ id, branchCode, nameBranch, address }))
  return { dealerId: dealer.id, dealerCode: dealer.dealerCode, dealerName: dealer.dealerName, taxCode: dealer.codeTax, salesName: dealer.salesName,
    branchId: actor.branchId ?? null, branches, address: dealer.address }
}

const textError = (field: string, max: number) => new MockApiError(400, 'VALIDATION_FAILED', `${field} exceeds ${max} characters.`, [{ field, message: `Max ${max} characters.` }])

/** Builds the stored order from the request: header from the login (GBR-CM-11), prices from the catalog (GBR-CM-15). */
function build(body: SaveRxOrderRequest, actor: MockActor, previous: StoredOrder | null, id: number): StoredOrder {
  const dealer = dealerOf(actor)

  if ((body.customerName ?? '').length > 255) throw textError('customerName', 255)
  if ((body.storeStaffName ?? '').length > 100) throw textError('storeStaffName', 100)
  const branchId = actor.branchId ?? body.branchId ?? null
  const branch = dealer.branches.find(item => item.id === branchId) ?? null
  if (branchId != null && !branch) throw new MockApiError(403, 'FORBIDDEN', 'Branch outside the dealer.')
  const items: OrderItemResponse[] = (body.items ?? []).map((item, index) => {
    const lens = catalog.lenses.find(entry => entry.id === item.lensId)
    if (!lens) throw new MockApiError(422, 'INVALID_RX_DATA', 'Lens not found.', [{ field: `items[${index}].lensId`, message: 'Unknown lens.' }])
    const quantity = (side: string) => item.eyes.find(eye => eye.side === side)?.quantity ?? 0
    const unitPrice = (quantity('R') + quantity('L')) * lens.unitPriceSingle
    return { ...item, id: id * 10 + index + 1, lensName: lens.nameDaisy, unitPrice }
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
  const discountAmount = Math.round((retailTotal-exempt) * dealer.discountPercent / 100)
  return {
    id, orderCode: previous?.orderCode ?? null, status: previous?.status ?? 'DRAFT', creator: previous?.creator ?? creatorOf(actor),
    dealerId: dealer.id, dealerCode: dealer.dealerCode, dealerName: dealer.dealerName, dealerTaxCode: dealer.codeTax??body.taxCode??null,
    branchId: branch?.id ?? null, branchName: branch?.nameBranch ?? null, salesName: dealer.salesName,
    customerName: body.customerName ?? '', storeStaffName: body.storeStaffName ?? '', priorityId: body.priorityId ?? null,
    expectedDate: body.expectedDate ?? null, note: body.note ?? '', items, additionalServices: services, photoNames: body.photoNames ?? [], contactAddress: body.contactAddress ?? '', contactPhone: body.contactPhone ?? '', serviceCode: body.serviceCode ?? '', mirrorColor: body.mirrorColor ?? '',
    retailTotal, discountPercent: dealer.discountPercent, discountAmount, total: retailTotal - discountAmount,
    createdAt: previous?.createdAt ?? new Date().toISOString(), submittedAt: null, holdDiscount: false, holdCredit: false, warningCodes: [],
  }
}

/** Server-side re-check on submit (GBR-CM-13, MSG-CM-38): one item at least, an ordered eye, SPH on every ordered eye. */
function validateForSubmit(order: StoredOrder) {
  if(!order.items.length)throw new MockApiError(422,'INVALID_RX_DATA','Add at least one lens.')
  order.items.forEach((item,index)=>{
    const lens=catalog.lenses.find(lens=>lens.id===item.lensId)
    const body:SaveRxOrderRequest={...order,branchId:order.branchId,additionalServiceIds:order.additionalServices.map(service=>service.additionalServiceId)}
    const errors=getOrderFieldErrors(requestReference(body,item,lens,catalog.additionalServices,{dealerName:order.branchName??order.dealerName,dealerCode:order.dealerCode,taxCode:order.dealerTaxCode,salesName:order.salesName}),{requireSalesStaff:order.dealerCode==='41001'})
    if(Object.keys(errors).length)throw new MockApiError(422,'INVALID_RX_DATA',Object.values(errors)[0],Object.entries(errors).map(([field,message])=>({field:`items[${index}].${field}`,message})))
  })
}

/** Order code {Dealer}-{Branch?}-{YYMM}-{Seq} (file 00 §2); Seq counts the whole factory in the month. */
function nextCode(order: StoredOrder, state: State): string {
  const now = new Date()
  const yymm = `${String(now.getFullYear()).slice(2)}${String(now.getMonth() + 1).padStart(2, '0')}`
  const codes = [...seedCodes, ...state.orders.map(item => item.orderCode).filter((code): code is string => !!code)]
  const seq = codes.map(code => code.split('-')).filter(parts => parts.at(-2) === yymm).map(parts => Number(parts.at(-1)) || 0)
  const branchCode = dealers.find(item => item.id === order.dealerId)?.branches.find(item => item.id === order.branchId)?.branchCode
  return [order.dealerCode, branchCode, yymm, String(Math.max(0, ...seq) + 1).padStart(3, '0')].filter(Boolean).join('-')
}

function findOwn(state: State, id: number, actor: MockActor): StoredOrder {
  const order = state.orders.find(item => item.id === id)
  if (!order || !visible(order, actor)) throw new MockApiError(404, 'ORDER_NOT_FOUND', 'Order not found.')
  return order
}

/** Summary rows of the orders created on the form, for GET /rx-orders (merged with the seed in mockProduction). */
export function rxOrderRows(actor: MockActor): RxOrderSummaryResponse[] {
  return read().orders.filter(order => visible(order, actor)).map(order => forActor({
    id: order.id, orderCode: order.orderCode, status: order.status, createdAt: order.createdAt, submittedAt: order.submittedAt,
    dealerId: order.dealerId, dealerCode: order.dealerCode, dealerName: order.dealerName, branchId: order.branchId, branchName: order.branchName,
    customerName: order.customerName || null, lensNames: order.items.map(item => item.lensName), retailTotal: order.retailTotal, total: order.total,
    salesName: order.salesName, holdDiscount: order.holdDiscount, holdCredit: order.holdCredit,
  }, actor))
}

/** Returns undefined for requests this module does not handle. */
export function mockRxOrder(method: string | undefined, path: string, body: unknown, actor: MockActor): unknown {
  if (method === 'GET') {
    if (path === '/catalog/lenses') return catalog.lenses
    if (path === '/catalog/additional-services') return catalog.additionalServices.filter(service => service.status === 'ACTIVE').map(({ status: _status, ...service }) => service)
    if (path === '/catalog/technical-limits') return catalog.technicalLimits
    if (path === '/catalog/order-priorities') return catalog.priorities
    if (path === '/dealers/me') return context(actor)
    const detail = /^\/rx-orders\/(\d+)$/.exec(path)
    if (detail && Number(detail[1]) >= FIRST_ID) {
      const { creator: _creator, ...order } = findOwn(read(), Number(detail[1]), actor)
      return forActor(order, actor)
    }
    return undefined
  }
  const state = read()
  const request = (body ?? {}) as SaveRxOrderRequest
  if (method === 'POST' && path === '/rx-orders') {
    requireRole(actor, 'DEALER')
    const id = Math.max(FIRST_ID - 1, ...state.orders.map(order => order.id)) + 1
    const order = build(request, actor, null, id)
    state.orders.push(order); write(state)
    const { creator: _creator, ...response } = order
    return forActor(response, actor)
  }
  const update = /^\/rx-orders\/(\d+)$/.exec(path)
  if (method === 'PUT' && update) {
    const previous = findOwn(state, Number(update[1]), actor)
    if (previous.status !== 'DRAFT' || previous.creator !== creatorOf(actor)) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'Only a draft can be edited by its creator.')
    const order = build(request, actor, previous, previous.id)
    state.orders[state.orders.indexOf(previous)] = order; write(state)
    const { creator: _creator, ...response } = order
    return forActor(response, actor)
  }
  const submit = /^\/rx-orders\/(\d+)\/submit$/.exec(path)
  if (method === 'POST' && submit) {
    const order = findOwn(state, Number(submit[1]), actor)
    if (order.status !== 'DRAFT' || order.creator !== creatorOf(actor)) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'Only a draft can be submitted by its creator.')
    validateForSubmit(order)
    void (body as SubmitRxOrderRequest | undefined)
    // PENDING (mock): the credit check (GBR-CM-17) is not simulated; every sample dealer is within its limit.
    Object.assign(order, { status: 'PENDING' satisfies OrderStatus, orderCode: nextCode(order, state), submittedAt: new Date().toISOString() })
    write(state)
    const { creator: _creator, ...response } = order
    return forActor(response, actor)
  }
  return undefined
}
