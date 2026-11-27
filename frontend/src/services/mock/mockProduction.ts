import database from '@/data/mock-data.json'
import { WARRANTY_ORDER_SUFFIX, parseOrderCode } from '@/constants/orderCode'
import type { PageResponse } from '@/types/api'
import type {
  BatchCompleteRequest,
  BatchStartRequest,
  BlankSuggestionResponse,
  CancellationResponse,
  EyeSide,
  JobDetailResponse,
  JobResponse,
  JobDisplayStatus as JobStatus,
  LabOrderStatus,
  LabOrderSummaryResponse,
  LabReasonRequest,
  LensStatus,
  PackingOrderResponse,
  ProcessLogResponse,
  ProductionSetupItemDraft,
  ProductionSetupResponse,
  ProductionStageResponse,
  QcGate,
  SaveProductionSetupRequest,
  WaitingBlankRequest,
} from '@/types/production'
import type {
  DefectReportDetailResponse, DefectReportRequest, DefectReportResponse, DispositionRequest, QcInspectionRequest,
  QcInspectionResponse,
} from '@/types/quality'
import { DEFECT_SEED, JOB_PATCHES, LOG_SEED, STANDARD_MINUTES, type MockDefect, type MockJobLog } from './mockDefectSeed'
import type {
  CreateDeliveryRequest, CreateRecallRequest, DeliveryFailRequest, DeliverySuccessRequest, ItemDeliveryState, LensCatalogItem, OrderDeliveryResponse,
  OrderHistoryEntry, OrderItemProgress, OrderStatus, RecallDecisionRequest, RejectOrderRequest, RxOrderResponse, RxOrderSummaryResponse,
} from '@/types/order'
import { createRecallRequest, decideRecallRequest, pendingRecallOf, recallOrderIdOf, recallRequestsOf } from './mockRecall'
import {
  CARRIER_MAX, CS_REASON_MAX, DISPATCH_STATUSES, SENDABLE_ITEM_STATES, ORDER_EXPORT_MAX_ROWS, RECALL_ALLOWED_STATUSES, TRACKING_CODE_MAX,
} from '@/constants/orderRules'
import type { WorkerStatisticsResponse } from '@/types/report'
import type { ProductionMode } from '@/types/warranty'
import { MockApiError, page, requireRole, type MockActor } from './mockShared'
import { mockCloseOrderRequests, mockDealerById, mockDealerPaymentTerm, mockSalesDealerIds, type DebtOrderSource } from './mockDealerFinance'
import { DELIVERED_STATUSES, nextDeliveredDate } from '@/constants/creditRules'
import { addFactoryDays, factoryDate, factoryDateTime, factoryToday, factoryYearMonth, parseFactoryDateTime } from '@/constants/dateRules'
import { systemParamRows } from '@/constants/systemParams'
import { ensureWarrantyTicket, initialWarrantyState, mockWarranty, type WarrantyHost, type WarrantyState } from './mockWarranty'
import { returnOrder, rxHasOrder, rxOrderRows, rxReserveOrder, rxRestoreAsReturned, rxTakeForReceive } from './mockRxOrder'
import { DELIVERED_ORDER_SEED } from './mockWarrantySeed'
import { COATING_SEED } from './mockAdminSeed'
import {
  OPTIONAL_STAGE_CODE, REQUIRED_STAGE_CODES, suggestArCoat, BATCH_STAGE_CODES, CANCELLABLE_STATUSES, DIA_SPECIAL_MIN, FAIL_1_LAST_STAGE_SEQ, RESTORE_TARGET,
  REWORK_STAGE_CODES, jobStatusesOf, TECHNICAL_REASON_MIN_LENGTH as MIN_REASON, qcGateAfterStage, WAITING_LENS_OF_GATE, PASS_LENS_OF_GATE, FAIL_LENS_OF_GATE,
  passedQc1, passedQc2,
} from '@/constants/productionRules'

/**
 * Production endpoints (Lab Leader + Worker) for `npm run dev:mock`. Simulates the server rules so the screens can be
 * tried end to end; the backend remains the source of truth. State lives in localStorage and is rebuilt from the seed when
 * SEED_VERSION differs (bump it whenever data/mock-data.json, a *Seed.ts file or the state shape changes).
 */
const KEY = 'ipoms.mock.production'
const SEED_VERSION = '29'
const MAX_TEXT = 255
/** defect_report.description VARCHAR(500). */
const DEFECT_DESCRIPTION_MAX = 500
const REVIEW_STATUSES: readonly LabOrderStatus[] = ['RECEIVED', 'WAITING_BLANK']
const CLOSED_JOB: readonly JobStatus[] = ['FINISHED', 'REPLACED', 'CANCELLED']
const INACTIVE_JOB: readonly JobStatus[] = ['REPLACED', 'CANCELLED']
/** A worker reports a defect while the JOB is on a stage; at QC1 / QC2 QC records it. */
const REPORTABLE_JOB: readonly JobStatus[] = ['NOT_STARTED', 'IN_PROGRESS']
/** Sample master data for GET /catalog/reason-categories (GBR-LL-20); ids like the BE (reason_category.id). */
const REASON_CATEGORIES: Record<string, { id: number; code: string; name: string }[]> = {
  CANNOT_PRODUCE: [
    { id: 1, code: 'CNC_CAPACITY', name: 'Vượt năng lực máy CNC' }, { id: 2, code: 'BASE_INCOMPATIBLE', name: 'Base không phù hợp độ' },
    { id: 3, code: 'CENTER_PUNCTURE', name: 'Nguy cơ thủng tâm' }, { id: 4, code: 'NO_COMPATIBLE_BLANK', name: 'Không có phôi phù hợp' }, { id: 5, code: 'OTHER', name: 'Khác' },
  ],
  CANCEL: [
    { id: 6, code: 'OVER_CAPACITY', name: 'Quá tải công suất' }, { id: 7, code: 'MACHINE_BREAKDOWN', name: 'Hỏng máy' },
    { id: 8, code: 'OUT_OF_BLANKS', name: 'Hết phôi' }, { id: 9, code: 'OTHER', name: 'Khác' },
  ],
}
/** POST cannot-produce body of the BE (CannotProduceRequest: reasonCategoryId, explanation) → the screen's code + reason. */
const cannotProduceRequest = (data: Record<string, unknown>): LabReasonRequest => ({
  reasonCategory: REASON_CATEGORIES.CANNOT_PRODUCE.find(row => row.id === Number(data.reasonCategoryId))?.code ?? (data.reasonCategory as string | null) ?? null,
  reason: String(data.explanation ?? data.reason ?? ''),
})
/** POST /jobs/batch-complete body of the BE: items[{jobId}] (jobIds[] still read for older callers). */
const batchCompleteIds = (data: Record<string, unknown>): number[] =>
  ((data.items as { jobId: number }[] | undefined)?.map(item => item.jobId)) ?? (data as unknown as BatchCompleteRequest).jobIds ?? []
const OPEN_DEFECT = ['AWAITING_LAB_DECISION']
/** coating.has_ar_coat of the coating master data (mockAdminSeed); unknown names count as coated with AR. */
const coatingHasAr = (coatingName: string) => COATING_SEED.find(coating => coating.name.toLowerCase() === coatingName.trim().toLowerCase())?.hasArCoat ?? true
/** Fake LW codes of the sample lenses of the production seed (their ids are not in the order-form catalog). */
const SAMPLE_LW_CODE: Record<number, string> = { 1: 'FP7UBC', 2: 'CO6UWW', 3: 'BR6UAC', 4: 'FP4UAC', 5: 'BF6UHC' }
/** lens_product.lw_code (DB V11 16/11), read through order_item.lens_product_id; the mock catalog keeps it as nameLw. */
const lwCodeOf = (lensId: number) => (database.catalog.lenses as { id: number; nameLw?: string }[]).find(lens => lens.id === lensId)?.nameLw || SAMPLE_LW_CODE[lensId] || null
const sortedStages = () => [...STAGES].sort((a, b) => a.seqNo - b.seqNo)
/** Suggested stages of an order (GBR-LL-10): 1, 2, 3, 5 always, 4 when a line's coating has AR. */
const suggestedStageIds = (items: readonly { coatingName: string }[]) => {
  const withAr = suggestArCoat(items.map(item => ({ hasArCoat: coatingHasAr(item.coatingName) })))
  return sortedStages().filter(stage => REQUIRED_STAGE_CODES.includes(stage.stageCode) || (withAr && stage.stageCode === OPTIONAL_STAGE_CODE)).map(stage => stage.id)
}

/** dealerName / branchName exist only for the commercial order list; factory responses never carry them. */
type MockOrder = Omit<ProductionSetupResponse, 'orderId' | 'recall'> & {
  id: number; dealerName: string; branchName: string | null; isUrgent: boolean; onHold: boolean; cancellation: CancellationResponse | null
  /** rx_order_stage: stages of the order set at release; every JOB of the order (and its remakes) copies them. */
  stageIds?: number[]
  /** Commercial total frozen at submission (VAT included, after discount, file 00 §6); set by initialState. */
  total?: number
  /** First time the order was recorded On Delivering; null = not delivered. paymentTermDays: dealer term frozen then. */
  deliveredDate?: string | null; paymentTermDays?: number | null
  /** Orders received from the RX form (UC-CS-01): dealer / branch ids, dates and the full commercial content of the form. */
  dealerId?: number; branchId?: number | null; createdAt?: string; submittedAt?: string | null; source?: RxOrderResponse
  /** UC-CS-12 and the status history shown to CS (UC-CS-10). */
  rejection?: { reason: string; note: string | null; by: string; at: string } | null
  history?: OrderHistoryEntry[]
  /** UC-CS-02 approved recall of a seeded order (no form content to send back): Returned for Clarification with the reason. */
  returnReason?: string | null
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
  /** coating_batch.batch_code of the last batch this JOB was started in (stage 3 / 4). */
  batchCode?: string | null
  id: number; jobNumber: string; orderId: number; itemId: number; stageIds: number[]; stageId: number; status: JobStatus; qcGate: QcGate | null
  ownerEmployeeId: number | null; ownerName: string | null; startedAt: string | null; finishedAt: string | null; arCoated: boolean; logs: JobLog[]
  /** Blank used by this production attempt; replacesJobId links a new-blank attempt to the old JOB (GBR-LL-18). */
  blankId: number | null; replacesJobId: number | null; reworkCount: number
  /** job_lens (DB V11): one lens per eye of the item with its own lens_status; the QC gates G2–G5 read them. */
  lenses: MockLens[]
  /** Set by a Rework decision until the lenses pass the next QC gate: the stage executions meanwhile are is_rework rows. */
  reworking?: boolean
  /** qc_inspection rows of the JOB's lenses (QC1 / QC2, never overwritten). */
  inspections?: QcInspectionResponse[]
}
interface MockLens { eye: EyeSide; status: LensStatus }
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
    if (JOB_PATCHES[job.id]) Object.assign(job, JOB_PATCHES[job.id], { ownerEmployeeId: null, ownerName: null })
    job.lenses = seedLenses(job, state)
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
    return { ...source, id, orderCode, status: status as unknown as LabOrderStatus, onHold: false, cannotProduce: null, draft: null,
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

/** job_lens rows of a new JOB: one per eye of the item, IN_PRODUCTION. */
function freshLenses(order: MockOrder, itemId: number): MockLens[] {
  const eyes = order.items.find(item => item.itemId === itemId)?.eyes.filter(eye => eye.quantity > 0) ?? []
  return eyes.map(eye => ({ eye: eye.eye, status: 'IN_PRODUCTION' }))
}

const DELIVERY_ORDER_STATUSES: readonly string[] = ['ON_DELIVERING', 'SUCCESS_DELIVERY', 'FAIL_DELIVERY', 'WARRANTY_IN_PROGRESS']
/** Lens statuses of a seeded JOB, read from its station status, stage and open defect report (5 stages, gates G2–G5). */
function seedLenses(job: MockJob, state: MockState): MockLens[] {
  const order = state.orders.find(candidate => candidate.id === job.orderId)
  const lenses = order ? freshLenses(order, job.itemId) : []
  const passedQc1Stage = stageOf(job.stageId).seqNo > FAIL_1_LAST_STAGE_SEQ
  const gate = job.qcGate ?? 'QC1'
  const failed = state.defects.find(defect => defect.jobId === job.id && defect.status === 'AWAITING_LAB_DECISION')
  const status = (eye: EyeSide): LensStatus => {
    switch (job.status) {
      case 'FINISHED':
        if (order?.status === 'READY_TO_DELIVERY') return 'READY_TO_DELIVERY'
        return DELIVERY_ORDER_STATUSES.includes(order?.status ?? '') ? 'DELIVERED' : 'PASS_2'
      case 'REPLACED': return 'REMADE'
      case 'CANCELLED': return 'CANCELLED'
      case 'WAITING_QC': return WAITING_LENS_OF_GATE[gate]
      case 'FAIL': return failed && (failed.eye === 'BOTH' || failed.eye === eye) ? FAIL_LENS_OF_GATE[gate] : PASS_LENS_OF_GATE[gate]
      // A JOB on stage 5 has passed QC2 (G5).
      default: return stageOf(job.stageId).stageCode === 'PRINTING_PACKING' ? 'PASS_2' : passedQc1Stage ? 'PASS_1' : 'IN_PRODUCTION'
    }
  }
  return lenses.map(lens => ({ ...lens, status: status(lens.eye) }))
}

/** Order in which one lens status stands for the whole JOB (JobResponse.lensStatus): problems first, then the least advanced. */
const LENS_PRIORITY: readonly LensStatus[] = ['CANCELLED', 'REMADE', 'FAIL_1', 'FAIL_2', 'WAITING_QC1', 'WAITING_QC2', 'REWORK',
  'IN_PRODUCTION', 'PASS_1', 'PASS_2', 'READY_TO_DELIVERY', 'DELIVERED']
const jobLensStatus = (job: MockJob): LensStatus | undefined => LENS_PRIORITY.find(status => job.lenses.some(lens => lens.status === status))
const setLenses = (job: MockJob, status: LensStatus, eyes?: (eye: EyeSide) => boolean) =>
  job.lenses.forEach(lens => { if (!eyes || eyes(lens.eye)) lens.status = status })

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

/** G5 (UC-WK-05): Ready to delivery once every lens of the order's active JOBs passed QC2. */
function jobProgress(order: MockOrder, state: MockState) {
  const active = state.jobs.filter(job => job.orderId === order.id && !INACTIVE_JOB.includes(job.status))
  const finished = active.filter(job => job.status === 'FINISHED' && passedQc2(job.lenses.map(lens => lens.status))).length
  return { jobCount: active.length, finishedJobCount: finished, canMarkReady: order.status === 'IN_PROCESS' && active.length > 0 && finished === active.length }
}

function summary(order: MockOrder): LabOrderSummaryResponse {
  return {
    id: order.id, orderCode: order.orderCode, status: order.status,
    customerName: order.customerName, isUrgent: order.isUrgent, dueDate: order.dueDate, itemCount: order.items.length, onHold: order.onHold,
    expectedBlankDate: order.expectedBlankDate, waitingBlankNote: order.waitingBlankNote, cannotProduce: order.cannotProduce,
    recallStatus: pendingRecallOf(order.id)?.status ?? null, cancellation: order.cancellation,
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
  const at = factoryDateTime()
  Object.assign(request.preferential, { approval: approved ? 'APPROVED' : 'REJECTED', approvedBy: by, approvedAt: at })
  request.history.push({ action: approved ? 'priceApproved' : 'priceRejected', detail: null, by, at })
  write(state)
  return true
}

/** Review Credit Request: a seeded order held for credit (onHold). Seeded orders have no discount hold. */
export function productionCreditOrderInfo(orderId: number) {
  const order = read().orders.find(item => item.id === orderId)
  return order ? {
    status: order.status as OrderStatus, holdCredit: order.onHold, holdDiscount: false, branchName: order.branchName,
    submittedAt: `${addFactoryDays(order.dueDate ?? factoryToday(), -5 - (order.id % 3))}T09:00:00`, pairCount: order.items.length,
  } : null
}
/** Credit request approved: the seeded order is no longer held for credit. */
export function productionReleaseCreditHold(orderId: number): boolean {
  const state = read()
  const order = state.orders.find(item => item.id === orderId)
  if (!order) return false
  order.onHold = false
  write(state)
  return true
}
/** Credit request rejected: the seeded order goes back to its entrant as Returned (GBR-AC-08; V15 merged Rejected into Returned). */
export function productionRejectOrder(orderId: number): boolean {
  const state = read()
  const order = state.orders.find(item => item.id === orderId)
  if (!order) return false
  Object.assign(order, { status: 'RETURNED' as unknown as LabOrderStatus, onHold: false })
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
  const created = order.createdAt ?? `${addFactoryDays(order.dueDate ?? factoryToday(), -5 - (order.id % 3))}T09:00:00`
  const cs = actor.roles.includes('CS')
  const delivery = state ? shipmentsOf(state, order.id) : []
  const dealer = mockDealerById(dealerIdOf(order))
  const retailTotal = retailOf(order)
  return {
    id: order.id, orderCode: order.orderCode, status: order.status as RxOrderSummaryResponse['status'],
    createdAt: created, submittedAt: created,
    dealerId: dealerIdOf(order), dealerCode: dealer?.dealerCode ?? '', dealerName: order.dealerName,
    branchId: branchIdOf(order), branchName: order.branchName, customerName: order.customerName,
    lensNames: order.items.map(item => item.lensName), retailTotal,
    // GBR-CM-25 / UC-CS-09: dealer accounts get the retail total only; CS gets no price at all (retailTotal kept for the type, FE hides it).
    total: actor.roles.includes('DEALER') || cs ? null : order.total ?? retailTotal,
    salesName: dealer?.salesName ?? null, holdDiscount: false, holdCredit: order.onHold, deliveredDate: order.deliveredDate ?? null,
    dueDate: order.dueDate, itemCount: order.items.length, recallStatus: pendingRecallOf(order.id)?.status ?? null, cannotProduce: order.cannotProduce,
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
    closeReason: order.cancellation?.reason ?? (order as { closeReason?: string | null }).closeReason ?? null,
    cannotProduce: order.cannotProduce, expectedBlankDate: order.expectedBlankDate, waitingBlankNote: order.waitingBlankNote, rejection: order.rejection ?? null,
    history: order.history ?? [], itemProgress: state ? itemProgress(state, order) : [],
    warrantyTicketId: state?.tickets.find(ticket => ticket.orderId === order.id && !ticket.deleted)?.id ?? null,
    deliveries: state && shipmentsOf(state, order.id).length ? shipmentsOf(state, order.id).map(shipmentResponse) : deliveriesOf(order, deliveredAt),
  }
  // A received form order keeps the content of the form; status, holds and the factory data come from here.
  if (order.source) {
    return { ...order.source, ...extra, status: row.status, holdCredit: false, holdDiscount: false, deliveredDate: row.deliveredDate, recallRequests: recallRequestsOf(order.id), returnReason: order.returnReason ?? null,
      ...(cs || actor.roles.includes('DEALER') ? { total: null, discountPercent: null, discountAmount: null } : {}) }
  }
  return { ...extra,
    id: row.id, orderCode: row.orderCode, status: row.status, dealerId: row.dealerId, dealerCode: row.dealerCode, dealerName: row.dealerName,
    // Tax code from the dealer master data (GBR-CM-11), as the real OrderResponse; the seed has no store staff name.
    dealerTaxCode: dealer?.codeTax ?? null, taxCode: dealer?.codeTax ?? undefined, branchId: row.branchId, branchName: row.branchName, salesName: row.salesName, customerName: order.customerName,
    storeStaffName: '', isUrgent: order.isUrgent, expectedDate: order.dueDate, note: order.note ?? '',
    items: order.items.map(item => ({
      id: item.itemId, lensId: item.lensId, lensName: item.lensName, unitPrice: (item as { unitPrice?: number }).unitPrice ?? LENS_PRICE,
      // LW code per line (decision 14/11): CS / factory accounts only.
      ...(actor.roles.includes('DEALER') || actor.roles.includes('BRANCH') ? {} : { lwCode: lwCodeOf(item.lensId) }),
      frame: null, tint: null,
      eyes: item.eyes.map(eye => ({
        side: eye.eye, sph: eye.sph, cyl: eye.cyl, axis: eye.axis, addPower: eye.add, pdFar: eye.pd, pdNear: null, decentration: null,
        base: eye.base, dia: null, prism: null, prismBase: null, quantity: eye.quantity,
      })),
    })),
    additionalServices: [], photoNames: [], retailTotal: row.retailTotal,
    discountPercent: actor.roles.includes('DEALER') ? null : dealer?.discountPercent ?? null, discountAmount: null, total: row.total,
    createdAt: row.createdAt, submittedAt: row.submittedAt, holdDiscount: row.holdDiscount, holdCredit: row.holdCredit, deliveredDate: row.deliveredDate, warningCodes: [],
    deliveries: extra.deliveries, returnReason: order.returnReason ?? null, recallRequests: recallRequestsOf(order.id),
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
/** Pairs that can still be sent (UC-CS-08): order Ready to delivery / On delivering / Fail delivery, item never sent or failed (DR-13: whole pairs). */
function unsentItems(state: MockState, order: MockOrder) {
  if (!DISPATCH_STATUSES.includes(order.status as OrderStatus)) return []
  return order.items.filter(item => (SENDABLE_ITEM_STATES as readonly string[]).includes(itemDeliveryState(state, order.id, item.itemId)))
}
function itemProgress(state: MockState, order: MockOrder): OrderItemProgress[] {
  const ready = DISPATCH_STATUSES.includes(order.status as OrderStatus)
  return order.items.map(item => ({
    itemId: item.itemId,
    jobs: state.jobs.filter(job => job.orderId === order.id && job.itemId === item.itemId && !INACTIVE_JOB.includes(job.status))
      .map(job => ({ jobNumber: job.jobNumber, stageName: stageOf(job.stageId)?.stageName ?? null, status: job.status })),
    deliveryState: itemDeliveryState(state, order.id, item.itemId),
    readyToSend: ready && (SENDABLE_ITEM_STATES as readonly string[]).includes(itemDeliveryState(state, order.id, item.itemId)),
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
  return {
    id: form.id, orderCode: form.orderCode ?? String(form.id), status: 'RECEIVED', dealerName: form.dealerName, branchName: form.branchName,
    dealerId: form.dealerId, branchId: form.branchId, createdAt: form.createdAt, submittedAt: form.submittedAt, source: form,
    customerName: form.customerName, dueDate: form.expectedDate, note: form.note || null, isUrgent: !!form.isUrgent,
    onHold: false, expectedBlankDate: null, waitingBlankNote: null, cannotProduce: null, cancellation: null, draft: null, total: form.total ?? form.retailTotal,
    deliveredDate: null, paymentTermDays: null, history: [],
    items: form.items.map(item => {
      const lens = catalogLenses().find(entry => entry.id === item.lensId)
      const frame = item.frame
      return {
        itemId: item.id, unitPrice: item.unitPrice, lensId: item.lensId, lensName: item.lensName, lensType: lens?.lensTypeName ?? '', lensDesign: lens?.designName ?? '',
        refractiveIndex: lens?.refractiveIndexLabel ?? lens?.refractiveIndex.toFixed(2) ?? '', coatingName: lens?.coatingName ?? '', ultraThin: false,
        frameSize: frame?.a && frame.b ? { a: frame.a, b: frame.b, dbl: frame.c ?? 0 } : null,
        requestedBase: item.eyes.find(eye => eye.base !== null)?.base ?? null,
        eyes: item.eyes.filter(eye => eye.quantity > 0).map(eye => ({ eye: eye.side, sph: eye.sph, cyl: eye.cyl, axis: eye.axis, add: eye.addPower, pd: eye.pdFar, base: eye.base, quantity: eye.quantity,
          pdFar: eye.pdFar, pdNear: eye.pdNear, decentration: eye.decentration, dia: eye.dia, prism: eye.prism,
          prismBaseIn: eye.prismBaseIn, prismBaseOut: eye.prismBaseOut, prismBaseUp: eye.prismBaseUp, prismBaseDown: eye.prismBaseDown,
          fittingHeight: (eye.side === 'R' ? frame?.fhR : frame?.fhL) ?? null })),
        // The rest of the line as entered on the form (UC-LL-02 shows every specification).
        corridorMm: (item as { corridor?: string }).corridor || null, mirrorColor: form.mirrorColor || null,
        tintType: item.tint?.type ?? null, tintColor: item.tint?.color || null, tintDensity: item.tint?.density ?? null,
        frameType: frame?.frameType ?? null, frameShape: frame?.lensShape ?? null, frameD: frame?.d ?? null,
        bvd: frame?.bvd ?? null, pantoscopicTilt: frame?.pantoscopicTilt ?? null, zTilt: frame?.zTilt ?? null, note: null,
        services: (form.additionalServices ?? []).map(({ additionalServiceId, serviceCode, serviceName }) => ({ additionalServiceId, serviceCode, serviceName })),
      } as unknown as MockOrder['items'][number]
    }),
  }
}


const PROOF_FILE = /\.(jpe?g|png|webp)$/i
function exportFile(rows: RxOrderSummaryResponse[], actor: MockActor): Blob {
  const sales = actor.roles.includes('SALES')
  const date = (value: string | null | undefined) => (value ? value.slice(0, 10).split('-').reverse().join('/') : '')
  const cell = (value: unknown) => `"${String(value ?? '').replaceAll('"', '""')}"`
  const header = ['Mã đơn', 'Đại lý', 'Chi nhánh', 'Ngày đặt', 'Ngày hẹn trả', 'Tròng kính', 'Số cặp', 'Trạng thái', 'Nhãn', ...(sales ? ['Tổng đơn'] : [])]
  const lines = rows.map(row => [row.orderCode, row.dealerName, row.branchName, date(row.createdAt), date(row.dueDate), row.lensNames.join(', '), row.itemCount ?? row.lensNames.length,
    row.status, [row.recallStatus === 'PENDING' ? 'RECALL_REQUESTED' : '', row.cannotProduce ? 'CANNOT_PRODUCE' : ''].filter(Boolean).join(' '), ...(sales ? [row.total ?? ''] : [])].map(cell).join(','))
  // PENDING(BE): the real file is IPOMS_Orders_YYYYMMDD_HHmm.xlsx (GBR-CS-04); the mock writes the same columns as CSV.
  return new Blob(['\uFEFF' + [header.map(cell).join(','), ...lines].join('\r\n')], { type: 'text/csv;charset=utf-8' })
}

/** Returns the response, or undefined when the request is not a CS order action. */
function csOrderAction(method: string | undefined, path: string, params: URLSearchParams, body: unknown, actor: MockActor, state: MockState): unknown {
  if (method === 'GET' && path === '/rx-orders/export') {
    requireRole(actor, 'CS', 'SALES')
    const all = new URLSearchParams(params); all.set('page', '0'); all.set('size', String(ORDER_EXPORT_MAX_ROWS + 1))
    const rows = listOrders(all, state, actor).content
    if (!rows.length) throw new MockApiError(422, 'EXPORT_NO_DATA', 'There is no data to export for the selected filters.')
    if (rows.length > ORDER_EXPORT_MAX_ROWS) throw new MockApiError(422, 'EXPORT_LIMIT_EXCEEDED', `The export is limited to ${ORDER_EXPORT_MAX_ROWS} rows. Please narrow the filters.`)
    return exportFile(rows, actor)
  }
  const action = /^\/rx-orders\/(\d+)\/(receive|reject|deliveries)$/.exec(path)
  // BE 20d264d: POST /rx-orders/recall-requests/{requestId}/decide { approved, note } (note required when declining).
  const decide = /^\/rx-orders\/recall-requests\/(\d+)\/decide$/.exec(path)
  const decideOrderId = decide ? recallOrderIdOf(Number(decide[1])) : null
  if (decide && decideOrderId === null) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The recall request does not exist.')
  const decision = decide
    ? [path, String(decideOrderId), decide[1], (body as { approved?: boolean } | undefined)?.approved ? 'approve' : 'decline'] as const
    : /^\/rx-orders\/(\d+)\/recall-requests\/(\d+)\/(approve|decline)$/.exec(path)
  const result = /^\/deliveries\/(\d+)\/(success|fail)$/.exec(path)
  if (method !== 'POST' || (!action && !decision && !result)) return undefined
  requireRole(actor, 'CS')
  const now = new Date().toISOString()

  if (decision) {
    const id = Number(decision[1]); const approved = decision[3] === 'approve'
    const order = state.orders.find(item => item.id === id)
    const formRow = order ? undefined : rxOrderRows(actor).find(row => row.id === id)
    if (!order && !formRow) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
    const status = (order?.status ?? formRow?.status) as OrderStatus
    // GBR-DE-01 / MSG-DE-02: production has started meanwhile → the recall can only be declined.
    if (approved && !RECALL_ALLOWED_STATUSES.includes(status)) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'The order is already in process and can no longer be recalled.')
    if (!approved && !(body as RecallDecisionRequest | undefined)?.note?.trim()) throw new MockApiError(400, 'VALIDATION_FAILED', 'A decline reason is required.')
    const request = decideRecallRequest(id, Number(decision[2]), approved, (body as RecallDecisionRequest | undefined)?.note, actor.name)
    if (approved) {
      if (!order) returnOrder(id, request.reason, actor.name, 'RECALL_ACCEPTED')
      else if (order.source) {
        // A form order received by CS goes back to the RX form store, where the entrant corrects and resubmits it (UC-DE-13).
        rxRestoreAsReturned({ ...order.source, status: order.status as OrderStatus }, request.reason, actor.name)
        state.orders = state.orders.filter(item => item.id !== id)
      } else {
        // PENDING(mock): a seeded order has no form content to edit; it stays here as Returned for Clarification.
        Object.assign(order, { status: 'RETURNED', returnReason: request.reason })
        logStatus(order, 'RETURNED', actor.name, `RECALL_APPROVED: ${request.reason}`)
        mockCloseOrderRequests(order.id, 'RETURNED')
      }
      write(state)
    } else if (order) { logStatus(order, order.status as OrderStatus, actor.name, `RECALL_DECLINED: ${request.decisionNote}`); write(state) }
    return request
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
      // BE 3abe8a3: body { closeReason } (required), answer without content; the order goes back to its entrant as Returned.
      const request = (body ?? {}) as RejectOrderRequest
      const closeReason = csText(request.closeReason, 'closeReason', true) as string
      let reason: string
      if (order.status === 'RECEIVED' && order.cannotProduce) reason = order.cannotProduce.reason
      else if (order.status === 'WAITING_BLANK') reason = closeReason
      else throw stateChanged(order.status)
      const note = reason === closeReason ? null : closeReason
      Object.assign(order, { status: 'RETURNED', rejection: { reason, note, by: actor.name, at: now } })
      logStatus(order, 'RETURNED', actor.name, note ? `${reason} · ${note}` : reason)
      write(state)
      mockCloseOrderRequests(order.id, 'RETURNED')
      return null
    }
    // deliveries: Record On Delivering (UC-CS-08)
    const request = (body ?? {}) as CreateDeliveryRequest
    if (!DISPATCH_STATUSES.includes(order.status as OrderStatus)) throw stateChanged(order.status)
    const unsent = unsentItems(state, order).map(item => item.itemId)
    // Mock lines are one pair each: the pair count is always 1 (the backend checks 1..remaining).
    const itemIds = [...new Set((request.items ?? []).map(item => Number(item.orderItemId)))]
    if (!itemIds.length) throw new MockApiError(400, 'VALIDATION_FAILED', 'Select at least one pair.', [{ field: 'itemIds', message: 'MSG-CM-02' }])
    if (itemIds.some(itemId => !unsent.includes(itemId))) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'A selected pair has already been sent. The screen has been refreshed.')
    // UC-CS-08 (SRS 23/11): shipper only.
    if (request.method !== 'SHIPPER') throw new MockApiError(400, 'VALIDATION_FAILED', 'Select the delivery method.', [{ field: 'method', message: 'MSG-CM-02' }])
    const salesName: string | null = null
    const carrier = csText(request.carrier, 'carrier', false, CARRIER_MAX)
    const trackingCode = csText(request.trackingCode, 'trackingCode', false, TRACKING_CODE_MAX)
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
  // UC-CS-03 precondition: the order is On delivering (the backend answers 409 otherwise).
  if ((order.status as string) !== 'ON_DELIVERING') throw stateChanged(order.status)
  if (result![2] === 'fail') {
    const reason = csText((body as DeliveryFailRequest | undefined)?.reason, 'reason', true) as string
    Object.assign(shipment, { status: 'FAILED', failReason: reason, recordedBy: actor.name })
    settleDeliveredOrder(state, order, actor.name, reason, null)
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
  settleDeliveredOrder(state, order, actor.name, shipment.code, deliveredAt)
  write(state)
  return shipmentResponse(shipment)
}

/**
 * Same rule as the backend (UC-CS-03, DR-13) after each delivery result: every pair delivered → Success delivery (the
 * warranty ticket starts from this date, GBR-CS-01); another delivery still on the way → stays On delivering; otherwise
 * pairs of a failed delivery are left → Fail delivery.
 */
function settleDeliveredOrder(state: MockState, order: MockOrder, actorName: string, reason: string, deliveredAt: string | null) {
  let target: 'SUCCESS_DELIVERY' | 'ON_DELIVERING' | 'FAIL_DELIVERY'
  if (order.items.every(item => itemDeliveryState(state, order.id, item.itemId) === 'DELIVERED')) target = 'SUCCESS_DELIVERY'
  else if (shipmentsOf(state, order.id).some(item => item.status === 'ON_DELIVERING')) target = 'ON_DELIVERING'
  else target = 'FAIL_DELIVERY'
  if ((order.status as string) === target) return
  order.status = target as LabOrderStatus
  logStatus(order, target, actorName, reason)
  if (target === 'SUCCESS_DELIVERY' && deliveredAt) ensureWarrantyTicket(state, warrantyHost(state), order.id, deliveredAt)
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
    // delivery.shipment_no SH-YYMM-Seq (DB V11 CHECK); the mock numbers by order id within the month of the order.
    deliveryCode: `SH-${factoryYearMonth(order.dueDate ?? new Date())}-${String(order.id).padStart(3, '0')}`, method: 'SHIPPER', carrier: 'Giao Hàng Nhanh', trackingCode: `GHN${String(order.id).padStart(8, '0')}`, status,
    // The recorded delivery date (warranty ticket) when there is one, otherwise the due date of the seed.
    deliveredAt: status === 'ON_DELIVERING' ? null : deliveredAt ?? `${order.dueDate}T15:30:00`,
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
  const day = (iso: string) => factoryDate(iso)
  const cs = actor.roles.includes('CS')
  const recallOnly = params.get('recallPending') === 'true'
  const rows = [...rxOrderRows(actor).map(row => (cs ? { ...row, total: null } : row)), ...state.orders.filter(order => inDealerScope(order, actor)).map(order => orderRow(order, actor, state))]
    // GBR-CM-20: orders still held for credit / discount never reach CS.
    .filter(row => !cs || (!row.holdCredit && !row.holdDiscount))
    .filter(row => !recallOnly || row.recallStatus === 'PENDING')
    .filter(row => !statuses.length || statuses.includes(row.status))
    .filter(row => !dealerId || String(row.dealerId) === dealerId)
    .filter(row => !branchId || String(row.branchId) === branchId)
    // BE 2175770: the order date is submittedAt.
    .filter(row => { const date = row.submittedAt ?? row.createdAt ?? ''; return (!from || day(date) >= from) && (!to || day(date) <= to) })
    .filter(row => !keyword || [row.orderCode ?? '', row.customerName ?? ''].some(value => value.toLowerCase().includes(keyword)))
    .sort((a, b) => (b.submittedAt ?? b.createdAt ?? '').localeCompare(a.submittedAt ?? a.createdAt ?? '') || (b.orderCode ?? '').localeCompare(a.orderCode ?? ''))
  return page(rows, params)
}

/** Factory roles other than the Lab Leader get the order without dealer or customer data. */
function packingRow(order: MockOrder, state: MockState): PackingOrderResponse {
  // G5: lenses of the active JOBs that are not ready yet (QC2 or stage 5 still open), shown on the packing screen.
  const pendingLenses = state.jobs.filter(job => job.orderId === order.id && !INACTIVE_JOB.includes(job.status))
    .flatMap(job => job.lenses.filter(lens => job.status !== 'FINISHED' || !['PASS_2', 'READY_TO_DELIVERY', 'DELIVERED'].includes(lens.status))
      .map(lens => ({ jobNumber: job.jobNumber, eye: lens.eye, lensStatus: lens.status })))
  return { id: order.id, orderCode: order.orderCode, status: order.status, isUrgent: order.isUrgent, dueDate: order.dueDate, ...jobProgress(order, state), pendingLenses }
}

/** Sample M_comp (D) by refractive index; the real values come from the technical limit table (GBR-CM-02). */
const TECHNICAL_LIMIT: Record<string, number> = { '1.50': 6, '1.56': 8, '1.60': 9, '1.67': 10, '1.74': 11 }

function detail(order: MockOrder): ProductionSetupResponse {
  const { id, dealerName: _dealer, branchName: _branch, isUrgent: _isUrgent, onHold: _onHold, cancellation: _cancellation, ...rest } = order
  return { orderId: id, ...rest, recall: pendingRecallOf(id), items: rest.items.map(item => ({ ...item, lwCode: lwCodeOf(item.lensId), hasArCoat: coatingHasAr(item.coatingName), technicalLimit: TECHNICAL_LIMIT[item.refractiveIndex] ?? null })) }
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


/** GET /rx-orders for factory roles: one DTO (RxOrderSummaryResponse) with the production view fields, no price / dealer data. */
function list(params: URLSearchParams, state: MockState, actor: MockActor): PageResponse<LabOrderSummaryResponse & PackingOrderResponse> {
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
  return page(rows.map(order => ({ ...summary(order), ...packingRow(order, state) })), params)
}

function jobNumberOpen(state: MockState, jobNumber: string) {
  return state.openJobs.includes(jobNumber) || state.jobs.some(job => job.jobNumber.toUpperCase() === jobNumber && !CLOSED_JOB.includes(job.status))
}

function validateRelease(order: MockOrder, body: SaveProductionSetupRequest, state: MockState, diaMax: number) {
  const errors: { field: string; message: string }[] = []
  const used = new Set<string>()
  const stageIds = new Set(STAGES.map(stage => stage.id))
  if (body.items?.length !== order.items.length) throw new MockApiError(400, 'SETUP_INCOMPLETE', 'Every lens pair needs a setup.')
  // GBR-LL-10: stages of the order; 1, 2, 3, 5 are required, 4 AR Coat optional.
  const chosen = body.stageIds ?? []
  const required = STAGES.filter(stage => REQUIRED_STAGE_CODES.includes(stage.stageCode)).map(stage => stage.id)
  if (chosen.some(id => !stageIds.has(id)) || required.some(id => !chosen.includes(id))) errors.push({ field: 'stageIds', message: 'Stages 1, 2, 3 and 5 are required.' })
  body.items.forEach((draft: ProductionSetupItemDraft, index) => {
    const item = order.items.find(candidate => candidate.itemId === draft.itemId)
    const field = (name: string) => `items[${index}].${name}`
    const job = draft.jobNumber?.trim().toUpperCase()
    if (!item) return errors.push({ field: field('itemId'), message: 'Unknown lens pair.' })
    if (!job) errors.push({ field: field('jobNumber'), message: 'JOB number is required.' })
    else if (used.has(job) || jobNumberOpen(state, job)) errors.push({ field: field('jobNumber'), message: `JOB ${draft.jobNumber.trim()} is already open.` })
    if (job) used.add(job)
    if (!suggestedBlanks(item.lensId).some(blank => blank.id === draft.blankId)) errors.push({ field: field('blankId'), message: 'Select a suggested coded blank.' })
    if (item.requestedBase !== null && draft.base !== null && draft.base !== item.requestedBase && !draft.baseChangeReason?.trim()) errors.push({ field: field('baseChangeReason'), message: 'Base change needs a reason.' })
    if (draft.diaSpecial && (!Number.isInteger(draft.dia) || (draft.dia ?? 0) < DIA_SPECIAL_MIN || (draft.dia ?? 0) > diaMax || !draft.diaReason?.trim())) errors.push({ field: field('dia'), message: `Special diameter must be ${DIA_SPECIAL_MIN}–${diaMax} with a reason.` })
  })
  if (errors.length) {
    const jobConflict = errors.some(error => error.field.endsWith('jobNumber') && error.message.includes('already open'))
    throw new MockApiError(jobConflict ? 409 : 400, jobConflict ? 'JOB_NUMBER_IN_USE' : 'VALIDATION_FAILED', errors[0].message, errors)
  }
}

/** One JOB per lens pair, on the first stage of the order's stages. */
function createJobs(order: MockOrder, request: SaveProductionSetupRequest, state: MockState) {
  let nextId = Math.max(0, ...state.jobs.map(job => job.id)) + 1
  const stageIds = sortedStages().filter(stage => request.stageIds.includes(stage.id)).map(stage => stage.id)
  order.stageIds = stageIds
  for (const draft of request.items) {
    state.jobs.push({
      id: nextId++, jobNumber: draft.jobNumber.trim().toUpperCase(), orderId: order.id, itemId: draft.itemId, stageIds, stageId: stageIds[0],
      status: 'NOT_STARTED', qcGate: null, ownerEmployeeId: null, ownerName: null, startedAt: null, finishedAt: null, arCoated: false, logs: [],
      blankId: draft.blankId, replacesJobId: null, reworkCount: 0, lenses: freshLenses(order, draft.itemId),
    })
  }
}

function orderAction(method: string | undefined, path: string, body: unknown, state: MockState, actor: MockActor): unknown {
  const match = /^\/rx-orders\/(\d+)\/(production-setup|release|waiting-blank|cannot-produce|cancel|restore|ready-to-delivery)$/.exec(path)
  if (!match) return undefined
  if (method !== 'GET') requireRole(actor, match[2] === 'ready-to-delivery' ? 'WORKER' : 'LAB_LEADER')
  const order = state.orders.find(candidate => candidate.id === Number(match[1]))
  if (!order) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
  const action = `${method} ${match[2]}`
  const data = (body ?? {}) as Record<string, unknown>
  const inReview = () => {
    if (!REVIEW_STATUSES.includes(order.status) || order.onHold) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'The order is not in Lab review.')
    if (order.cannotProduce) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'The order is labelled Cannot produce and waits for CS.')
  }
  const setupEditable = () => {
    inReview()
    if (pendingRecallOf(order.id)) throw new MockApiError(409, 'SETUP_LOCKED', 'A recall request is pending.')
  }

  switch (action) {
    case 'GET production-setup':
      return detail(order)
    case 'PUT production-setup': {
      setupEditable()
      const request = data as unknown as SaveProductionSetupRequest
      order.draft = { stageIds: request.stageIds ?? [], items: request.items ?? [], savedAt: factoryDateTime(), savedBy: actor.name }
      // Saving after an accepted change counts as reviewing it again.
      return detail(order)
    }
    case 'POST release': {
      setupEditable()
      const request = data as unknown as SaveProductionSetupRequest
      // TODO(BE-V11): DIA_MAX is not a system_parameter key of DB V11 (gap B23).
      validateRelease(order, request, state, Number(seed.parameters.DIA_MAX ?? 70))
      order.draft = { stageIds: request.stageIds, items: request.items, savedAt: factoryDateTime(), savedBy: actor.name }
      createJobs(order, request, state)
      Object.assign(order, { status: 'READY_FOR_PRODUCTION', expectedBlankDate: null, waitingBlankNote: null })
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
      const request = cannotProduceRequest(data)
      requireReason(request.reason)
      // Mirrors REASON_RULES.cannotProduce in labLeaderPolicy.ts (GBR-LL-20, GBR-LL-21).
      if (!request.reasonCategory) throw new MockApiError(400, 'VALIDATION_FAILED', 'Please select a standardized rejection reason category.', [{ field: 'reasonCategory', message: 'Required.' }])
      if (request.reason.trim().length < MIN_REASON) throw new MockApiError(400, 'VALIDATION_FAILED', `Technical explanation must be at least ${MIN_REASON} characters (currently ${request.reason.trim().length}).`, [{ field: 'reason', message: 'Too short.' }])
      order.cannotProduce = { reasonCategory: request.reasonCategory ?? null, reason: request.reason.trim(), reportedBy: actor.name, reportedAt: factoryDateTime() }
      return summary(order)
    }
    case 'POST cancel': {
      if (!CANCELLABLE_STATUSES.includes(order.status)) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'This order cannot be cancelled in its current status.')
      if (pendingRecallOf(order.id)?.status === 'PENDING') throw new MockApiError(409, 'RECALL_PENDING', 'Order has a pending recall request.')
      const request = data as unknown as LabReasonRequest
      requireReason(request.reason)
      order.cancellation = { previousStatus: order.status, reasonCategory: request.reasonCategory ?? null, reason: request.reason.trim(), cancelledBy: actor.name, cancelledAt: factoryDateTime(), restorable: !order.cannotProduce }
      order.status = 'CANCELLED'
      return summary(order)
    }
    case 'POST restore': {
      if (order.status !== 'CANCELLED' || !order.cancellation || order.cancellation.restorable === false || order.cannotProduce) {
        throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'Only a force-majeure cancelled order can be restored.')
      }
      const previous = order.cancellation.previousStatus
      order.status = RESTORE_TARGET[previous] ?? previous
      order.cancellation = null
      return summary(order)
    }
    case 'POST ready-to-delivery': {
      if (!jobProgress(order, state).canMarkReady) throw new MockApiError(409, 'ORDER_NOT_READY', 'The order must be In process with every lens passed QC2 before Ready to delivery can be recorded.')
      order.status = 'READY_TO_DELIVERY'
      state.jobs.filter(job => job.orderId === order.id && !INACTIVE_JOB.includes(job.status)).forEach(job => setLenses(job, 'READY_TO_DELIVERY'))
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
    id: job.id, jobNumber: job.jobNumber, batchCode: job.batchCode ?? null, orderId: job.orderId, orderCode: order?.orderCode ?? '-', orderStatus: order?.status ?? 'CANCELLED',
    itemId: job.itemId, lensName: item?.lensName ?? '-', eyes: eyes.map(eye => eye.eye), lensCount: eyes.reduce((sum, eye) => sum + eye.quantity, 0),
    stage: { id, stageCode, stageName, seqNo }, ...jobStatusesOf(job.status, job.qcGate, jobLensStatus(job)), qcGate: job.qcGate,
    lenses: job.lenses.map(lens => ({ eye: lens.eye, lensStatus: lens.status })),
    owner: job.ownerEmployeeId === null ? null : { employeeId: job.ownerEmployeeId, name: job.ownerName ?? '' },
    startedAt: job.startedAt, finishedAt: job.finishedAt, arCoated: job.arCoated,
    hasPendingRecall: !!order && !!pendingRecallOf(order.id), hasOpenDefect: state.defects.some(defect => defect.jobId === job.id && OPEN_DEFECT.includes(defect.status)),
  }
}

function listJobs(params: URLSearchParams, state: MockState): PageResponse<JobResponse> {
  const code = (params.get('code') ?? '').trim().toUpperCase()
  const ids = (params.get('ids') ?? '').split(',').filter(Boolean).map(Number)
  const codes = (params.get('displayStatuses') ?? '').split(',').filter(Boolean)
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
  if (!job) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
  return job
}

function orderOf(state: MockState, job: MockJob) {
  const order = state.orders.find(candidate => candidate.id === job.orderId)
  if (!order) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
  return order
}

function startJob(state: MockState, job: MockJob, actor: MockActor, at: string) {
  const order = orderOf(state, job)
  if (order.status === 'CANCELLED') throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'JOB cannot be processed: the order is cancelled.')
  if (job.status !== 'NOT_STARTED') throw new MockApiError(409, 'JOB_STATE_CHANGED', `JOB ${job.jobNumber}: stage is already started or locked.`)
  if (pendingRecallOf(order.id)) throw new MockApiError(409, 'RECALL_PENDING', 'This order has a pending recall request. Production cannot start until CS decides.')
  if (stageOf(job.stageId).stageCode === 'AR_COAT' && job.arCoated) throw new MockApiError(409, 'AR_COATED_ONCE', 'This lens has already been AR-coated and cannot be coated again.')
  // G3: Hard Coat starts only when every lens of the JOB passed QC1 (a Rework back to Hard Coat keeps its REWORK lenses).
  const lensStatuses = job.lenses.map(lens => lens.status)
  if (stageOf(job.stageId).stageCode === 'HARD_COAT' && !lensStatuses.includes('REWORK') && !passedQc1(lensStatuses)) {
    throw new MockApiError(409, 'QC_GATE_NOT_PASSED', `JOB ${job.jobNumber}: every lens must pass QC1 before Hard Coat.`)
  }
  Object.assign(job, { status: 'IN_PROGRESS', ownerEmployeeId: actor.employeeId, ownerName: actor.name, startedAt: at, finishedAt: null })
  if (order.status === 'READY_FOR_PRODUCTION') order.status = 'IN_PROCESS'
}

/** Stop reason of a stage execution interrupted by a worker defect report (stage_execution.stop_reason). */
const DEFECT_STOP_REASON = 'Defect reported'
/** Eyes of a defect report: BOTH = 2. */
const eyeCount = (eye: string) => (eye === 'BOTH' ? 2 : 1)

/** A finished stage moves the JOB to the next stage of the order; stage 2 / the last coating stage wait for QC1 / QC2 (G2 / G4). */
function completeJob(state: MockState, job: MockJob, actor: MockActor, at: string) {
  if (job.status !== 'IN_PROGRESS') throw new MockApiError(409, 'JOB_STATE_CHANGED', `JOB ${job.jobNumber}: active Start is required.`)
  // GBR-WK-01: only the worker who started the stage (or the batch at stages 3 / 4) completes it.
  if (job.ownerEmployeeId !== actor.employeeId) throw new MockApiError(403, 'JOB_OWNER_ONLY', `Only ${job.ownerName}, who started this stage, can complete it.`)
  const lensCount = jobResponse(job, state).lensCount
  const startedAt = job.startedAt ?? at
  // NG is recorded when the worker reports a defect (the execution is then STOPPED, chốt 17/11); a FINISHED execution has
  // OK = every lens of the JOB. stage_execution has no machine / note column (DB V11).
  job.logs.push({ stageId: job.stageId, employeeId: actor.employeeId ?? 0, startedAt, finishedAt: at, okQty: lensCount, ngQty: 0, machine: null, note: null, isRework: !!job.reworking, status: 'FINISHED' })
  const code = stageOf(job.stageId).stageCode
  if (code === 'AR_COAT') job.arCoated = true
  Object.assign(job, { finishedAt: at, ownerEmployeeId: null, ownerName: null })
  // G2 / G4: finishing Surface or the last coating stage sends the lenses to QC1 / QC2; the JOB stays on that stage.
  const gate = qcGateAfterStage(code, job.stageIds.map(id => stageOf(id).stageCode))
  if (gate) {
    setLenses(job, WAITING_LENS_OF_GATE[gate], eye => job.lenses.find(lens => lens.eye === eye)?.status !== FAIL_LENS_OF_GATE[gate])
    Object.assign(job, { status: 'WAITING_QC', qcGate: gate })
    return
  }
  // G1: the next stage of the order may start.
  const nextId = job.stageIds[job.stageIds.indexOf(job.stageId) + 1]
  if (nextId === undefined) Object.assign(job, { status: 'FINISHED', qcGate: null })
  else moveTo(job, nextId)
}

function moveTo(job: MockJob, stageId: number) {
  Object.assign(job, { status: 'NOT_STARTED', qcGate: null, stageId, startedAt: null, finishedAt: null })
}

const twoDecimals = (value: number) => Math.abs(Math.round(value * 100) - value * 100) < 1e-6
const readingValid = (value: unknown, axis: boolean) => value === null || value === undefined
  || (typeof value === 'number' && (axis ? Number.isInteger(value) && value >= 0 && value <= 180 : Math.abs(value) <= 30 && twoDecimals(value)))

/**
 * UC-QC-01/02: one result per lens waiting at the gate (qc_inspection per job_lens, chốt 17/11), readings optional. Returns
 * the recorded rows; the caller stores them with the JOB (and with the defect report on FAIL).
 */
function inspectGate(job: MockJob, body: QcInspectionRequest | null | undefined, actor: MockActor, at: string): QcInspectionResponse[] {
  const gate = job.qcGate
  if (job.status !== 'WAITING_QC' || !gate) throw new MockApiError(409, 'JOB_STATE_CHANGED', `JOB ${job.jobNumber} is not waiting for QC.`)
  const waiting = job.lenses.filter(lens => lens.status === WAITING_LENS_OF_GATE[gate]).map(lens => lens.eye)
  const eyes = body?.eyes ?? []
  if (body?.checkpoint !== gate || eyes.length !== waiting.length || waiting.some(eye => !eyes.some(row => row.eye === eye))) {
    throw new MockApiError(400, 'VALIDATION_FAILED', `Record one ${gate} result for each lens of JOB ${job.jobNumber} (${waiting.join(', ')}).`, [{ field: 'eyes', message: 'Incomplete.' }])
  }
  if (eyes.some(row => !['PASS', 'FAIL'].includes(row.result) || !readingValid(row.measuredSph, false) || !readingValid(row.measuredCyl, false) || !readingValid(row.measuredAxis, true))) {
    throw new MockApiError(400, 'VALIDATION_FAILED', 'Readings: SPH / CYL up to 2 decimals within ±30, AXIS a whole number 0–180.', [{ field: 'eyes', message: 'Invalid.' }])
  }
  return eyes.map(row => ({ ...row, measuredSph: row.measuredSph ?? null, measuredCyl: row.measuredCyl ?? null, measuredAxis: row.measuredAxis ?? null,
    remarks: row.remarks ?? null, checkpoint: gate, inspectedBy: actor.name, inspectedAt: at }))
}

/** UC-QC-01: every lens passed. QC1 → lenses PASS_1, next stage of the order (G3); QC2 → lenses PASS_2, the JOB is done (G5 waits for the order). */
function qcPass(job: MockJob, actor: MockActor, body: QcInspectionRequest | undefined, at: string) {
  requireRole(actor, 'QC')
  const rows = inspectGate(job, body, actor, at)
  if (rows.some(row => row.result !== 'PASS')) throw new MockApiError(400, 'VALIDATION_FAILED', 'A failed lens needs a QC report.', [{ field: 'eyes', message: 'FAIL.' }])
  job.inspections = [...(job.inspections ?? []), ...rows]
  job.reworking = false
  const gate = job.qcGate as QcGate
  setLenses(job, PASS_LENS_OF_GATE[gate], eye => job.lenses.find(lens => lens.eye === eye)?.status === WAITING_LENS_OF_GATE[gate])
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

/** coating_batch (GBR-WK-01): one batch at a time, started by this worker, every JOB of the batch still in it. */
function batchToComplete(state: MockState, ids: unknown, actor: MockActor): MockJob[] {
  const jobs = batchJobs(state, ids)
  const code = jobs[0].batchCode
  if (!code || jobs.some(job => job.batchCode !== code)) throw new MockApiError(400, 'BATCH_NOT_ALLOWED', 'Complete the JOBs of one batch at a time.')
  const other = jobs.find(job => job.ownerEmployeeId !== actor.employeeId)
  if (other) throw new MockApiError(403, 'JOB_OWNER_ONLY', `Only ${other.ownerName ?? 'the worker who started it'} can complete batch ${code}.`)
  const missing = state.jobs.filter(job => job.batchCode === code && job.status === 'IN_PROGRESS' && !jobs.includes(job))
  if (missing.length) throw new MockApiError(400, 'BATCH_NOT_ALLOWED', `Batch ${code} also has ${missing.map(job => job.jobNumber).join(', ')}; complete the whole batch.`)
  return jobs
}

function jobAction(method: string | undefined, path: string, body: unknown, state: MockState, actor: MockActor): unknown {
  const data = (body ?? {}) as Record<string, unknown>
  const at = factoryDateTime()
  if (method === 'POST' && (path === '/jobs/batch-start' || path === '/jobs/batch-complete')) {
    requireRole(actor, 'WORKER')
    if (path === '/jobs/batch-start') {
      const jobs = batchJobs(state, (data as unknown as BatchStartRequest).jobIds)
      // coating_batch.batch_code HC- / AR-YYMMDD-NN, counted per day (code_sequence HC / AR, DB V11).
      const prefix = `${stageOf(jobs[0].stageId).stageCode === 'AR_COAT' ? 'AR' : 'HC'}-${factoryDate(at).slice(2).replace(/-/g, '')}-`
      const seq = Math.max(0, ...state.jobs.map(job => job.batchCode ?? '').filter(code => code.startsWith(prefix)).map(code => Number(code.slice(prefix.length)) || 0)) + 1
      jobs.forEach(job => { startJob(state, job, actor, at); job.batchCode = `${prefix}${String(seq).padStart(2, '0')}` })
      return jobs.map(job => jobResponse(job, state))
    }
    const jobs = batchToComplete(state, batchCompleteIds(data as Record<string, unknown>), actor)
    jobs.forEach(job => completeJob(state, job, actor, at))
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
      qcPass(job, actor, data as unknown as QcInspectionRequest, at)
      return jobResponse(job, state)
    case 'complete': {
      requireRole(actor, 'WORKER')
      completeJob(state, job, actor, at)
      return jobResponse(job, state)
    }
    default: {
      requireRole(actor, 'WORKER', 'QC')
      const request = data as unknown as DefectReportRequest
      const description = String(request.description ?? '')
      // defect_report (DB V11): JOB + eye, defect code and the stage that caused it required; worker and description (≤ 500) optional.
      if (description.length > DEFECT_DESCRIPTION_MAX || !request.defectCodeId || !request.originStageId || !['R', 'L', 'BOTH'].includes(request.eye)) {
        throw new MockApiError(400, 'VALIDATION_FAILED', 'Eye, defect code and the stage that caused the defect are required; description up to 500 characters.')
      }
      if (state.defects.some(defect => defect.jobId === job.id && OPEN_DEFECT.includes(defect.status))) throw new MockApiError(409, 'DEFECT_ALREADY_OPEN', 'An open defect report already exists.')
      // QC fails a JOB only at its gate (UC-QC-02); the report is confirmed at once and the JOB is locked for the Lab Leader.
      const byQc = actor.roles.includes('QC')
      if (byQc && job.status !== 'WAITING_QC') throw new MockApiError(409, 'JOB_STATE_CHANGED', 'QC records a FAIL only at QC1 / QC2.')
      if (!byQc && !REPORTABLE_JOB.includes(job.status)) throw new MockApiError(409, 'JOB_STATE_CHANGED', 'A defect cannot be reported for this JOB now.')
      if (!request.qcRecommendation || !request.originStageId) {
        throw new MockApiError(400, 'VALIDATION_FAILED', 'Please specify the origin stage, responsible worker and a recommendation.', [{ field: 'originStageId', message: 'Required.' }])
      }
      if (request.qcRecommendation === 'REWORK' && job.arCoated) {
        throw new MockApiError(409, 'AR_COATED_ONCE', 'This lens has already been AR-coated and cannot be corrected again.')
      }
      // QC: the per-eye results must fail exactly the reported eye(s) (defect_report.eye), the other lens passes the gate.
      const inspections = byQc ? inspectGate(job, request.inspection, actor, at) : []
      if (byQc) {
        const failed = inspections.filter(row => row.result === 'FAIL').map(row => row.eye)
        const expected = failed.length > 1 ? 'BOTH' : failed[0]
        if (!expected || expected !== request.eye) throw new MockApiError(400, 'VALIDATION_FAILED', 'The defect eye must be the eye(s) recorded as FAIL.', [{ field: 'eye', message: 'Mismatch.' }])
        job.inspections = [...(job.inspections ?? []), ...inspections]
      }
      const failLevel = byQc
        ? (job.qcGate === 'QC2' ? 'FAIL_2' : 'FAIL_1')
        : (stageOf(request.originStageId).seqNo <= FAIL_1_LAST_STAGE_SEQ ? 'FAIL_1' : 'FAIL_2')
      const defect: MockDefect = {
        eye: request.eye, defectCodeId: request.defectCodeId, originStageId: request.originStageId, responsibleEmployeeId: request.responsibleEmployeeId ?? null,
        description: description.trim(), id: Math.max(0, ...state.defects.map(item => item.id)) + 1, jobId: job.id,
        status: 'AWAITING_LAB_DECISION', source: byQc ? 'QC' : 'WORKER', checkpoint: byQc ? job.qcGate ?? 'QC1' : null,
        failLevel, qcRecommendation: request.qcRecommendation ?? null,
        inspections, photoCount: Number((data as { photoCount?: number }).photoCount ?? 0), reportedBy: actor.name, reportedAt: at,
        confirmedBy: byQc ? actor.name : null, confirmedAt: byQc ? at : null, decision: null,
      }
      state.defects.push(defect)
      // A worker report during a running stage stops that execution: STOPPED, ng_qty = reported eyes (BOTH = 2), stop_reason.
      if (!byQc && job.status === 'IN_PROGRESS') {
        const ngQty = Math.min(eyeCount(request.eye), jobResponse(job, state).lensCount)
        job.logs.push({ stageId: job.stageId, employeeId: job.ownerEmployeeId ?? actor.employeeId ?? 0, startedAt: job.startedAt ?? at, finishedAt: at,
          okQty: 0, ngQty, machine: null, note: null, isRework: !!job.reworking, status: 'STOPPED', stopReason: DEFECT_STOP_REASON })
      }
      Object.assign(job, { status: 'FAIL', ownerEmployeeId: null, ownerName: null })
      const failing = (eye: EyeSide) => request.eye === 'BOTH' || request.eye === eye
      setLenses(job, failLevel, failing)
      // QC FAIL at a gate: the other waiting lens passes that gate.
      if (byQc && job.qcGate) {
        const gate = job.qcGate
        setLenses(job, PASS_LENS_OF_GATE[gate], eye => !failing(eye) && job.lenses.find(lens => lens.eye === eye)?.status === WAITING_LENS_OF_GATE[gate])
      }
      const response: DefectReportResponse = { id: defect.id, jobId: job.id, status: defect.status, reportedBy: defect.reportedBy, reportedAt: defect.reportedAt }
      return response
    }
  }
}

// ---- Stage log (fast-finish flag) and defect decisions (Lab Leader) ---------------------------------

const accountName = (employeeId: number | null) => database.accounts.find(account => account.employeeId === employeeId)?.fullName ?? '-'
const stageRef = (id: number) => { const { stageCode, stageName } = stageOf(id); return { id, stageCode, stageName } }
const minutesBetween = (from: string, to: string) => Math.round((parseFactoryDateTime(to).getTime() - parseFactoryDateTime(from).getTime()) / 60_000)

/** Server rule (file 00 §3, DN A11): a stage finished in less than half of its standard time is flagged. */
function listProcessLogs(params: URLSearchParams, state: MockState): PageResponse<ProcessLogResponse> {
  const fastOnly = params.get('fastOnly') === 'true'
  const jobId = params.get('jobId')
  const employeeId = params.get('employeeId')
  const from = params.get('from')
  const to = params.get('to')
  const day = (iso: string) => factoryDate(iso)
  const rows = state.jobs.flatMap(job => job.logs.map((entry, index): ProcessLogResponse => {
    const stage = stageOf(entry.stageId)
    const durationMinutes = minutesBetween(entry.startedAt, entry.finishedAt)
    const standardMinutes = stage.standardMinutes ?? null
    return {
      id: job.id * 1000 + index, jobId: job.id, jobNumber: job.jobNumber, orderCode: orderOf(state, job).orderCode,
      stage: { id: stage.id, stageCode: stage.stageCode, stageName: stage.stageName, seqNo: stage.seqNo },
      worker: { employeeId: entry.employeeId, name: accountName(entry.employeeId) }, startedAt: entry.startedAt, finishedAt: entry.finishedAt,
      durationMinutes, standardMinutes, machine: entry.machine ?? null, okQty: entry.okQty, ngQty: entry.ngQty,
      fastFlag: entry.status !== 'STOPPED' && standardMinutes !== null && durationMinutes < standardMinutes / 2, isRework: !!entry.isRework,
      status: entry.status ?? 'FINISHED', stopReason: entry.stopReason ?? null,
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
    orderId: order.id, orderCode: order.orderCode, isUrgent: order.isUrgent, itemId: job.itemId, lensId: item?.lensId ?? 0,
    lensName: item?.lensName ?? '-', coatingName: item?.coatingName ?? '-',
    prescription: (item?.eyes ?? []).map(({ eye, sph, cyl, axis, add, prism, prismBaseIn, prismBaseOut, prismBaseUp, prismBaseDown }) => ({ eye, sph, cyl, axis, add, prism, prismBaseIn, prismBaseOut, prismBaseUp, prismBaseDown })),
    hasArCoat: coatingHasAr(item?.coatingName ?? ''),
    jobId: job.id, jobNumber: job.jobNumber, jobStage: stageRef(job.stageId), orderStageIds: job.stageIds, blankCode: blankCode(job.blankId),
    arCoated: job.arCoated, reworkCount: job.reworkCount, eye: defect.eye,
    defectCode: code ?? { id: defect.defectCodeId, code: '-', name: '-', defectGroupCode: 'G8', isActive: false },
    originStage: defect.originStageId ? stageRef(defect.originStageId) : null,
    responsible: defect.responsibleEmployeeId ? { employeeId: defect.responsibleEmployeeId, name: accountName(defect.responsibleEmployeeId) } : null,
    description: defect.description, inspections: defect.inspections ?? [], photoCount: defect.photoCount, reportedBy: defect.reportedBy, reportedAt: defect.reportedAt,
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
  if (!defect) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
  const job = findJob(state, defect.jobId)
  if (defect.status !== 'AWAITING_LAB_DECISION' || job.status !== 'FAIL') {
    throw new MockApiError(409, 'DEFECT_STATE_CHANGED', `Item ${job.jobNumber} is in status ${job.status}. Only FAIL 1 / FAIL 2 items can be transitioned.`)
  }
  const order = orderOf(state, job)
  if (order.status === 'CANCELLED') throw new MockApiError(409, 'ORDER_STATE_CHANGED', `Order ${order.orderCode} has been cancelled.`)
  const request = (body ?? {}) as DispositionRequest
  const reason = (request.reason ?? '').trim() || null
  if ((reason ?? '').length > MAX_TEXT) throw new MockApiError(400, 'VALIDATION_FAILED', `Reason is limited to ${MAX_TEXT} characters.`, [{ field: 'reason', message: 'Too long.' }])
  const at = factoryDateTime()
  const record = { decision: request.decision, reworkStageId: null as number | null, newJobNumber: null as string | null, newBlankCode: null as string | null, reason, decidedBy: actor.name, decidedAt: at }

  switch (request.decision) {
    case 'REWORK': {
      if (job.arCoated) throw new MockApiError(409, 'AR_COATED_ONCE', 'This lens has already been AR-coated and cannot be corrected again. Choose a new blank or reject.')
      const stage = request.reworkStageId ? STAGES.find(candidate => candidate.id === request.reworkStageId) : undefined
      if (!stage || !REWORK_STAGE_CODES.includes(stage.stageCode) || !job.stageIds.includes(stage.id)) {
        throw new MockApiError(400, 'VALIDATION_FAILED', 'Select Surface or Hard Coat among the stages of the order.', [{ field: 'reworkStageId', message: 'Invalid stage.' }])
      }
      moveTo(job, stage.id)
      // The pair goes back together; its lenses run the stages again and QC1 (and printing, QC2) again (lens_status REWORK).
      setLenses(job, 'REWORK')
      job.reworking = true
      job.reworkCount += 1
      record.reworkStageId = stage.id
      break
    }
    case 'REMAKE': {
      const lensId = order.items.find(item => item.itemId === job.itemId)?.lensId ?? 0
      const blank = suggestedBlanks(lensId).find(candidate => candidate.id === request.blankId)
      if (!blank) throw new MockApiError(400, 'VALIDATION_FAILED', 'Select a suggested coded blank.', [{ field: 'blankId', message: 'Invalid blank.' }])
      // The remake follows the stages of the order from stage 1 (rx_order_stage, decision 15/11); not chosen again.
      const stageIds = order.stageIds ?? job.stageIds
      const jobNumber = (request.jobNumber?.trim() || job.jobNumber).toUpperCase()
      // The old attempt closes first, so its number may be reused for the new one.
      job.status = 'REPLACED'
      job.qcGate = null
      setLenses(job, 'REMADE')
      state.openJobs = state.openJobs.filter(number => number !== job.jobNumber.toUpperCase())
      if (jobNumberOpen(state, jobNumber)) throw new MockApiError(409, 'JOB_NUMBER_IN_USE', `JOB ${jobNumber} is already open.`, [{ field: 'jobNumber', message: 'In use.' }])
      state.jobs.push({
        id: Math.max(0, ...state.jobs.map(candidate => candidate.id)) + 1, jobNumber, orderId: job.orderId, itemId: job.itemId, stageIds, stageId: stageIds[0],
        status: 'NOT_STARTED', qcGate: null, ownerEmployeeId: null, ownerName: null, startedAt: null, finishedAt: null, arCoated: false, logs: [],
        blankId: blank.id, replacesJobId: job.id, reworkCount: 0, lenses: freshLenses(order, job.itemId),
      })
      Object.assign(record, { newJobNumber: jobNumber, newBlankCode: blank.blankCode })
      break
    }
    case 'CANCELLED':
    case 'REJECTED' as string: {
      if (!reason || reason.length < MIN_REASON) {
        throw new MockApiError(400, 'VALIDATION_FAILED', `Technical explanation must be at least ${MIN_REASON} characters (currently ${reason?.length ?? 0}).`, [{ field: 'reason', message: 'Too short.' }])
      }
      const previousStatus = order.status
      Object.assign(job, { status: 'CANCELLED', qcGate: null })
      setLenses(job, 'CANCELLED')
      record.decision = 'CANCELLED'
      const hasRemainingJobs = state.jobs.some(candidate => candidate.orderId === order.id && !INACTIVE_JOB.includes(candidate.status))
      if (!hasRemainingJobs) {
        order.cancellation = {
          previousStatus, reasonCategory: null, reason, cancelledBy: actor.name, cancelledAt: factoryDateTime(), restorable: false,
        }
        order.status = 'CANCELLED'
      }
      break
    }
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
  const day = (iso: string) => factoryDate(iso)
  const inRange = (iso: string) => day(iso) >= from && day(iso) <= to
  // KPI (chốt 17/11): output counts FINISHED executions only; NG adds up every execution, STOPPED ones included.
  const logs = state.jobs.flatMap(job => job.logs).filter(log => inRange(log.finishedAt))
  const finished = (items: typeof logs) => items.filter(log => log.status !== 'STOPPED')
  const outputOf = (items: typeof logs) => finished(items).reduce((sum, log) => sum + log.okQty + log.ngQty, 0)
  const ngOf = (items: typeof logs) => items.reduce((sum, log) => sum + log.ngQty, 0)
  const defects = state.defects.filter(defect => ['AWAITING_LAB_DECISION', 'DECIDED'].includes(defect.status) && inRange(defect.reportedAt))
  const lensMinutes = (items: typeof logs) => {
    const lenses = outputOf(items)
    return lenses ? finished(items).reduce((sum, log) => sum + minutesBetween(log.startedAt, log.finishedAt), 0) / lenses : null
  }
  const isFast = (log: (typeof logs)[number]) => {
    const standard = stageOf(log.stageId).standardMinutes
    return log.status !== 'STOPPED' && standard !== null && standard !== undefined && minutesBetween(log.startedAt, log.finishedAt) < standard / 2
  }
  const workers = database.accounts.filter(account => account.roles.includes('WORKER') && account.employeeId !== null).map(account => {
    const own = logs.filter(log => log.employeeId === account.employeeId)
    const output = outputOf(own)
    const attributedDefects = defects.filter(defect => defect.responsibleEmployeeId === account.employeeId).length
    return {
      employeeId: account.employeeId as number, employeeCode: account.employeeCode ?? '', name: account.fullName, output,
      okQty: finished(own).reduce((sum, log) => sum + log.okQty, 0), ngQty: ngOf(own), attributedDefects,
      defectRate: output ? attributedDefects / output : null, avgMinutesPerLens: lensMinutes(own), fastFlagCount: own.filter(isFast).length,
    }
  })
  return {
    from, to, totalOutput: outputOf(logs), totalNg: ngOf(logs),
    totalAttributedDefects: defects.length, avgMinutesPerLens: lensMinutes(logs),
    stages: [...STAGES].sort((a, b) => a.seqNo - b.seqNo).map(stage => {
      const own = logs.filter(log => log.stageId === stage.id)
      return { stage: { id: stage.id, stageCode: stage.stageCode, stageName: stage.stageName, seqNo: stage.seqNo }, output: outputOf(own), ngQty: ngOf(own) }
    }),
    workers,
  }
}

// ---- Warranty: order and JOB data for mockWarranty.ts ------------------------------------------

/**
 * Code of a chargeable warranty order (the server's job): dealer / branch / source parts of the original order, current
 * YYMM, Seq of 3 digits shared by the whole factory in the month (back to 001 on the first day, A4).
 */
function newWarrantyOrder(state: MockState, original: string, chargeable: boolean): { id: number; orderCode: string } {
  const day = today()
  const period = `${day.slice(2, 4)}${day.slice(5, 7)}`
  const seq = Math.max(0, ...state.orders.map(order => parseOrderCode(order.orderCode)).filter(parts => parts?.period === period && !parts.warranty).map(parts => parts?.seq ?? 0))
  const source = parseOrderCode(original)
  // The id (and the Seq of a chargeable code) is reserved in the RX form store too, so a new form order never reuses it.
  const reserved = rxReserveOrder(Math.max(...state.orders.map(order => order.id)) + 1, chargeable ? seq + 1 : 0, chargeable ? period : '',
    next => chargeable ? [source?.dealer ?? 'IPOMS', ...(source?.middle ?? []), period, String(next).padStart(3, '0')].join('-') : `${original}${WARRANTY_ORDER_SUFFIX}`)
  return reserved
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
        lensId: item?.lensId ?? 0, lensName: item?.lensName ?? '-', coatingName: item?.coatingName ?? '-', hasArCoat: coatingHasAr(item?.coatingName ?? ''),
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
        target = structuredClone({ ...order, ...newWarrantyOrder(state, order.orderCode, mode !== 'NEW_BH_ORDER'),
          status: 'READY_FOR_PRODUCTION' as const, items: item ? [item] : [], draft: null, cannotProduce: null, cancellation: null,
          // "-BH" is free (0); a chargeable order costs the final price of the request (standard per eye × eyes, or the
          // approved preferential price), given by the warranty mock.
          deliveredDate: null, paymentTermDays: null, total: mode === 'NEW_BH_ORDER' ? 0 : total, onHold: false,
          expectedBlankDate: null, waitingBlankNote: null })
        state.orders.push(target)
      }
      // Warranty remake on the original order follows the original order's stages (decision 15/11).
      // PENDING: a new "-BH" / chargeable order gets its stages from the Lab Leader like a normal order; this mock creates it
      // Ready for production at once, so it takes the suggested stages of its lens line.
      const stageIds = target === order ? order.stageIds ?? original.stageIds : suggestedStageIds(target.items)
      target.stageIds = stageIds
      state.jobs.push({
        id: Math.max(0, ...state.jobs.map(candidate => candidate.id)) + 1, jobNumber, orderId: target.id, itemId: original.itemId, stageIds, stageId: stageIds[0],
        status: 'NOT_STARTED', qcGate: null, ownerEmployeeId: null, ownerName: null, startedAt: null, finishedAt: null, arCoated: false, logs: [],
        blankId: blankId ?? original.blankId, replacesJobId: original.id, reworkCount: 0, lenses: freshLenses(order, original.itemId),
      })
      return target.orderCode
    },
  }
}

/** UC-LL-07 / UC-QC-03: JOB with prescription, blank, order stages and links to the attempt it replaces / was replaced by. */
function jobDetail(job: MockJob, state: MockState): JobDetailResponse {
  const order = orderOf(state, job)
  const item = order.items.find(candidate => candidate.itemId === job.itemId)
  const link = (other: MockJob | undefined) => other ? { id: other.id, jobNumber: other.jobNumber } : null
  return {
    ...jobResponse(job, state), coatingName: item?.coatingName ?? '-', hasArCoat: coatingHasAr(item?.coatingName ?? ''),
    refractiveIndex: item?.refractiveIndex ?? '-',
    // Prism with its four base directions (V12) for QC to compare.
    prescription: (item?.eyes ?? []).map(({ eye, sph, cyl, axis, add, quantity, prism, prismBaseIn, prismBaseOut, prismBaseUp, prismBaseDown }) =>
      ({ eye, sph, cyl, axis, add, quantity, prism, prismBaseIn, prismBaseOut, prismBaseUp, prismBaseDown })),
    blankCode: seed.blanks.find(blank => blank.id === job.blankId)?.blankCode ?? null, orderStageIds: job.stageIds,
    replacesJob: link(state.jobs.find(other => other.id === job.replacesJobId)), replacedBy: link(state.jobs.find(other => other.replacesJobId === job.id)),
    reworkCount: job.reworkCount,
  }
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
    if (value === undefined) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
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
  if (method === 'GET' && (path === '/rx-orders' || path === '/lab-orders' || path === '/packing-orders')) return factory ? list(params, state, actor) : listOrders(params, state, actor)
  const detail = /^\/rx-orders\/(\d+)$/.exec(path)
  if (method === 'GET' && detail) {
    if (factory) throw new MockApiError(403, 'FORBIDDEN', 'This action is not available for the current role.')
    const order = state.orders.find(item => item.id === Number(detail[1]))
    // Out-of-scope orders answer 404 like a missing one, so ids of other dealers are not disclosed.
    if (!order || !inDealerScope(order, actor)) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
    return orderDetail(order, actor, state.deliveries[order.id], state)
  }
  const recall = /^\/rx-orders\/(\d+)\/recall-requests$/.exec(path)
  if (method === 'POST' && recall) {
    if (factory) throw new MockApiError(403, 'FORBIDDEN', 'This action is not available for the current role.')
    const order = state.orders.find(item => item.id === Number(recall[1]))
    if (!order || !inDealerScope(order, actor)) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
    return createRecallRequest(order, body as CreateRecallRequest, actor)
  }

  // Work on a copy so a failed action (e.g. one JOB of a batch) leaves nothing half changed.
  const draft = structuredClone(state)
  const warranty = mockWarranty(method, path, params, body, draft, warrantyHost(draft), actor)
  if (warranty !== undefined) {
    if (method !== 'GET') write(draft)
    return warranty
  }
  const defectAction = /^\/defect-reports\/(\d+)\/disposition$/.exec(path)
  const result = defectAction && method === 'POST' ? decideDefect(Number(defectAction[1]), body, draft, actor)
    : path.startsWith('/jobs') ? jobAction(method, path, body, draft, actor) : orderAction(method, path, body, draft, actor)
  if (result !== undefined && method !== 'GET') write(draft)
  return result
}
