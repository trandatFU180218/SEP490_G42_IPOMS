import database from '@/data/mock-data.json'
import { WARRANTY_ORDER_SUFFIX, parseOrderCode } from '@/constants/orderCode'
import type { PageResponse } from '@/types/api'
import type {
  BatchCompleteRequest,
  BatchStartRequest,
  BlankSuggestionResponse,
  CancellationResponse,
  CompleteJobRequest,
  JobDetailResponse,
  JobResponse,
  JobStatus,
  LabOrderStatus,
  LabOrderSummaryResponse,
  LabReasonRequest,
  PackingOrderResponse,
  ProcessLogResponse,
  ProductionSetupItemDraft,
  ProductionSetupResponse,
  ProductionStageResponse,
  QcGate,
  SaveProductionSetupRequest,
  StageStep,
  WaitingBlankRequest,
} from '@/types/production'
import type { ConfirmDefectRequest, DefectReportDetailResponse, DefectReportRequest, DefectReportResponse, DismissDefectRequest, DispositionRequest } from '@/types/quality'
import { DEFECT_SEED, JOB_PATCHES, LOG_SEED, STANDARD_MINUTES, type MockDefect, type MockJobLog } from './mockDefectSeed'
import type {
  ChangeDecisionRequest, CreateDeliveryRequest, DeliveryFailRequest, DeliverySuccessRequest, ItemDeliveryState, LensCatalogItem, OrderChangeRequest,
  OrderDeliveryResponse, OrderHistoryEntry, OrderItemProgress, OrderStatus, RejectOrderRequest, RxOrderResponse, RxOrderSummaryResponse, SaveRxOrderRequest,
} from '@/types/order'
import { changeRequestsOf, createChangeRequest, decideChangeRequest, hasPendingChange } from './mockOrderChange'
import {
  CARRIER_MAX, CS_REASON_MAX, DISPATCH_STATUSES, ORDER_CHANGE_ACCEPT_STATUSES, ORDER_EXPORT_MAX_ROWS, TRACKING_CODE_MAX,
} from '@/constants/orderRules'
import type { WorkerStatisticsResponse } from '@/types/report'
import type { ProductionMode } from '@/types/warranty'
import { MockApiError, page, requireRole, type MockActor } from './mockShared'
import { mockCloseOrderRequests, mockDealerById, mockDealerPaymentTerm, mockSalesDealerIds, type DebtOrderSource } from './mockDealerFinance'
import { DELIVERED_STATUSES, nextDeliveredDate } from '@/constants/creditRules'
import { factoryDate, factoryToday } from '@/constants/dateRules'
import { systemParamRows } from '@/constants/systemParams'
import { ensureWarrantyTicket, initialWarrantyState, mockWarranty, type WarrantyHost, type WarrantyState } from './mockWarranty'
import { rxApplyChange, rxHasOrder, rxOrderRows, rxTakeForReceive } from './mockRxOrder'
import { DELIVERED_ORDER_SEED } from './mockWarrantySeed'
import { BATCH_STAGE_CODES, CANCELLABLE_STATUSES, DIA_SPECIAL_MIN, FAIL_1_LAST_STAGE_SEQ, RESTORE_TARGET, REWORK_STAGE_CODES, TECHNICAL_REASON_MIN_LENGTH as MIN_REASON } from '@/constants/productionRules'

/**
 * Production endpoints (Lab Leader + Worker) for `npm run dev:mock`. Simulates the server rules so the screens can be
 * tried end to end; the backend remains the source of truth. State lives in localStorage and is rebuilt from the seed when
 * SEED_VERSION differs (bump it whenever data/mock-data.json, a *Seed.ts file or the state shape changes).
 */
const KEY = 'ipoms.mock.production'
const SEED_VERSION = '22'
const MAX_TEXT = 255
const REVIEW_STATUSES: readonly LabOrderStatus[] = ['RECEIVED', 'WAITING_BLANK']
const CLOSED_JOB: readonly JobStatus[] = ['FINISHED', 'REPLACED', 'REJECTED']
const INACTIVE_JOB: readonly JobStatus[] = ['REPLACED', 'REJECTED']
const REPORTABLE_JOB: readonly JobStatus[] = ['NOT_STARTED', 'IN_PROGRESS', 'WAITING_QC']
/** Sample master data for GET /catalog/reason-categories (GBR-LL-20). */
const REASON_CATEGORIES: Record<string, { code: string; name: string }[]> = {
  CANNOT_PRODUCE: [
    { code: 'CNC_CAPACITY', name: 'Vượt năng lực máy CNC' }, { code: 'BASE_INCOMPATIBLE', name: 'Base không phù hợp độ' },
    { code: 'CENTER_PUNCTURE', name: 'Nguy cơ thủng tâm' }, { code: 'NO_COMPATIBLE_BLANK', name: 'Không có phôi phù hợp' }, { code: 'OTHER', name: 'Khác' },
  ],
  CANCEL: [
    { code: 'OVER_CAPACITY', name: 'Quá tải công suất' }, { code: 'MACHINE_BREAKDOWN', name: 'Hỏng máy' },
    { code: 'OUT_OF_BLANKS', name: 'Hết phôi' }, { code: 'OTHER', name: 'Khác' },
  ],
}
const OPEN_DEFECT = ['WAITING_QC_CONFIRMATION', 'AWAITING_LAB_DECISION']
/** Stand-in for the coating master data flag "no AR stage" (Coat One is hard coat only). */
const coatingSkipsAr = (coatingName: string) => coatingName.trim().toLowerCase() === 'coat one'

/** dealerName / branchName exist only for the commercial order list; factory responses never carry them. */
type MockOrder = Omit<ProductionSetupResponse, 'orderId'> & {
  id: number; dealerName: string; branchName: string | null; priority: string; onHold: boolean; cancellation: CancellationResponse | null
  /** Commercial total frozen at submission (VAT included, after discount, file 00 §6); set by initialState. */
  total?: number
  /** First time the order was recorded On Delivering; null = not delivered. paymentTermDays: dealer term frozen then. */
  deliveredDate?: string | null; paymentTermDays?: number | null
  /** Orders received from the RX form (UC-CS-01): dealer / branch ids, dates and the full commercial content of the form. */
  dealerId?: number; branchId?: number | null; createdAt?: string; submittedAt?: string | null; source?: RxOrderResponse
  /** UC-CS-12 and the status history shown to CS (UC-CS-10). */
  rejection?: { reason: string; note: string | null; by: string; at: string } | null
  history?: OrderHistoryEntry[]
}
/** One delivery (DB V11 delivery + delivery_item): whole pairs (items) of the order (DR-13), UC-CS-08 / UC-CS-03. */
interface MockShipment {
  id: number; code: string; orderId: number; itemIds: number[]; method: 'SHIPPER' | 'SALES'; carrier: string | null; trackingCode: string | null
  salesName: string | null; status: OrderDeliveryResponse['status']; dispatchedAt: string; dispatchedBy: string
  deliveredAt: string | null; proofImageNames: string[]; failReason: string | null; recordedBy: string | null
}
/** Factory roles never see price, discount, debt, tax code or dealer name (file 00 §2). */
const FACTORY_ROLES = ['LAB_LEADER', 'QC', 'WORKER']
type MockBlank = BlankSuggestionResponse & { blankCode: string | null; lensIds: number[] }
type JobLog = MockJobLog
interface MockJob {
  id: number; jobNumber: string; orderId: number; itemId: number; stageIds: number[]; stageId: number; status: JobStatus; qcGate: QcGate | null
  ownerEmployeeId: number | null; ownerName: string | null; startedAt: string | null; finishedAt: string | null; arCoated: boolean; logs: JobLog[]
  /** Blank used by this production attempt; replacesJobId links a new-blank attempt to the old JOB (GBR-LL-18). */
  blankId: number | null; replacesJobId: number | null; reworkCount: number
  /** Printing or packing on stage 5 (printing → QC2 → packing). */
  step: StageStep | null
}
type MockState = { seedVersion: string; orders: MockOrder[]; openJobs: string[]; jobs: MockJob[]; defects: MockDefect[]; shipments: MockShipment[] } & WarrantyState
export { MockApiError, type MockActor }

const seed = database.production as unknown as {
  stages: ProductionStageResponse[]; blanks: MockBlank[]; parameters: Record<string, string>
} & Pick<MockState, 'orders' | 'openJobs' | 'jobs'>
const STAGES: ProductionStageResponse[] = seed.stages.map(stage => ({ ...stage, standardMinutes: STANDARD_MINUTES[stage.stageCode] ?? null }))


function read(): MockState {
  try {
    const saved = localStorage.getItem(KEY)
    const state = saved ? JSON.parse(saved) as MockState : null
    if (state?.seedVersion === SEED_VERSION) return state
  } catch {
    // Fall back to the seed when storage is unavailable or corrupt.
  }
  return initialState()
}

function initialState(): MockState {
  const base = structuredClone({ orders: seed.orders, openJobs: seed.openJobs, jobs: seed.jobs, defects: DEFECT_SEED })
  const state: MockState = { seedVersion: SEED_VERSION, ...base, warranties: [], tickets: [], deliveries: {}, shipments: [] }
  state.orders.push(...deliveredOrders(state.orders), ...deliveryDemoOrders(state.orders))
  // UC-CS-12 sample: the Lab Leader recorded that order 106 cannot be produced (the order stays Received, CS rejects it).
  const blocked = state.orders.find(order => order.id === 106)
  if (blocked) blocked.cannotProduce = { reasonCategory: 'BASE_INCOMPATIBLE', reason: 'Base yêu cầu không phù hợp với độ cầu, không có phôi thay thế.', reportedBy: 'Lab Leader', reportedAt: `${factoryToday()}T08:40:00+07:00` }
  // Totals are frozen at submission: a later change of the dealer discount does not move the debt of these orders.
  for (const order of state.orders) {
    const retailTotal = retailOf(order)
    order.total = retailTotal - Math.round(retailTotal * (mockDealerById(dealerIdOf(order))?.discountPercent ?? 0) / 100)
    // A seeded order already in a delivery status gets a fixed past delivery date (here: its due date) and the term frozen
    // then, so write() never stamps it with today. Seeded onHold orders have their RELEASE_HELD_ORDER in mockFinanceSeed (105).
    if (!order.deliveredDate && DELIVERED_STATUSES.includes(order.status as OrderStatus)) order.deliveredDate = order.dueDate ? factoryDate(order.dueDate) : factoryToday()
    order.deliveredDate ??= null
    order.paymentTermDays = order.deliveredDate ? mockDealerPaymentTerm(dealerIdOf(order)) : null
  }
  // A delivered order has finished JOBs: the copies get one FINISHED JOB per item (warranty requests point to it, UC-SL-11).
  let nextJobId = Math.max(...state.jobs.map(job => job.id)) + 1
  for (const { id, copyOf } of [...DELIVERED_ORDER_SEED, ...DELIVERY_DEMO_SEED]) {
    const copy = state.orders.find(order => order.id === id)!, source = state.orders.find(order => order.id === copyOf)!
    source.items.forEach((item, index) => {
      // The source order may not have reached production: any JOB then serves as the shape.
      const job = state.jobs.find(candidate => candidate.orderId === copyOf && candidate.itemId === item.itemId) ?? state.jobs[0]
      if (job) state.jobs.push({ ...structuredClone(job), id: nextJobId++, orderId: id, itemId: copy.items[index].itemId, jobNumber: `LW-D${id}${index + 1}`, status: 'FINISHED', logs: [] })
    })
  }
  for (const job of state.jobs) {
    const lensId = state.orders.find(order => order.id === job.orderId)?.items.find(item => item.itemId === job.itemId)?.lensId
    Object.assign(job, { blankId: job.blankId ?? suggestedBlanks(lensId ?? 0)[0]?.id ?? null, replacesJobId: job.replacesJobId ?? null, reworkCount: job.reworkCount ?? 0 })
    if (LOG_SEED[job.id]) job.logs = LOG_SEED[job.id]
    job.step = stepOnEntry(job.stageId)
    if (job.step && job.status === 'FINISHED') job.step = 'PACKING'
    if (JOB_PATCHES[job.id]) Object.assign(job, JOB_PATCHES[job.id], { ownerEmployeeId: null, ownerName: null })
  }
  // The On delivering sample left with its first pair by shipper (UC-CS-08); CS records the result (UC-CS-03).
  const sent = state.orders.find(order => order.id === 131)
  if (sent) state.shipments.push({ id: 1, code: `GH-${sent.orderCode}-1`, orderId: sent.id, itemIds: sent.items.map(item => item.itemId), method: 'SHIPPER', carrier: 'Giao Hàng Nhanh',
    trackingCode: 'GHN26110131', salesName: null, status: 'ON_DELIVERING', dispatchedAt: `${factoryToday()}T09:15:00+07:00`, dispatchedBy: 'CS / Lab',
    deliveredAt: null, proofImageNames: [], failReason: null, recordedBy: null })
  return Object.assign(state, initialWarrantyState(warrantyHost(state)))
}

/** Delivery samples for CS (UC-CS-08 / 03): copies of seeded orders with their own ids, every JOB finished. */
const DELIVERY_DEMO_SEED = [
  { id: 130, orderCode: '41002-2611-030', copyOf: 102, status: 'READY_TO_DELIVERY' },
  { id: 131, orderCode: '41003-2611-031', copyOf: 105, status: 'ON_DELIVERING' },
] as const
function deliveryDemoOrders(orders: MockOrder[]): MockOrder[] {
  return DELIVERY_DEMO_SEED.map(({ id, orderCode, copyOf, status }) => {
    const source = structuredClone(orders.find(order => order.id === copyOf) as MockOrder)
    return { ...source, id, orderCode, status: status as unknown as LabOrderStatus, onHold: false, changeRequest: null, cannotProduce: null, draft: null,
      items: source.items.map((item, index) => ({ ...item, itemId: id * 10 + index + 1 })) }
  })
}

/**
 * Delivered orders for the warranty tickets (copies of seeded orders with their own ids). SUCCESS_DELIVERY is a
 * commercial status: factory lists filter by statusCodes and never request it.
 */
function deliveredOrders(orders: MockOrder[]): MockOrder[] {
  return DELIVERED_ORDER_SEED.map(({ id, orderCode, copyOf, deliveredAt }) => {
    const source = structuredClone(orders.find(order => order.id === copyOf) as MockOrder)
    return { ...source, id, orderCode, status: 'SUCCESS_DELIVERY' as unknown as LabOrderStatus, onHold: false, deliveredDate: factoryDate(deliveredAt),
      items: source.items.map((item, index) => ({ ...item, itemId: id * 10 + index + 1 })) }
  })
}

/** Entering stage 5 starts with printing; other stages have no step. */
function stepOnEntry(stageId: number): StageStep | null {
  return stageOf(stageId).stageCode === 'PRINTING_PACKING' ? 'PRINTING' : null
}

function write(state: MockState) {
  // The first delivery status sets delivered_date once (debt starts, file 00 §6), whichever handler wrote it.
  const today = factoryToday()
  for (const order of state.orders) {
    const delivered = nextDeliveredDate(order.status as OrderStatus, order.deliveredDate, today)
    if (delivered && !order.deliveredDate) Object.assign(order, { deliveredDate: delivered, paymentTermDays: mockDealerPaymentTerm(dealerIdOf(order)) })
  }
  try { localStorage.setItem(KEY, JSON.stringify(state)) } catch { /* the change only lasts for this request */ }
}

function today(at: Date = new Date()) {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(at)
}


// ---- Orders (Lab Leader) ------------------------------------------------------------------------

function jobProgress(order: MockOrder, state: MockState) {
  const active = state.jobs.filter(job => job.orderId === order.id && !INACTIVE_JOB.includes(job.status))
  const finished = active.filter(job => job.status === 'FINISHED').length
  return { jobCount: active.length, finishedJobCount: finished, canMarkReady: order.status === 'IN_PROCESS' && active.length > 0 && finished === active.length }
}

function summary(order: MockOrder): LabOrderSummaryResponse {
  return {
    id: order.id, orderCode: order.orderCode, status: order.status,
    customerName: order.customerName, priority: order.priority, dueDate: order.dueDate, itemCount: order.items.length, onHold: order.onHold,
    expectedBlankDate: order.expectedBlankDate, waitingBlankNote: order.waitingBlankNote, cannotProduce: order.cannotProduce,
    changeRequestState: order.changeRequest?.state ?? null, cancellation: order.cancellation,
  }
}

const LENS_PRICE = 850_000

const DEALER_NAMES = [...new Set(seed.orders.map(item => item.dealerName))]
/** Sample ids: dealer = position of its name in the seed (Kính Mắt Bình Minh = 1), branch = position among that dealer's branches. */
const dealerIdOf = (order: MockOrder) => order.dealerId ?? DEALER_NAMES.indexOf(order.dealerName) + 1
const branchIdOf = (order: MockOrder) => {
  if (order.dealerId !== undefined) return order.branchId ?? null
  if (!order.branchName) return null
  const branches = [...new Set(seed.orders.filter(item => item.dealerName === order.dealerName && item.branchName).map(item => item.branchName))]
  return branches.indexOf(order.branchName) + 1
}

/**
 * Data scope (GBR-CM-23): Head Office sees every branch of its dealer, a Branch only its own orders, a Sales the dealers
 * currently assigned to them; other staff are not limited here.
 */
function inDealerScope(order: MockOrder, actor: MockActor): boolean {
  if (actor.roles.includes('SALES')) return mockSalesDealerIds(actor.employeeId).includes(dealerIdOf(order))
  if (actor.dealerId == null) return true
  if (dealerIdOf(order) !== actor.dealerId) return false
  return actor.branchId == null || branchIdOf(order) === actor.branchId
}

const retailOf = (order: MockOrder) => order.items.reduce((sum, item) => sum + ((item as { unitPrice?: number }).unitPrice ?? LENS_PRICE), 0)

/** Review Approval Request (warranty remake price): the request still waits for the Director (Chargeable, proposal Pending). */
export function warrantyPriceOpen(requestId: number): boolean {
  const request = read().warranties.find(item => item.id === requestId)
  return !!request && request.processingStatus === 'CHARGEABLE' && request.preferential?.approval === 'PENDING'
}
/** Director decision on the preferential price; rejected → the standard price applies (warrantyFinalPrice, PENDING). */
export function decideWarrantyPrice(requestId: number, approved: boolean, by: string): boolean {
  const state = read()
  const request = state.warranties.find(item => item.id === requestId)
  if (!request?.preferential) return false
  const at = new Date().toISOString()
  Object.assign(request.preferential, { approval: approved ? 'APPROVED' : 'REJECTED', approvedBy: by, approvedAt: at })
  request.history.push({ action: approved ? 'priceApproved' : 'priceRejected', detail: null, by, at })
  write(state)
  return true
}

/** Every seeded order for the debt rules (all dealers, no actor scope). */
export function productionDebtOrders(): DebtOrderSource[] {
  return read().orders.map(order => ({
    orderId: order.id, orderCode: order.orderCode, branchName: order.branchName, status: order.status as OrderStatus, total: order.total ?? 0,
    holdCredit: order.onHold, deliveredDate: order.deliveredDate ?? null, paymentTermDays: order.paymentTermDays, dealerId: dealerIdOf(order),
  }))
}

/** Commercial row of a seeded order (RxOrderSummaryResponse). Dealer accounts get no net total (GBR-CM-08). */
function orderRow(order: MockOrder, actor: MockActor, state?: MockState): RxOrderSummaryResponse {
  const created = new Date(order.createdAt ?? `${order.dueDate}T09:00:00`)
  if (!order.createdAt) created.setDate(created.getDate() - 5 - (order.id % 3))
  const cs = actor.roles.includes('CS')
  const delivery = state ? shipmentsOf(state, order.id) : []
  const dealer = mockDealerById(dealerIdOf(order))
  const retailTotal = retailOf(order)
  return {
    id: order.id, orderCode: order.orderCode, status: order.status as RxOrderSummaryResponse['status'],
    createdAt: created.toISOString(), submittedAt: created.toISOString(),
    dealerId: dealerIdOf(order), dealerCode: dealer?.dealerCode ?? '', dealerName: order.dealerName,
    branchId: branchIdOf(order), branchName: order.branchName, customerName: order.customerName,
    lensNames: order.items.map(item => item.lensName), retailTotal,
    // GBR-CM-25 / UC-CS-09: dealer accounts get the retail total only; CS gets no price at all (retailTotal kept for the type, FE hides it).
    total: actor.roles.includes('DEALER') || cs ? null : order.total ?? retailTotal,
    salesName: dealer?.salesName ?? null, holdDiscount: false, holdCredit: order.onHold, deliveredDate: order.deliveredDate ?? null,
    dueDate: order.dueDate, itemCount: order.items.length, changeRequestPending: hasPendingChange(order.id), cannotProduce: !!order.cannotProduce,
    expectedBlankDate: order.expectedBlankDate, unsentItemCount: state ? unsentItems(state, order).length : 0,
    lastDelivery: delivery.length ? shipmentResponse(delivery.at(-1) as MockShipment) : null,
  }
}

/**
 * GET /rx-orders/{id} for a seeded order: the full RxOrderResponse (items with R/L values), shaped like the real
 * OrderResponse, built from the same seed as the list row. Values the seed does not hold stay null / empty.
 */
function orderDetail(order: MockOrder, actor: MockActor, deliveredAt?: string, state?: MockState): RxOrderResponse {
  const row = orderRow(order, actor, state)
  const dealer = mockDealerById(dealerIdOf(order))
  const cs = actor.roles.includes('CS')
  const extra: Partial<RxOrderResponse> = {
    cannotProduce: order.cannotProduce, expectedBlankDate: order.expectedBlankDate, waitingBlankNote: order.waitingBlankNote, rejection: order.rejection ?? null,
    history: order.history ?? [], itemProgress: state ? itemProgress(state, order) : [],
    warrantyTicketId: state?.tickets.find(ticket => ticket.orderId === order.id && !ticket.deleted)?.id ?? null,
    deliveries: state && shipmentsOf(state, order.id).length ? shipmentsOf(state, order.id).map(shipmentResponse) : deliveriesOf(order, deliveredAt),
  }
  // A received form order keeps the content of the form; status, holds and the factory data come from here.
  if (order.source) {
    return { ...order.source, ...extra, status: row.status, holdCredit: false, holdDiscount: false, deliveredDate: row.deliveredDate, changeRequests: changeRequestsOf(order.id),
      ...(cs || actor.roles.includes('DEALER') ? { total: null, discountPercent: null, discountAmount: null } : {}) }
  }
  return { ...extra,
    id: row.id, orderCode: row.orderCode, status: row.status, dealerId: row.dealerId, dealerCode: row.dealerCode, dealerName: row.dealerName,
    // Tax code from the dealer master data (GBR-CM-11), as the real OrderResponse; the seed has no store staff name.
    dealerTaxCode: dealer?.codeTax ?? null, taxCode: dealer?.codeTax ?? undefined, branchId: row.branchId, branchName: row.branchName, salesName: row.salesName, customerName: order.customerName,
    storeStaffName: '', priorityId: null, expectedDate: order.dueDate, note: order.note ?? '',
    items: order.items.map(item => ({
      id: item.itemId, lensId: item.lensId, lensName: item.lensName, unitPrice: (item as { unitPrice?: number }).unitPrice ?? LENS_PRICE,
      frame: null, tint: null,
      eyes: item.eyes.map(eye => ({
        side: eye.eye, sph: eye.sph, cyl: eye.cyl, axis: eye.axis, addPower: eye.add, pdFar: eye.pd, pdNear: null, decentration: null,
        base: eye.base, dia: null, prism: null, prismBase: null, quantity: eye.quantity,
      })),
    })),
    additionalServices: [], photoNames: [], retailTotal: row.retailTotal,
    discountPercent: actor.roles.includes('DEALER') ? null : dealer?.discountPercent ?? null, discountAmount: null, total: row.total,
    createdAt: row.createdAt, submittedAt: row.submittedAt, holdDiscount: row.holdDiscount, holdCredit: row.holdCredit, deliveredDate: row.deliveredDate, warningCodes: [],
    deliveries: extra.deliveries, returnReason: null, changeRequests: changeRequestsOf(order.id),
    ...(cs ? { discountPercent: null } : {}),
  }
}

// ---- CS: receive, reject, change decisions, deliveries, export (UC-CS-01…03, 08, 12, 13) ---------------------------

const shipmentsOf = (state: MockState, orderId: number) => state.shipments.filter(shipment => shipment.orderId === orderId)
function shipmentResponse(shipment: MockShipment): OrderDeliveryResponse {
  return { id: shipment.id, deliveryCode: shipment.code, method: shipment.method, carrier: shipment.carrier, trackingCode: shipment.trackingCode,
    status: shipment.status, deliveredAt: shipment.deliveredAt, failReason: shipment.failReason, proofImageName: shipment.proofImageNames[0] ?? null,
    itemIds: shipment.itemIds, salesName: shipment.salesName, dispatchedAt: shipment.dispatchedAt, dispatchedBy: shipment.dispatchedBy,
    proofImageNames: shipment.proofImageNames, recordedBy: shipment.recordedBy }
}
function itemDeliveryState(state: MockState, orderId: number, itemId: number): ItemDeliveryState {
  const last = state.shipments.filter(shipment => shipment.orderId === orderId && shipment.itemIds.includes(itemId)).at(-1)
  if (!last) return 'NOT_SENT'
  return last.status === 'ON_DELIVERING' ? 'SENT' : last.status === 'SUCCESS' ? 'DELIVERED' : 'FAILED'
}
/** Pairs that can still be sent (UC-CS-08): order Ready to delivery / On delivering, item never sent (DR-13: whole pairs). */
function unsentItems(state: MockState, order: MockOrder) {
  if (!DISPATCH_STATUSES.includes(order.status as OrderStatus)) return []
  return order.items.filter(item => itemDeliveryState(state, order.id, item.itemId) === 'NOT_SENT')
}
function itemProgress(state: MockState, order: MockOrder): OrderItemProgress[] {
  const ready = DISPATCH_STATUSES.includes(order.status as OrderStatus)
  return order.items.map(item => ({
    itemId: item.itemId,
    jobs: state.jobs.filter(job => job.orderId === order.id && job.itemId === item.itemId && !INACTIVE_JOB.includes(job.status))
      .map(job => ({ jobNumber: job.jobNumber, stageName: stageOf(job.stageId)?.stageName ?? null, status: job.status })),
    deliveryState: itemDeliveryState(state, order.id, item.itemId),
    readyToSend: ready && itemDeliveryState(state, order.id, item.itemId) === 'NOT_SENT',
  }))
}
const logStatus = (order: MockOrder, status: OrderStatus, by: string, note: string | null = null) =>
  { order.history = [...(order.history ?? []), { status, by, at: new Date().toISOString(), note }] }
const stateChanged = (status: string) => new MockApiError(409, 'ORDER_STATE_CHANGED', `The order status has changed to ${status}. The screen has been refreshed.`)
const csText = (value: unknown, field: string, required: boolean, max = CS_REASON_MAX) => {
  const text = String(value ?? '').trim()
  if (required && !text) throw new MockApiError(400, 'VALIDATION_FAILED', `The ${field} field is required.`, [{ field, message: 'MSG-CM-02' }])
  if (text.length > max) throw new MockApiError(400, 'VALIDATION_FAILED', `Exceeds the maximum length of ${max} characters.`, [{ field, message: 'MSG-CM-08' }])
  return text || null
}
const catalogLenses = () => (database.catalog as unknown as { lenses: LensCatalogItem[] }).lenses

/** A Pending form order received by CS becomes a production order (Lab queue) keeping the form content (source). */
function fromFormOrder(form: RxOrderResponse & { paymentTermDays?: number | null }): MockOrder {
  const priorities = (database.catalog as unknown as { priorities: { id: number; priorityName: string }[] }).priorities
  return {
    id: form.id, orderCode: form.orderCode ?? String(form.id), status: 'RECEIVED', dealerName: form.dealerName, branchName: form.branchName,
    dealerId: form.dealerId, branchId: form.branchId, createdAt: form.createdAt, submittedAt: form.submittedAt, source: form,
    customerName: form.customerName, dueDate: form.expectedDate, note: form.note || null, priority: priorities.find(item => item.id === form.priorityId)?.priorityName ?? 'Normal',
    onHold: false, expectedBlankDate: null, waitingBlankNote: null, cannotProduce: null, changeRequest: null, cancellation: null, draft: null, total: form.total ?? form.retailTotal,
    deliveredDate: null, paymentTermDays: null, history: [],
    items: form.items.map(item => {
      const lens = catalogLenses().find(entry => entry.id === item.lensId)
      const frame = item.frame
      return {
        itemId: item.id, unitPrice: item.unitPrice, lensId: item.lensId, lensName: item.lensName, lensType: lens?.lensTypeName ?? '', lensDesign: lens?.designName ?? '',
        refractiveIndex: lens?.refractiveIndexLabel ?? lens?.refractiveIndex.toFixed(2) ?? '', coatingName: lens?.coatingName ?? '', ultraThin: false,
        frameSize: frame?.a && frame.b ? { a: frame.a, b: frame.b, dbl: frame.c ?? 0 } : null,
        requestedBase: item.eyes.find(eye => eye.base !== null)?.base ?? null,
        eyes: item.eyes.filter(eye => eye.quantity > 0).map(eye => ({ eye: eye.side, sph: eye.sph, cyl: eye.cyl, axis: eye.axis, add: eye.addPower, pd: eye.pdFar, base: eye.base, quantity: eye.quantity })),
      } as unknown as MockOrder['items'][number]
    }),
  }
}

/** Accepted change of a production order: the proposal replaces header and R/L values (lens included); the Lab sees the changed fields. */
function applyProposal(order: MockOrder, proposal: SaveRxOrderRequest) {
  Object.assign(order, { customerName: proposal.customerName ?? order.customerName, note: proposal.note ?? order.note, dueDate: proposal.expectedDate ?? order.dueDate })
  proposal.items.forEach((next, index) => {
    const item = order.items[index]
    if (!item) return
    const lens = catalogLenses().find(entry => entry.id === next.lensId)
    if (lens) Object.assign(item, { lensId: lens.id, lensName: lens.nameDaisy })
    item.eyes = next.eyes.filter(eye => eye.quantity > 0).map(eye => ({ eye: eye.side, sph: eye.sph, cyl: eye.cyl, axis: eye.axis, add: eye.addPower, pd: eye.pdFar, base: eye.base, quantity: eye.quantity }))
  })
  if (order.source) order.source = { ...order.source, customerName: proposal.customerName ?? order.source.customerName, expectedDate: proposal.expectedDate ?? order.source.expectedDate,
    note: proposal.note ?? order.source.note, items: order.source.items.map((item, index) => proposal.items[index] ? { ...item, ...proposal.items[index], id: item.id, lensName: order.items[index]?.lensName ?? item.lensName } : item) }
}

const PROOF_FILE = /\.(jpe?g|png|webp)$/i
function exportFile(rows: RxOrderSummaryResponse[], actor: MockActor): Blob {
  const sales = actor.roles.includes('SALES')
  const date = (value: string | null | undefined) => (value ? value.slice(0, 10).split('-').reverse().join('/') : '')
  const cell = (value: unknown) => `"${String(value ?? '').replaceAll('"', '""')}"`
  const header = ['Mã đơn', 'Đại lý', 'Chi nhánh', 'Ngày đặt', 'Ngày hẹn trả', 'Tròng kính', 'Số cặp', 'Trạng thái', 'Nhãn', ...(sales ? ['Tổng đơn'] : [])]
  const lines = rows.map(row => [row.orderCode, row.dealerName, row.branchName, date(row.createdAt), date(row.dueDate), row.lensNames.join(', '), row.itemCount ?? row.lensNames.length,
    row.status, [row.changeRequestPending ? 'CHANGE_REQUESTED' : '', row.cannotProduce ? 'CANNOT_PRODUCE' : ''].filter(Boolean).join(' '), ...(sales ? [row.total ?? ''] : [])].map(cell).join(','))
  // PENDING(BE): the real file is IPOMS_Orders_YYYYMMDD_HHmm.xlsx (GBR-CS-04); the mock writes the same columns as CSV.
  return new Blob(['\uFEFF' + [header.map(cell).join(','), ...lines].join('\r\n')], { type: 'text/csv;charset=utf-8' })
}

/** Returns the response, or undefined when the request is not a CS order action. */
function csOrderAction(method: string | undefined, path: string, params: URLSearchParams, body: unknown, actor: MockActor, state: MockState): unknown {
  if (method === 'GET' && path === '/rx-orders/export') {
    requireRole(actor, 'CS', 'SALES')
    const all = new URLSearchParams(params); all.set('page', '0'); all.set('size', String(ORDER_EXPORT_MAX_ROWS + 1))
    const rows = listOrders(all, state, actor).content
    if (!rows.length) throw new MockApiError(422, 'EXPORT_EMPTY', 'There is no data to export for the selected filters.')
    if (rows.length > ORDER_EXPORT_MAX_ROWS) throw new MockApiError(422, 'EXPORT_TOO_LARGE', `The export is limited to ${ORDER_EXPORT_MAX_ROWS} rows. Please narrow the filters.`)
    return exportFile(rows, actor)
  }
  const action = /^\/rx-orders\/(\d+)\/(receive|reject|deliveries)$/.exec(path)
  const decision = /^\/rx-orders\/(\d+)\/change-requests\/(\d+)\/(accept|reject)$/.exec(path)
  const result = /^\/deliveries\/(\d+)\/(success|fail)$/.exec(path)
  if (method !== 'POST' || (!action && !decision && !result)) return undefined
  requireRole(actor, 'CS')
  const now = new Date().toISOString()

  if (decision) {
    const id = Number(decision[1]); const accepted = decision[3] === 'accept'
    const order = state.orders.find(item => item.id === id)
    const formRow = order ? undefined : rxOrderRows(actor).find(row => row.id === id)
    if (!order && !formRow) throw new MockApiError(404, 'ORDER_NOT_FOUND', 'Order not found.')
    const status = (order?.status ?? formRow?.status) as OrderStatus
    if (accepted && !ORDER_CHANGE_ACCEPT_STATUSES.includes(status)) throw new MockApiError(409, 'ORDER_CHANGE_NOT_ACCEPTABLE', 'The order has already been released for production; the change can only be rejected.')
    const request = decideChangeRequest(id, Number(decision[2]), accepted, (body as ChangeDecisionRequest | undefined)?.reason)
    if (order) {
      if (accepted && request.proposal) applyProposal(order, request.proposal)
      order.changeRequest = accepted ? { state: 'ACCEPTED', changedFields: request.changedFields.map(change => ({ itemId: order.items[Number(change.field.split('.')[1]) - 1]?.itemId ?? null, field: change.field })) } : null
      logStatus(order, order.status as OrderStatus, actor.name, accepted ? 'CHANGE_ACCEPTED' : `CHANGE_REJECTED: ${request.decisionReason}`)
      write(state)
    } else if (accepted && request.proposal) rxApplyChange(id, request.proposal, actor)
    const { orderId: _orderId, proposal: _proposal, ...response } = request
    return response
  }

  if (action) {
    const id = Number(action[1])
    if (action[2] === 'receive') {
      const form = rxTakeForReceive(id)
      if (!form) {
        const existing = state.orders.find(item => item.id === id)
        if (!existing) throw new MockApiError(404, 'ORDER_NOT_FOUND', 'Order not found.')
        throw stateChanged(existing.status)
      }
      const order = fromFormOrder(form)
      logStatus(order, 'RECEIVED', actor.name)
      state.orders.push(order)
      write(state)
      return orderDetail(order, actor, undefined, state)
    }
    const order = state.orders.find(item => item.id === id)
    if (!order) {
      if (rxHasOrder(id)) throw stateChanged('PENDING')
      throw new MockApiError(404, 'ORDER_NOT_FOUND', 'Order not found.')
    }
    if (action[2] === 'reject') {
      const request = (body ?? {}) as RejectOrderRequest
      const note = csText(request.note, 'note', false)
      let reason: string
      if (order.status === 'RECEIVED' && order.cannotProduce) reason = order.cannotProduce.reason
      else if (order.status === 'WAITING_BLANK') reason = csText(request.reason, 'reason', true) as string
      else throw stateChanged(order.status)
      Object.assign(order, { status: 'REJECTED', rejection: { reason, note, by: actor.name, at: now } })
      logStatus(order, 'REJECTED', actor.name, note ? `${reason} · ${note}` : reason)
      write(state)
      mockCloseOrderRequests(order.id, 'REJECTED')
      return orderDetail(order, actor, undefined, state)
    }
    // deliveries: Record On Delivering (UC-CS-08)
    const request = (body ?? {}) as CreateDeliveryRequest
    if (!DISPATCH_STATUSES.includes(order.status as OrderStatus)) throw stateChanged(order.status)
    const unsent = unsentItems(state, order).map(item => item.itemId)
    const itemIds = [...new Set((request.itemIds ?? []).map(Number))]
    if (!itemIds.length) throw new MockApiError(400, 'VALIDATION_FAILED', 'Select at least one pair.', [{ field: 'itemIds', message: 'MSG-CM-02' }])
    if (itemIds.some(itemId => !unsent.includes(itemId))) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'A selected pair has already been sent. The screen has been refreshed.')
    if (request.method !== 'SHIPPER' && request.method !== 'SALES') throw new MockApiError(400, 'VALIDATION_FAILED', 'Select the delivery method.', [{ field: 'method', message: 'MSG-CM-02' }])
    let salesName: string | null = null
    if (request.method === 'SALES') {
      const sales = database.accounts.find(account => account.employeeId === request.salesEmployeeId && account.roles.includes('SALES'))
      if (!sales) throw new MockApiError(400, 'VALIDATION_FAILED', 'Select the Sales who delivers.', [{ field: 'salesEmployeeId', message: 'MSG-CM-02' }])
      salesName = sales.fullName
    }
    const carrier = request.method === 'SHIPPER' ? csText(request.carrier, 'carrier', false, CARRIER_MAX) : null
    const trackingCode = request.method === 'SHIPPER' ? csText(request.trackingCode, 'trackingCode', false, TRACKING_CODE_MAX) : null
    const shipment: MockShipment = { id: Math.max(0, ...state.shipments.map(item => item.id)) + 1, code: `GH-${order.orderCode}-${shipmentsOf(state, order.id).length + 1}`, orderId: order.id,
      itemIds, method: request.method, carrier, trackingCode, salesName, status: 'ON_DELIVERING', dispatchedAt: now, dispatchedBy: actor.name,
      deliveredAt: null, proofImageNames: [], failReason: null, recordedBy: null }
    state.shipments.push(shipment)
    if ((order.status as string) !== 'ON_DELIVERING') { order.status = 'ON_DELIVERING' as LabOrderStatus; logStatus(order, 'ON_DELIVERING', actor.name, shipment.code) }
    write(state)
    return shipmentResponse(shipment)
  }

  // Record Delivery Result (UC-CS-03)
  const shipment = state.shipments.find(item => item.id === Number(result![1]))
  if (!shipment) throw new MockApiError(404, 'NOT_FOUND', 'The delivery does not exist.')
  const order = state.orders.find(item => item.id === shipment.orderId) as MockOrder
  if (shipment.status !== 'ON_DELIVERING') throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'The result of this delivery has already been recorded. The screen has been refreshed.')
  if (result![2] === 'fail') {
    const reason = csText((body as DeliveryFailRequest | undefined)?.reason, 'reason', true) as string
    Object.assign(shipment, { status: 'FAILED', failReason: reason, recordedBy: actor.name })
    order.status = 'FAIL_DELIVERY' as LabOrderStatus
    logStatus(order, 'FAIL_DELIVERY', actor.name, reason)
    write(state)
    return shipmentResponse(shipment)
  }
  const request = (body ?? {}) as DeliverySuccessRequest & { fileNames?: string[] }
  const files = request.fileNames ?? []
  if (!files.length) throw new MockApiError(400, 'VALIDATION_FAILED', 'Attach at least one proof photo.', [{ field: 'files', message: 'MSG-CM-02' }])
  if (files.some(name => !PROOF_FILE.test(name))) throw new MockApiError(400, 'VALIDATION_FAILED', 'Proof photos must be JPG, PNG or WEBP images.', [{ field: 'files', message: 'MSG-CM-03' }])
  const deliveredAt = String(request.deliveredAt ?? '')
  if (!deliveredAt || Number.isNaN(Date.parse(deliveredAt))) throw new MockApiError(400, 'VALIDATION_FAILED', 'The delivered date is required.', [{ field: 'deliveredAt', message: 'MSG-CM-02' }])
  if (Date.parse(deliveredAt) > Date.now() + 60_000) throw new MockApiError(400, 'VALIDATION_FAILED', 'The delivered date cannot be later than now.', [{ field: 'deliveredAt', message: 'MSG-CM-04' }])
  Object.assign(shipment, { status: 'SUCCESS', deliveredAt, proofImageNames: files, recordedBy: actor.name })
  // Every pair delivered → Success delivery; the warranty (12 months) starts from this date and the ticket is created (GBR-CS-01).
  if (order.items.every(item => itemDeliveryState(state, order.id, item.itemId) === 'DELIVERED')) {
    order.status = 'SUCCESS_DELIVERY' as LabOrderStatus
    logStatus(order, 'SUCCESS_DELIVERY', actor.name, shipment.code)
    ensureWarrantyTicket(state, warrantyHost(state), order.id, deliveredAt)
  }
  write(state)
  return shipmentResponse(shipment)
}

/**
 * Delivery records of a seeded order, derived from its status (the seed has no delivery table): one delivery by shipper
 * for On Delivering / Success / Fail Delivery; none before. Each delivery carries whole pairs (file 00 §2).
 */
function deliveriesOf(order: MockOrder, deliveredAt?: string): OrderDeliveryResponse[] {
  const result = { ON_DELIVERING: 'ON_DELIVERING', SUCCESS_DELIVERY: 'SUCCESS', FAIL_DELIVERY: 'FAILED' } as const
  const status = result[order.status as keyof typeof result]
  if (!status) return []
  return [{
    deliveryCode: `GH-${order.orderCode}`, method: 'SHIPPER', carrier: 'Giao Hàng Nhanh', trackingCode: `GHN${String(order.id).padStart(8, '0')}`, status,
    // The recorded delivery date (warranty ticket) when there is one, otherwise the due date of the seed.
    deliveredAt: status === 'ON_DELIVERING' ? null : deliveredAt ?? `${order.dueDate}T15:30:00+07:00`,
    failReason: status === 'FAILED' ? 'Cửa hàng đóng cửa, không có người nhận.' : null,
    proofImageName: status === 'SUCCESS' ? `giao-hang-${order.orderCode}.jpg` : null,
  }]
}

/**
 * Commercial order list (UC-DE-04, GBR-CM-23/24): seeded orders + orders created on the form. Keyword = order code or
 * customer; statusCodes, branchId, dealerId and the order date range are ANDed; newest first, then code descending.
 */
function listOrders(params: URLSearchParams, state: MockState, actor: MockActor): PageResponse<RxOrderSummaryResponse> {
  const keyword = (params.get('keyword') ?? '').trim().toLowerCase()
  const statuses = params.get('statusCodes')?.split(',').filter(Boolean) ?? []
  const dealerId = params.get('dealerId')
  const branchId = params.get('branchId')
  const from = params.get('fromDate'), to = params.get('toDate')
  if (from && to && from > to) throw new MockApiError(400, 'VALIDATION_FAILED', 'The start date cannot be later than the end date.', [{ field: 'fromDate', message: 'MSG-CM-39' }])
  if (branchId && actor.branchId != null && Number(branchId) !== actor.branchId) throw new MockApiError(403, 'FORBIDDEN', 'Branch outside your scope.')
  const day = (iso: string) => today(new Date(iso))
  const cs = actor.roles.includes('CS')
  const changeOnly = params.get('changeRequestPending') === 'true'
  const rows = [...rxOrderRows(actor).map(row => (cs ? { ...row, total: null } : row)), ...state.orders.filter(order => inDealerScope(order, actor)).map(order => orderRow(order, actor, state))]
    // GBR-CM-20: orders still held for credit / discount never reach CS.
    .filter(row => !cs || (!row.holdCredit && !row.holdDiscount))
    .filter(row => !changeOnly || row.changeRequestPending)
    .filter(row => !statuses.length || statuses.includes(row.status))
    .filter(row => !dealerId || String(row.dealerId) === dealerId)
    .filter(row => !branchId || String(row.branchId) === branchId)
    .filter(row => (!from || day(row.createdAt) >= from) && (!to || day(row.createdAt) <= to))
    .filter(row => !keyword || [row.orderCode ?? '', row.customerName ?? ''].some(value => value.toLowerCase().includes(keyword)))
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt) || (b.orderCode ?? '').localeCompare(a.orderCode ?? ''))
  return page(rows, params)
}

/** Factory roles other than the Lab Leader get the order without dealer or customer data. */
function packingRow(order: MockOrder, state: MockState): PackingOrderResponse {
  return { id: order.id, orderCode: order.orderCode, status: order.status, priority: order.priority, dueDate: order.dueDate, ...jobProgress(order, state) }
}

/** Sample M_comp (D) by refractive index; the real values come from the technical limit table (GBR-CM-02). */
const TECHNICAL_LIMIT: Record<string, number> = { '1.50': 6, '1.56': 8, '1.60': 9, '1.67': 10, '1.74': 11 }

function detail(order: MockOrder): ProductionSetupResponse {
  const { id, dealerName: _dealer, branchName: _branch, priority: _priority, onHold: _onHold, cancellation: _cancellation, ...rest } = order
  return { orderId: id, ...rest, items: rest.items.map(item => ({ ...item, skipArCoat: coatingSkipsAr(item.coatingName), technicalLimit: TECHNICAL_LIMIT[item.refractiveIndex] ?? null })) }
}

function suggestedBlanks(lensId: number): BlankSuggestionResponse[] {
  return seed.blanks
    .filter(blank => blank.blankCode && blank.lensIds.includes(lensId))
    .map(({ lensIds: _lensIds, ...blank }) => ({ ...blank, blankCode: blank.blankCode as string }))
}

function requireReason(text: unknown, field = 'reason') {
  const value = String(text ?? '')
  if (!value.trim() || value.length > MAX_TEXT) throw new MockApiError(400, 'VALIDATION_FAILED', `Reason is required (max ${MAX_TEXT} characters).`, [{ field, message: 'Invalid reason.' }])
}


function list(params: URLSearchParams, state: MockState, actor: MockActor): PageResponse<LabOrderSummaryResponse | PackingOrderResponse> {
  const codes = (params.get('statusCodes') ?? '').split(',').filter(Boolean)
  const keyword = (params.get('keyword') ?? '').trim().toLowerCase()
  const onHold = params.get('onHold')
  const [sortField, sortDir] = (params.get('sort') ?? 'dueDate,asc').split(',')
  const labView = actor.roles.includes('LAB_LEADER')
  const jobNumbers = (order: MockOrder) => state.jobs.filter(job => job.orderId === order.id).map(job => job.jobNumber)
  const rows = state.orders
    .filter(order => !codes.length || codes.includes(order.status))
    .filter(order => onHold === null || String(order.onHold) === onHold)
    .filter(order => !keyword || (labView ? [order.orderCode, order.customerName] : [order.orderCode, ...jobNumbers(order)])
      .some(value => value.toLowerCase().includes(keyword)))
    .sort((a, b) => {
      const value = (row: MockOrder) => sortField === 'cancelledAt' ? row.cancellation?.cancelledAt ?? '' : row.dueDate ?? ''
      return value(a).localeCompare(value(b)) * (sortDir === 'desc' ? -1 : 1)
    })
  return page(rows.map(order => labView ? summary(order) : packingRow(order, state)), params)
}

function jobNumberOpen(state: MockState, jobNumber: string) {
  return state.openJobs.includes(jobNumber) || state.jobs.some(job => job.jobNumber.toUpperCase() === jobNumber && !CLOSED_JOB.includes(job.status))
}

function validateRelease(order: MockOrder, body: SaveProductionSetupRequest, state: MockState, diaMax: number) {
  const errors: { field: string; message: string }[] = []
  const used = new Set<string>()
  const stageIds = new Set(STAGES.map(stage => stage.id))
  if (body.items?.length !== order.items.length) throw new MockApiError(400, 'SETUP_INCOMPLETE', 'Every lens pair needs a setup.')
  body.items.forEach((draft: ProductionSetupItemDraft, index) => {
    const item = order.items.find(candidate => candidate.itemId === draft.itemId)
    const field = (name: string) => `items[${index}].${name}`
    const job = draft.jobNumber?.trim().toUpperCase()
    if (!item) return errors.push({ field: field('itemId'), message: 'Unknown lens pair.' })
    if (!job) errors.push({ field: field('jobNumber'), message: 'JOB number is required.' })
    else if (used.has(job) || jobNumberOpen(state, job)) errors.push({ field: field('jobNumber'), message: `JOB ${draft.jobNumber.trim()} is already open.` })
    if (job) used.add(job)
    if (!suggestedBlanks(item.lensId).some(blank => blank.id === draft.blankId)) errors.push({ field: field('blankId'), message: 'Select a suggested coded blank.' })
    if (!draft.stageIds?.length || draft.stageIds.some(id => !stageIds.has(id))) errors.push({ field: field('stageIds'), message: 'Select a valid route.' })
    if (item.requestedBase !== null && draft.base !== null && draft.base !== item.requestedBase && !draft.baseChangeReason?.trim()) errors.push({ field: field('baseChangeReason'), message: 'Base change needs a reason.' })
    if (draft.diaSpecial && (!Number.isInteger(draft.dia) || (draft.dia ?? 0) < DIA_SPECIAL_MIN || (draft.dia ?? 0) > diaMax || !draft.diaReason?.trim())) errors.push({ field: field('dia'), message: `Special diameter must be ${DIA_SPECIAL_MIN}–${diaMax} with a reason.` })
  })
  if (errors.length) {
    const jobConflict = errors.some(error => error.field.endsWith('jobNumber') && error.message.includes('already open'))
    throw new MockApiError(jobConflict ? 409 : 400, jobConflict ? 'JOB_NUMBER_IN_USE' : 'VALIDATION_FAILED', errors[0].message, errors)
  }
}

/** One JOB per lens pair, on the first stage of its route. */
function createJobs(order: MockOrder, request: SaveProductionSetupRequest, state: MockState) {
  let nextId = Math.max(0, ...state.jobs.map(job => job.id)) + 1
  for (const draft of request.items) {
    const stageIds = [...STAGES].sort((a, b) => a.seqNo - b.seqNo).filter(stage => draft.stageIds.includes(stage.id)).map(stage => stage.id)
    state.jobs.push({
      id: nextId++, jobNumber: draft.jobNumber.trim().toUpperCase(), orderId: order.id, itemId: draft.itemId, stageIds, stageId: stageIds[0],
      status: 'NOT_STARTED', qcGate: null, ownerEmployeeId: null, ownerName: null, startedAt: null, finishedAt: null, arCoated: false, logs: [],
      blankId: draft.blankId, replacesJobId: null, reworkCount: 0, step: stepOnEntry(stageIds[0]),
    })
  }
}

function orderAction(method: string | undefined, path: string, body: unknown, state: MockState, actor: MockActor): unknown {
  const match = /^\/rx-orders\/(\d+)\/(production-setup|release|waiting-blank|cannot-produce|cancel|restore|ready-to-delivery)$/.exec(path)
  if (!match) return undefined
  if (method !== 'GET') requireRole(actor, match[2] === 'ready-to-delivery' ? 'WORKER' : 'LAB_LEADER')
  const order = state.orders.find(candidate => candidate.id === Number(match[1]))
  if (!order) throw new MockApiError(404, 'ORDER_NOT_FOUND', 'Order not found.')
  const action = `${method} ${match[2]}`
  const data = (body ?? {}) as Record<string, unknown>
  const inReview = () => {
    if (!REVIEW_STATUSES.includes(order.status) || order.onHold) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'The order is not in Lab review.')
    if (order.cannotProduce) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'The order is labelled Cannot produce and waits for CS.')
  }
  const setupEditable = () => {
    inReview()
    if (order.changeRequest?.state === 'PENDING') throw new MockApiError(409, 'SETUP_LOCKED', 'A change request is pending.')
  }

  switch (action) {
    case 'GET production-setup':
      return detail(order)
    case 'PUT production-setup': {
      setupEditable()
      const request = data as unknown as SaveProductionSetupRequest
      order.draft = { items: request.items ?? [], savedAt: new Date().toISOString(), savedBy: actor.name }
      // Saving after an accepted change counts as reviewing it again.
      if (order.changeRequest?.state === 'ACCEPTED') order.changeRequest = null
      return detail(order)
    }
    case 'POST release': {
      setupEditable()
      const request = data as unknown as SaveProductionSetupRequest
      // TODO(BE-V11): DIA_MAX is not a system_parameter key of DB V11 (gap B23).
      validateRelease(order, request, state, Number(seed.parameters.DIA_MAX ?? 70))
      order.draft = { items: request.items, savedAt: new Date().toISOString(), savedBy: actor.name }
      createJobs(order, request, state)
      Object.assign(order, { status: 'READY_FOR_PRODUCTION', expectedBlankDate: null, waitingBlankNote: null, changeRequest: null })
      return summary(order)
    }
    case 'POST waiting-blank': {
      inReview()
      const request = data as unknown as WaitingBlankRequest
      if (!/^\d{4}-\d{2}-\d{2}$/.test(request.expectedDate ?? '') || request.expectedDate < today()) {
        throw new MockApiError(400, 'VALIDATION_FAILED', 'Expected date is required and cannot be in the past.', [{ field: 'expectedDate', message: 'Invalid date.' }])
      }
      if ((request.note ?? '').length > MAX_TEXT) throw new MockApiError(400, 'VALIDATION_FAILED', `Note is limited to ${MAX_TEXT} characters.`)
      Object.assign(order, { status: 'WAITING_BLANK', expectedBlankDate: request.expectedDate, waitingBlankNote: request.note || null })
      return summary(order)
    }
    case 'POST cannot-produce': {
      inReview()
      const request = data as unknown as LabReasonRequest
      requireReason(request.reason)
      // Mirrors REASON_RULES.cannotProduce in labLeaderPolicy.ts (GBR-LL-20, GBR-LL-21).
      if (!request.reasonCategory) throw new MockApiError(400, 'VALIDATION_FAILED', 'Please select a standardized rejection reason category.', [{ field: 'reasonCategory', message: 'Required.' }])
      if (request.reason.trim().length < MIN_REASON) throw new MockApiError(400, 'VALIDATION_FAILED', `Technical explanation must be at least ${MIN_REASON} characters (currently ${request.reason.trim().length}).`, [{ field: 'reason', message: 'Too short.' }])
      order.cannotProduce = { reasonCategory: request.reasonCategory ?? null, reason: request.reason.trim(), reportedBy: actor.name, reportedAt: new Date().toISOString() }
      return summary(order)
    }
    case 'POST cancel': {
      if (!CANCELLABLE_STATUSES.includes(order.status)) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'This order cannot be cancelled in its current status.')
      const request = data as unknown as LabReasonRequest
      requireReason(request.reason)
      order.cancellation = { previousStatus: order.status, reasonCategory: request.reasonCategory ?? null, reason: request.reason.trim(), cancelledBy: actor.name, cancelledAt: new Date().toISOString() }
      order.status = 'CANCELLED'
      return summary(order)
    }
    case 'POST restore': {
      if (order.status !== 'CANCELLED' || !order.cancellation) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'Only a cancelled order can be restored.')
      const previous = order.cancellation.previousStatus
      order.status = RESTORE_TARGET[previous] ?? previous
      order.cancellation = null
      return summary(order)
    }
    case 'POST ready-to-delivery': {
      if (!jobProgress(order, state).canMarkReady) throw new MockApiError(409, 'ORDER_NOT_READY', 'The order must be In process with all active JOBs finished before Ready to delivery can be recorded.')
      order.status = 'READY_TO_DELIVERY'
      return packingRow(order, state)
    }
    default:
      return undefined
  }
}

// ---- JOBs (Worker) ------------------------------------------------------------------------------

function stageOf(id: number) {
  const stage = STAGES.find(candidate => candidate.id === id)
  if (!stage) throw new MockApiError(500, 'HTTP_ERROR', `Unknown stage ${id}.`)
  return stage
}

function jobResponse(job: MockJob, state: MockState): JobResponse {
  const order = state.orders.find(candidate => candidate.id === job.orderId)
  const item = order?.items.find(candidate => candidate.itemId === job.itemId)
  const eyes = item?.eyes.filter(eye => eye.quantity > 0) ?? []
  const { id, stageCode, stageName, seqNo } = stageOf(job.stageId)
  return {
    id: job.id, jobNumber: job.jobNumber, orderId: job.orderId, orderCode: order?.orderCode ?? '-', orderStatus: order?.status ?? 'CANCELLED',
    itemId: job.itemId, lensName: item?.lensName ?? '-', eyes: eyes.map(eye => eye.eye), lensCount: eyes.reduce((sum, eye) => sum + eye.quantity, 0),
    stage: { id, stageCode, stageName, seqNo }, step: job.step ?? null, status: job.status, qcGate: job.qcGate,
    owner: job.ownerEmployeeId === null ? null : { employeeId: job.ownerEmployeeId, name: job.ownerName ?? '' },
    startedAt: job.startedAt, finishedAt: job.finishedAt, arCoated: job.arCoated,
    hasPendingChangeRequest: order?.changeRequest?.state === 'PENDING', hasOpenDefect: state.defects.some(defect => defect.jobId === job.id && OPEN_DEFECT.includes(defect.status)),
  }
}

function listJobs(params: URLSearchParams, state: MockState): PageResponse<JobResponse> {
  const code = (params.get('code') ?? '').trim().toUpperCase()
  const ids = (params.get('ids') ?? '').split(',').filter(Boolean).map(Number)
  const codes = (params.get('statusCodes') ?? '').split(',').filter(Boolean)
  const orderId = params.get('orderId')
  const keyword = (params.get('keyword') ?? '').trim().toLowerCase()
  const rows = state.jobs
    .filter(job => !code || job.jobNumber.toUpperCase() === code)
    .filter(job => !orderId || String(job.orderId) === orderId)
    .filter(job => !keyword || [job.jobNumber, orderOf(state, job).orderCode].some(value => value.toLowerCase().includes(keyword)))
    .filter(job => !ids.length || ids.includes(job.id))
    .filter(job => !codes.length || codes.includes(job.status))
    // A reused ticket number resolves to its open JOB first.
    .sort((a, b) => Number(CLOSED_JOB.includes(a.status)) - Number(CLOSED_JOB.includes(b.status)) || b.id - a.id)
  return page(rows.map(job => jobResponse(job, state)), params)
}

function findJob(state: MockState, id: number) {
  const job = state.jobs.find(candidate => candidate.id === id)
  if (!job) throw new MockApiError(404, 'JOB_NOT_FOUND', 'JOB not found.')
  return job
}

function orderOf(state: MockState, job: MockJob) {
  const order = state.orders.find(candidate => candidate.id === job.orderId)
  if (!order) throw new MockApiError(404, 'ORDER_NOT_FOUND', 'Order not found.')
  return order
}

function startJob(state: MockState, job: MockJob, actor: MockActor, at: string) {
  const order = orderOf(state, job)
  if (order.status === 'CANCELLED') throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'JOB cannot be processed: the order is cancelled.')
  if (job.status !== 'NOT_STARTED') throw new MockApiError(409, 'JOB_STATE_CHANGED', `JOB ${job.jobNumber}: stage is already started or locked.`)
  if (order.changeRequest?.state === 'PENDING') throw new MockApiError(409, 'CHANGE_REQUEST_PENDING', 'This order has a pending change request. Production cannot start until CS decides.')
  if (stageOf(job.stageId).stageCode === 'AR_COAT' && job.arCoated) throw new MockApiError(409, 'AR_COATED_ONCE', 'This lens has already been AR-coated and cannot be coated again.')
  Object.assign(job, { status: 'IN_PROGRESS', ownerEmployeeId: actor.employeeId, ownerName: actor.name, startedAt: at, finishedAt: null })
  if (order.status === 'READY_FOR_PRODUCTION') order.status = 'IN_PROCESS'
}

/** Surface ends at QC1; printing (stage 5) ends at QC2; packing finishes the JOB (file 00 §3, workerPolicy QC2_SCAN_MODE). */
function completeJob(state: MockState, job: MockJob, actor: MockActor, okQty: number, ngQty: number, machine: string | null, note: string | null, at: string) {
  if (job.status !== 'IN_PROGRESS') throw new MockApiError(409, 'JOB_STATE_CHANGED', `JOB ${job.jobNumber}: active Start is required.`)
  if (job.ownerEmployeeId !== actor.employeeId) throw new MockApiError(403, 'JOB_OWNER_ONLY', `Only ${job.ownerName}, who started this stage, can complete it.`)
  const lensCount = jobResponse(job, state).lensCount
  if (![okQty, ngQty].every(value => Number.isInteger(value) && value >= 0) || okQty + ngQty !== lensCount) {
    throw new MockApiError(400, 'JOB_QTY_MISMATCH', `JOB ${job.jobNumber}: OK + NG must equal ${lensCount}.`)
  }
  if ((note ?? '').length > MAX_TEXT) throw new MockApiError(400, 'VALIDATION_FAILED', `Note is limited to ${MAX_TEXT} characters.`)
  job.logs.push({ stageId: job.stageId, employeeId: actor.employeeId ?? 0, startedAt: job.startedAt ?? at, finishedAt: at, okQty, ngQty, machine, note })
  const code = stageOf(job.stageId).stageCode
  if (code === 'AR_COAT') job.arCoated = true
  const nextId = job.stageIds[job.stageIds.indexOf(job.stageId) + 1]
  const next = nextId === undefined ? null : stageOf(nextId)
  Object.assign(job, { finishedAt: at, ownerEmployeeId: null, ownerName: null })
  if (code === 'SURFACE') Object.assign(job, { status: 'WAITING_QC', qcGate: 'QC1' })
  else if (code === 'PRINTING_PACKING' && job.step === 'PRINTING') Object.assign(job, { status: 'WAITING_QC', qcGate: 'QC2' })
  else if (!next) Object.assign(job, { status: 'FINISHED', qcGate: null })
  else moveTo(job, next.id)
}

function moveTo(job: MockJob, stageId: number) {
  Object.assign(job, { status: 'NOT_STARTED', qcGate: null, stageId, step: stepOnEntry(stageId), startedAt: null, finishedAt: null })
}

/** UC-QC-01: QC1 Pass → next stage of the route; QC2 Pass → packing step of stage 5. */
function qcPass(job: MockJob, actor: MockActor) {
  requireRole(actor, 'QC')
  if (job.status !== 'WAITING_QC') throw new MockApiError(409, 'JOB_STATE_CHANGED', `JOB ${job.jobNumber} is not waiting for QC.`)
  if (job.qcGate === 'QC2') {
    Object.assign(job, { status: 'NOT_STARTED', qcGate: null, step: 'PACKING', startedAt: null, finishedAt: null })
    return
  }
  const nextId = job.stageIds[job.stageIds.indexOf(job.stageId) + 1]
  if (nextId === undefined) Object.assign(job, { status: 'FINISHED', qcGate: null })
  else moveTo(job, nextId)
}

function batchJobs(state: MockState, ids: unknown): MockJob[] {
  if (!Array.isArray(ids) || !ids.length || new Set(ids).size !== ids.length) throw new MockApiError(400, 'BATCH_NOT_ALLOWED', 'Select at least one JOB, each only once.')
  const jobs = ids.map(id => findJob(state, Number(id)))
  const stageId = jobs[0].stageId
  if (!BATCH_STAGE_CODES.includes(stageOf(stageId).stageCode) || jobs.some(job => job.stageId !== stageId)) {
    throw new MockApiError(400, 'BATCH_NOT_ALLOWED', 'The selected JOBs cannot be started together.')
  }
  return jobs
}

function jobAction(method: string | undefined, path: string, body: unknown, state: MockState, actor: MockActor): unknown {
  const data = (body ?? {}) as Record<string, unknown>
  const at = new Date().toISOString()
  if (method === 'POST' && (path === '/jobs/batch-start' || path === '/jobs/batch-complete')) {
    requireRole(actor, 'WORKER')
    if (path === '/jobs/batch-start') {
      const jobs = batchJobs(state, (data as unknown as BatchStartRequest).jobIds)
      jobs.forEach(job => startJob(state, job, actor, at))
      return jobs.map(job => jobResponse(job, state))
    }
    const request = data as unknown as BatchCompleteRequest
    const jobs = batchJobs(state, request.items?.map(item => item.jobId))
    jobs.forEach((job, index) => completeJob(state, job, actor, request.items[index].okQty, request.items[index].ngQty, request.machine ?? null, request.note ?? null, at))
    return jobs.map(job => jobResponse(job, state))
  }

  const match = /^\/jobs\/(\d+)\/(start|complete|qc-pass|defect-reports)$/.exec(path)
  if (method !== 'POST' || !match) return undefined
  const job = findJob(state, Number(match[1]))
  switch (match[2]) {
    case 'start':
      requireRole(actor, 'WORKER')
      startJob(state, job, actor, at)
      return jobResponse(job, state)
    case 'qc-pass':
      qcPass(job, actor)
      return jobResponse(job, state)
    case 'complete': {
      requireRole(actor, 'WORKER')
      const request = data as unknown as CompleteJobRequest
      completeJob(state, job, actor, request.okQty, request.ngQty, request.machine ?? null, request.note ?? null, at)
      return jobResponse(job, state)
    }
    default: {
      requireRole(actor, 'WORKER', 'QC')
      const request = data as unknown as DefectReportRequest
      const description = String(request.description ?? '')
      if (!description.trim() || description.length > MAX_TEXT || !request.defectCodeId || !request.responsibleEmployeeId || !['R', 'L', 'BOTH'].includes(request.eye)) {
        throw new MockApiError(400, 'VALIDATION_FAILED', 'Eye, description, defect code and responsible worker are required.')
      }
      if (state.defects.some(defect => defect.jobId === job.id && OPEN_DEFECT.includes(defect.status))) throw new MockApiError(409, 'DEFECT_ALREADY_OPEN', 'An open defect report already exists.')
      // QC fails a JOB only at its gate (UC-QC-02); the report is confirmed at once and the JOB is locked for the Lab Leader.
      const byQc = actor.roles.includes('QC')
      if (byQc && job.status !== 'WAITING_QC') throw new MockApiError(409, 'JOB_STATE_CHANGED', 'QC records a FAIL only at QC1 / QC2.')
      if (!byQc && !REPORTABLE_JOB.includes(job.status)) throw new MockApiError(409, 'JOB_STATE_CHANGED', 'A defect cannot be reported for this JOB now.')
      if (byQc && (!request.qcRecommendation || !request.originStageId)) {
        throw new MockApiError(400, 'VALIDATION_FAILED', 'Please specify the origin stage, responsible worker and a recommendation.', [{ field: 'originStageId', message: 'Required.' }])
      }
      if ((request.measurements ?? '').length > MAX_TEXT) throw new MockApiError(400, 'VALIDATION_FAILED', `Measurements are limited to ${MAX_TEXT} characters.`)
      const defect: MockDefect = {
        eye: request.eye, defectCodeId: request.defectCodeId, originStageId: request.originStageId ?? null, responsibleEmployeeId: request.responsibleEmployeeId,
        description: description.trim(), id: Math.max(0, ...state.defects.map(item => item.id)) + 1, jobId: job.id,
        status: byQc ? 'AWAITING_LAB_DECISION' : 'WAITING_QC_CONFIRMATION', source: byQc ? 'QC' : 'WORKER', checkpoint: byQc ? job.qcGate ?? 'QC1' : null,
        failLevel: byQc ? (job.qcGate === 'QC2' ? 'FAIL_2' : 'FAIL_1') : null, qcRecommendation: byQc ? request.qcRecommendation ?? null : null,
        measurements: request.measurements?.trim() || null, photoCount: Number((data as { photoCount?: number }).photoCount ?? 0), reportedBy: actor.name, reportedAt: at,
        confirmedBy: byQc ? actor.name : null, confirmedAt: byQc ? at : null, decision: null,
        resumeStatus: job.status === 'IN_PROGRESS' ? 'NOT_STARTED' : job.status, dismissal: null,
      }
      state.defects.push(defect)
      Object.assign(job, { status: byQc ? 'FAIL' : 'STOPPED', ownerEmployeeId: null, ownerName: null })
      const response: DefectReportResponse = { id: defect.id, jobId: job.id, status: defect.status, reportedBy: defect.reportedBy, reportedAt: defect.reportedAt }
      return response
    }
  }
}

// ---- Stage log (fast-finish flag) and defect decisions (Lab Leader) ---------------------------------

const accountName = (employeeId: number | null) => database.accounts.find(account => account.employeeId === employeeId)?.fullName ?? '-'
const stageRef = (id: number) => { const { stageCode, stageName } = stageOf(id); return { id, stageCode, stageName } }
const minutesBetween = (from: string, to: string) => Math.round((new Date(to).getTime() - new Date(from).getTime()) / 60_000)

/** Server rule (file 00 §3, DN A11): a stage finished in less than half of its standard time is flagged. */
function listProcessLogs(params: URLSearchParams, state: MockState): PageResponse<ProcessLogResponse> {
  const fastOnly = params.get('fastOnly') === 'true'
  const jobId = params.get('jobId')
  const employeeId = params.get('employeeId')
  const from = params.get('from')
  const to = params.get('to')
  const day = (iso: string) => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date(iso))
  const rows = state.jobs.flatMap(job => job.logs.map((entry, index): ProcessLogResponse => {
    const stage = stageOf(entry.stageId)
    const durationMinutes = minutesBetween(entry.startedAt, entry.finishedAt)
    const standardMinutes = stage.standardMinutes ?? null
    return {
      id: job.id * 1000 + index, jobId: job.id, jobNumber: job.jobNumber, orderCode: orderOf(state, job).orderCode,
      stage: { id: stage.id, stageCode: stage.stageCode, stageName: stage.stageName, seqNo: stage.seqNo },
      worker: { employeeId: entry.employeeId, name: accountName(entry.employeeId) }, startedAt: entry.startedAt, finishedAt: entry.finishedAt,
      durationMinutes, standardMinutes, machine: entry.machine ?? null, okQty: entry.okQty, ngQty: entry.ngQty,
      fastFlag: standardMinutes !== null && durationMinutes < standardMinutes / 2,
    }
  }))
    .filter(row => !fastOnly || row.fastFlag)
    .filter(row => !jobId || String(row.jobId) === jobId)
    .filter(row => !employeeId || String(row.worker.employeeId) === employeeId)
    .filter(row => (!from || day(row.finishedAt) >= from) && (!to || day(row.finishedAt) <= to))
    .sort((a, b) => b.finishedAt.localeCompare(a.finishedAt))
  return page(rows, params)
}

function defectResponse(defect: MockDefect, state: MockState): DefectReportDetailResponse {
  const job = findJob(state, defect.jobId)
  const order = orderOf(state, job)
  const item = order.items.find(candidate => candidate.itemId === job.itemId)
  const code = database.quality.defectCodes.find(candidate => candidate.id === defect.defectCodeId)
  const blankCode = (id: number | null) => seed.blanks.find(blank => blank.id === id)?.blankCode ?? null
  const decision = defect.decision
  return {
    id: defect.id, status: defect.status, source: defect.source, checkpoint: defect.checkpoint, failLevel: defect.failLevel, qcRecommendation: defect.qcRecommendation,
    orderId: order.id, orderCode: order.orderCode, priority: order.priority, itemId: job.itemId, lensId: item?.lensId ?? 0,
    lensName: item?.lensName ?? '-', coatingName: item?.coatingName ?? '-',
    prescription: (item?.eyes ?? []).map(({ eye, sph, cyl, axis, add }) => ({ eye, sph, cyl, axis, add })),
    skipArCoat: coatingSkipsAr(item?.coatingName ?? ''),
    jobId: job.id, jobNumber: job.jobNumber, jobStage: stageRef(job.stageId), routeStageIds: job.stageIds, blankCode: blankCode(job.blankId),
    arCoated: job.arCoated, reworkCount: job.reworkCount, eye: defect.eye,
    defectCode: code ?? { id: defect.defectCodeId, code: '-', name: '-', defectGroupCode: 'G8', isActive: false },
    originStage: defect.originStageId ? stageRef(defect.originStageId) : null,
    responsible: defect.responsibleEmployeeId ? { employeeId: defect.responsibleEmployeeId, name: accountName(defect.responsibleEmployeeId) } : null,
    description: defect.description, measurements: defect.measurements ?? null, photoCount: defect.photoCount, dismissal: defect.dismissal ?? null, reportedBy: defect.reportedBy, reportedAt: defect.reportedAt,
    confirmedBy: defect.confirmedBy, confirmedAt: defect.confirmedAt,
    decision: decision && {
      decision: decision.decision, reworkStage: decision.reworkStageId ? stageRef(decision.reworkStageId) : null, newJobNumber: decision.newJobNumber,
      newBlankCode: decision.newBlankCode, reason: decision.reason, decidedBy: decision.decidedBy, decidedAt: decision.decidedAt,
    },
  }
}

function listDefects(params: URLSearchParams, state: MockState): PageResponse<DefectReportDetailResponse> {
  const codes = (params.get('statusCodes') ?? '').split(',').filter(Boolean)
  const decision = params.get('decision')
  const jobId = params.get('jobId')
  const keyword = (params.get('keyword') ?? '').trim().toLowerCase()
  const [, sortDir] = (params.get('sort') ?? 'reportedAt,desc').split(',')
  const rows = state.defects.map(defect => defectResponse(defect, state))
    .filter(row => !codes.length || codes.includes(row.status))
    .filter(row => !decision || row.decision?.decision === decision)
    .filter(row => !jobId || String(row.jobId) === jobId)
    .filter(row => !keyword || [row.orderCode, row.jobNumber, row.defectCode.code].some(value => value.toLowerCase().includes(keyword)))
    .sort((a, b) => {
      const value = (row: DefectReportDetailResponse) => row.decision?.decidedAt ?? row.reportedAt
      return value(a).localeCompare(value(b)) * (sortDir === 'asc' ? 1 : -1)
    })
  return page(rows, params)
}

/** UC-LL-05/08: only a confirmed defect (JOB in FAIL) can be decided, and only once. */
function decideDefect(id: number, body: unknown, state: MockState, actor: MockActor): DefectReportDetailResponse {
  requireRole(actor, 'LAB_LEADER')
  const defect = state.defects.find(candidate => candidate.id === id)
  if (!defect) throw new MockApiError(404, 'NOT_FOUND', 'The record does not exist or you do not have access to it.')
  const job = findJob(state, defect.jobId)
  if (defect.status !== 'AWAITING_LAB_DECISION' || job.status !== 'FAIL') {
    throw new MockApiError(409, 'DEFECT_STATE_CHANGED', `Item ${job.jobNumber} is in status ${job.status}. Only FAIL 1 / FAIL 2 items can be transitioned.`)
  }
  const order = orderOf(state, job)
  if (order.status === 'CANCELLED') throw new MockApiError(409, 'ORDER_STATE_CHANGED', `Order ${order.orderCode} has been cancelled.`)
  const request = (body ?? {}) as DispositionRequest
  const reason = (request.reason ?? '').trim() || null
  if ((reason ?? '').length > MAX_TEXT) throw new MockApiError(400, 'VALIDATION_FAILED', `Reason is limited to ${MAX_TEXT} characters.`, [{ field: 'reason', message: 'Too long.' }])
  const at = new Date().toISOString()
  const record = { decision: request.decision, reworkStageId: null as number | null, newJobNumber: null as string | null, newBlankCode: null as string | null, reason, decidedBy: actor.name, decidedAt: at }

  switch (request.decision) {
    case 'REWORK': {
      if (job.arCoated) throw new MockApiError(409, 'AR_COATED_ONCE', 'This lens has already been AR-coated and cannot be corrected again. Choose a new blank or reject.')
      const stage = request.reworkStageId ? STAGES.find(candidate => candidate.id === request.reworkStageId) : undefined
      if (!stage || !REWORK_STAGE_CODES.includes(stage.stageCode) || !job.stageIds.includes(stage.id)) {
        throw new MockApiError(400, 'VALIDATION_FAILED', 'Select Surface or Hard Coat on the route of this JOB.', [{ field: 'reworkStageId', message: 'Invalid stage.' }])
      }
      moveTo(job, stage.id)
      job.reworkCount += 1
      record.reworkStageId = stage.id
      break
    }
    case 'REMAKE': {
      const lensId = order.items.find(item => item.itemId === job.itemId)?.lensId ?? 0
      const blank = suggestedBlanks(lensId).find(candidate => candidate.id === request.blankId)
      if (!blank) throw new MockApiError(400, 'VALIDATION_FAILED', 'Select a suggested coded blank.', [{ field: 'blankId', message: 'Invalid blank.' }])
      const stageIds = [...STAGES].sort((a, b) => a.seqNo - b.seqNo).filter(stage => request.stageIds?.includes(stage.id)).map(stage => stage.id)
      if (!stageIds.length) throw new MockApiError(400, 'VALIDATION_FAILED', 'Select a valid route.', [{ field: 'stageIds', message: 'Invalid route.' }])
      const jobNumber = (request.jobNumber?.trim() || job.jobNumber).toUpperCase()
      // The old attempt closes first, so its number may be reused for the new one.
      job.status = 'REPLACED'
      job.qcGate = null
      state.openJobs = state.openJobs.filter(number => number !== job.jobNumber.toUpperCase())
      if (jobNumberOpen(state, jobNumber)) throw new MockApiError(409, 'JOB_NUMBER_IN_USE', `JOB ${jobNumber} is already open.`, [{ field: 'jobNumber', message: 'In use.' }])
      state.jobs.push({
        id: Math.max(0, ...state.jobs.map(candidate => candidate.id)) + 1, jobNumber, orderId: job.orderId, itemId: job.itemId, stageIds, stageId: stageIds[0],
        status: 'NOT_STARTED', qcGate: null, ownerEmployeeId: null, ownerName: null, startedAt: null, finishedAt: null, arCoated: false, logs: [],
        blankId: blank.id, replacesJobId: job.id, reworkCount: 0, step: stepOnEntry(stageIds[0]),
      })
      Object.assign(record, { newJobNumber: jobNumber, newBlankCode: blank.blankCode })
      break
    }
    case 'REJECTED':
      if (!reason || reason.length < MIN_REASON) {
        throw new MockApiError(400, 'VALIDATION_FAILED', `Technical explanation must be at least ${MIN_REASON} characters (currently ${reason?.length ?? 0}).`, [{ field: 'reason', message: 'Too short.' }])
      }
      Object.assign(job, { status: 'REJECTED', qcGate: null })
      break
    default:
      throw new MockApiError(400, 'VALIDATION_FAILED', 'Select a decision.', [{ field: 'decision', message: 'Required.' }])
  }
  defect.status = 'DECIDED'
  defect.decision = record
  return defectResponse(defect, state)
}

/** UC-LL-11: aggregates completed stage logs and confirmed defect reports in [from, to] (factory time). */
function workerStatistics(params: URLSearchParams, state: MockState): WorkerStatisticsResponse {
  const from = params.get('from') ?? ''
  const to = params.get('to') ?? ''
  if (!from || !to || from > to) throw new MockApiError(400, 'VALIDATION_FAILED', 'The starting date cannot be later than the ending date.')
  const day = (iso: string) => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date(iso))
  const inRange = (iso: string) => day(iso) >= from && day(iso) <= to
  const logs = state.jobs.flatMap(job => job.logs).filter(log => inRange(log.finishedAt))
  const defects = state.defects.filter(defect => ['AWAITING_LAB_DECISION', 'DECIDED'].includes(defect.status) && inRange(defect.reportedAt))
  const lensMinutes = (items: typeof logs) => {
    const lenses = items.reduce((sum, log) => sum + log.okQty + log.ngQty, 0)
    return lenses ? items.reduce((sum, log) => sum + minutesBetween(log.startedAt, log.finishedAt), 0) / lenses : null
  }
  const isFast = (log: (typeof logs)[number]) => {
    const standard = stageOf(log.stageId).standardMinutes
    return standard !== null && standard !== undefined && minutesBetween(log.startedAt, log.finishedAt) < standard / 2
  }
  const workers = database.accounts.filter(account => account.roles.includes('WORKER') && account.employeeId !== null).map(account => {
    const own = logs.filter(log => log.employeeId === account.employeeId)
    const output = own.reduce((sum, log) => sum + log.okQty + log.ngQty, 0)
    const attributedDefects = defects.filter(defect => defect.responsibleEmployeeId === account.employeeId).length
    return {
      employeeId: account.employeeId as number, employeeCode: account.employeeCode ?? '', name: account.fullName, output,
      okQty: own.reduce((sum, log) => sum + log.okQty, 0), ngQty: own.reduce((sum, log) => sum + log.ngQty, 0), attributedDefects,
      defectRate: output ? attributedDefects / output : null, avgMinutesPerLens: lensMinutes(own), fastFlagCount: own.filter(isFast).length,
    }
  })
  return {
    from, to, totalOutput: logs.reduce((sum, log) => sum + log.okQty + log.ngQty, 0), totalNg: logs.reduce((sum, log) => sum + log.ngQty, 0),
    totalAttributedDefects: defects.length, avgMinutesPerLens: lensMinutes(logs),
    stages: [...STAGES].sort((a, b) => a.seqNo - b.seqNo).map(stage => {
      const own = logs.filter(log => log.stageId === stage.id)
      return { stage: { id: stage.id, stageCode: stage.stageCode, stageName: stage.stageName, seqNo: stage.seqNo }, output: own.reduce((sum, log) => sum + log.okQty + log.ngQty, 0), ngQty: own.reduce((sum, log) => sum + log.ngQty, 0) }
    }),
    workers,
  }
}

// ---- Warranty: order and JOB data for mockWarranty.ts ------------------------------------------

/**
 * Code of a chargeable warranty order (the server's job): dealer / branch / source parts of the original order, current
 * YYMM, Seq of 3 digits shared by the whole factory in the month (back to 001 on the first day, A4).
 */
function nextOrderCode(state: MockState, original: string): string {
  const day = today()
  const period = `${day.slice(2, 4)}${day.slice(5, 7)}`
  const seq = Math.max(0, ...state.orders.map(order => parseOrderCode(order.orderCode)).filter(parts => parts?.period === period && !parts.warranty).map(parts => parts?.seq ?? 0))
  const source = parseOrderCode(original)
  return [source?.dealer ?? 'IPOMS', ...(source?.middle ?? []), period, String(seq + 1).padStart(3, '0')].join('-')
}

function warrantyHost(state: MockState): WarrantyHost {
  const itemOf = (order: MockOrder, itemId: number) => order.items.find(candidate => candidate.itemId === itemId)
  return {
    jobInfo(jobId) {
      const job = findJob(state, jobId)
      const order = orderOf(state, job)
      const item = itemOf(order, job.itemId)
      return {
        orderId: order.id, orderCode: order.orderCode, itemId: job.itemId, jobNumber: job.jobNumber,
        lensId: item?.lensId ?? 0, lensName: item?.lensName ?? '-', coatingName: item?.coatingName ?? '-', skipArCoat: coatingSkipsAr(item?.coatingName ?? ''),
        prescription: (item?.eyes ?? []).map(({ eye, sph, cyl, axis, add, quantity }) => ({ eye, sph, cyl, axis, add, quantity })),
        unitPrice: (item as { unitPrice?: number } | undefined)?.unitPrice ?? 0,
      }
    },
    order(orderId) {
      const order = state.orders.find(candidate => candidate.id === orderId)
      if (!order) return undefined
      const firstJob = (itemId: number) => state.jobs.filter(job => job.orderId === order.id && job.itemId === itemId).sort((a, b) => a.id - b.id)[0]
      return {
        id: order.id, orderCode: order.orderCode, status: order.status, dealerName: order.dealerName, branchName: order.branchName,
        items: order.items.map(item => ({ itemId: item.itemId, itemLabel: `${item.lensName} · ${item.coatingName}`,
          eyes: item.eyes.filter(eye => eye.quantity > 0).map(eye => eye.eye), jobNumber: firstJob(item.itemId)?.jobNumber ?? null })),
      }
    },
    inScope(orderId, actor) {
      const order = state.orders.find(candidate => candidate.id === orderId)
      return !!order && inDealerScope(order, actor)
    },
    deliveredAt(orderId) {
      return state.deliveries[orderId] ?? null
    },
    jobOfItem(orderId, itemId) {
      return state.jobs.filter(job => job.orderId === orderId && job.itemId === itemId).sort((a, b) => a.id - b.id)[0]?.id
    },
    release(jobId: number, mode: ProductionMode, jobNumber: string, blankId: number | undefined, total: number) {
      if (jobNumberOpen(state, jobNumber)) throw new MockApiError(409, 'JOB_NUMBER_IN_USE', `JOB ${jobNumber} is already open.`, [{ field: 'lenswareJob', message: 'In use.' }])
      const original = findJob(state, jobId)
      const order = orderOf(state, original)
      const item = itemOf(order, original.itemId)
      if (blankId !== undefined && !suggestedBlanks(item?.lensId ?? 0).some(blank => blank.id === blankId)) {
        throw new MockApiError(400, 'VALIDATION_FAILED', 'Select a suggested coded blank.', [{ field: 'blankId', message: 'Invalid blank.' }])
      }
      let target = order
      if (mode === 'REUSE_ORIGINAL') {
        order.status = 'WARRANTY_IN_PROGRESS'
      } else {
        // "-BH": free warranty order at price 0; chargeable: normal order code. Only this lens pair (file 00 §5).
        target = structuredClone({ ...order, id: Math.max(...state.orders.map(candidate => candidate.id)) + 1,
          orderCode: mode === 'NEW_BH_ORDER' ? `${order.orderCode}${WARRANTY_ORDER_SUFFIX}` : nextOrderCode(state, order.orderCode),
          status: 'READY_FOR_PRODUCTION' as const, items: item ? [item] : [], draft: null, changeRequest: null, cannotProduce: null, cancellation: null,
          // "-BH" is free (0); a chargeable order costs the final price of the request (standard per eye × eyes, or the
          // approved preferential price), given by the warranty mock.
          deliveredDate: null, paymentTermDays: null, total: mode === 'NEW_BH_ORDER' ? 0 : total, onHold: false,
          expectedBlankDate: null, waitingBlankNote: null })
        state.orders.push(target)
      }
      // Route suggested from the coating; the request body carries no route.
      const stageIds = [...STAGES].sort((a, b) => a.seqNo - b.seqNo)
        .filter(stage => !(stage.stageCode === 'AR_COAT' && coatingSkipsAr(item?.coatingName ?? ''))).map(stage => stage.id)
      state.jobs.push({
        id: Math.max(0, ...state.jobs.map(candidate => candidate.id)) + 1, jobNumber, orderId: target.id, itemId: original.itemId, stageIds, stageId: stageIds[0],
        status: 'NOT_STARTED', qcGate: null, ownerEmployeeId: null, ownerName: null, startedAt: null, finishedAt: null, arCoated: false, logs: [],
        blankId: blankId ?? original.blankId, replacesJobId: original.id, reworkCount: 0, step: stepOnEntry(stageIds[0]),
      })
      return target.orderCode
    },
  }
}

/** UC-LL-07 / UC-QC-03: JOB with prescription, blank, route and links to the attempt it replaces / was replaced by. */
function jobDetail(job: MockJob, state: MockState): JobDetailResponse {
  const order = orderOf(state, job)
  const item = order.items.find(candidate => candidate.itemId === job.itemId)
  const link = (other: MockJob | undefined) => other ? { id: other.id, jobNumber: other.jobNumber } : null
  return {
    ...jobResponse(job, state), coatingName: item?.coatingName ?? '-', skipArCoat: coatingSkipsAr(item?.coatingName ?? ''),
    refractiveIndex: item?.refractiveIndex ?? '-',
    prescription: (item?.eyes ?? []).map(({ eye, sph, cyl, axis, add, quantity }) => ({ eye, sph, cyl, axis, add, quantity })),
    blankCode: seed.blanks.find(blank => blank.id === job.blankId)?.blankCode ?? null, routeStageIds: job.stageIds,
    replacesJob: link(state.jobs.find(other => other.id === job.replacesJobId)), replacedBy: link(state.jobs.find(other => other.replacesJobId === job.id)),
    reworkCount: job.reworkCount,
  }
}

function openSelfCheck(state: MockState, id: number, actor: MockActor) {
  requireRole(actor, 'QC')
  const defect = state.defects.find(candidate => candidate.id === id)
  if (!defect) throw new MockApiError(404, 'NOT_FOUND', 'The record does not exist or you do not have access to it.')
  const job = findJob(state, defect.jobId)
  if (defect.status !== 'WAITING_QC_CONFIRMATION' || job.status !== 'STOPPED') throw new MockApiError(409, 'DEFECT_STATE_CHANGED', 'This report is no longer waiting for QC.')
  return { defect, job }
}

/** UC-QC-02 for a worker self-check: QC confirms (and may correct) the report; the JOB is locked as FAIL for the Lab Leader. */
function confirmDefect(id: number, body: unknown, state: MockState, actor: MockActor): DefectReportDetailResponse {
  const { defect, job } = openSelfCheck(state, id, actor)
  const request = (body ?? {}) as ConfirmDefectRequest
  if (!request.originStageId || !request.responsibleEmployeeId) {
    throw new MockApiError(400, 'VALIDATION_FAILED', 'Please specify the origin stage and responsible worker.', [{ field: 'originStageId', message: 'Required.' }])
  }
  if (!request.qcRecommendation || !request.defectCodeId || !['R', 'L', 'BOTH'].includes(request.eye) || !request.description?.trim()) {
    throw new MockApiError(400, 'VALIDATION_FAILED', 'Defect code, eye, description and recommendation are required.')
  }
  const at = new Date().toISOString()
  const failLevel = stageOf(job.stageId).seqNo <= FAIL_1_LAST_STAGE_SEQ ? 'FAIL_1' : 'FAIL_2'
  Object.assign(defect, {
    eye: request.eye, defectCodeId: request.defectCodeId, originStageId: request.originStageId, responsibleEmployeeId: request.responsibleEmployeeId,
    description: request.description.trim(), qcRecommendation: request.qcRecommendation, measurements: request.measurements?.trim() || null,
    status: 'AWAITING_LAB_DECISION', failLevel, confirmedBy: actor.name, confirmedAt: at,
  })
  job.status = 'FAIL'
  return defectResponse(defect, state)
}

/** QC finds no defect (qcPolicy QC_CAN_DISMISS_SELF_CHECK): the report closes and the JOB returns to where it was. */
function dismissDefect(id: number, body: unknown, state: MockState, actor: MockActor): DefectReportDetailResponse {
  const { defect, job } = openSelfCheck(state, id, actor)
  const reason = String((body as DismissDefectRequest | undefined)?.reason ?? '').trim()
  requireReason(reason)
  defect.status = 'DISMISSED'
  defect.dismissal = { reason, dismissedBy: actor.name, dismissedAt: new Date().toISOString() }
  job.status = defect.resumeStatus ?? 'NOT_STARTED'
  return defectResponse(defect, state)
}

/** Defect reports per defect code id: a used code keeps its code and group (UC-SA-16, GBR-SA-08). */
export function mockDefectCodeUsage(): Record<number, number> {
  const usage: Record<number, number> = {}
  for (const defect of read().defects) usage[defect.defectCodeId] = (usage[defect.defectCodeId] ?? 0) + 1
  return usage
}

/** Returns the response data, or undefined when the request is not a production endpoint. */
export function mockProduction(method: string | undefined, path: string, params: URLSearchParams, body: unknown, actor: MockActor): unknown {
  if (method === 'GET' && path === '/catalog/production-stages') return STAGES
  if (method === 'GET' && path === '/catalog/reason-categories') return REASON_CATEGORIES[params.get('group') ?? ''] ?? []
  if (method === 'GET' && path === '/blanks') return suggestedBlanks(Number(params.get('lensId')))
  // system_parameter (DB V11): seed values of constants/systemParams.ts + mock-only keys (DIA_MAX).
  const parameters = Object.fromEntries([...systemParamRows(), ...Object.entries(seed.parameters).map(([key, value]) => ({ key, value }))].map(row => [row.key, row.value]))
  if (method === 'GET' && path === '/system-parameters') return Object.entries(parameters).map(([key, value]) => ({ key, value }))
  const parameter = /^\/system-parameters\/([\w-]+)$/.exec(path)
  if (method === 'GET' && parameter) {
    const value = parameters[parameter[1]]
    if (value === undefined) throw new MockApiError(404, 'NOT_FOUND', 'Parameter not found.')
    return { key: parameter[1], value }
  }

  const state = read()
  if (method === 'GET' && path === '/jobs') return listJobs(params, state)
  const jobPath = /^\/jobs\/(\d+)$/.exec(path)
  if (method === 'GET' && jobPath) return jobDetail(findJob(state, Number(jobPath[1])), state)
  if (method === 'GET' && path === '/reports/worker-statistics') { requireRole(actor, 'LAB_LEADER', 'DIRECTOR'); return workerStatistics(params, state) }
  if (method === 'GET' && path === '/process-logs') { requireRole(actor, 'LAB_LEADER', 'QC'); return listProcessLogs(params, state) }
  if (method === 'GET' && path === '/defect-reports') { requireRole(actor, 'LAB_LEADER', 'QC'); return listDefects(params, state) }
  // Lab and packing screens filter by statusCodes; the general order list does not.
  // Factory roles always get the production view, never the commercial one with price and dealer.
  const factory = actor.roles.some(role => FACTORY_ROLES.includes(role))
  const csResult = csOrderAction(method, path, params, body, actor, state)
  if (csResult !== undefined) return csResult
  if (method === 'GET' && path === '/rx-orders') return factory ? list(params, state, actor) : listOrders(params, state, actor)
  const detail = /^\/rx-orders\/(\d+)$/.exec(path)
  if (method === 'GET' && detail) {
    if (factory) throw new MockApiError(403, 'FORBIDDEN', 'This action is not available for the current role.')
    const order = state.orders.find(item => item.id === Number(detail[1]))
    // Out-of-scope orders answer 404 like a missing one, so ids of other dealers are not disclosed.
    if (!order || !inDealerScope(order, actor)) throw new MockApiError(404, 'ORDER_NOT_FOUND', 'Order not found.')
    return orderDetail(order, actor, state.deliveries[order.id], state)
  }
  const change = /^\/rx-orders\/(\d+)\/change-requests$/.exec(path)
  if (method === 'POST' && change) {
    if (factory) throw new MockApiError(403, 'FORBIDDEN', 'This action is not available for the current role.')
    const order = state.orders.find(item => item.id === Number(change[1]))
    if (!order || !inDealerScope(order, actor)) throw new MockApiError(404, 'ORDER_NOT_FOUND', 'Order not found.')
    const created = createChangeRequest(orderDetail(order, actor, undefined, state), body as OrderChangeRequest, actor)
    // "Còn yêu cầu đang chờ thì không được Start sản xuất" (file 00 §2): the Lab setup and the stations see the pending flag.
    order.changeRequest = { state: 'PENDING', changedFields: created.changedFields.map(change => ({ itemId: order.items[Number(change.field.split('.')[1]) - 1]?.itemId ?? null, field: change.field })) }
    write(state)
    return created
  }

  // Work on a copy so a failed action (e.g. one JOB of a batch) leaves nothing half changed.
  const draft = structuredClone(state)
  const warranty = mockWarranty(method, path, params, body, draft, warrantyHost(draft), actor)
  if (warranty !== undefined) {
    if (method !== 'GET') write(draft)
    return warranty
  }
  const defectAction = /^\/defect-reports\/(\d+)\/(disposition|confirm|dismiss)$/.exec(path)
  const defectHandlers = { disposition: decideDefect, confirm: confirmDefect, dismiss: dismissDefect }
  const result = defectAction && method === 'POST' ? defectHandlers[defectAction[2] as keyof typeof defectHandlers](Number(defectAction[1]), body, draft, actor)
    : path.startsWith('/jobs') ? jobAction(method, path, body, draft, actor) : orderAction(method, path, body, draft, actor)
  if (result !== undefined && method !== 'GET') write(draft)
  return result
}
