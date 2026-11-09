import database from '@/data/mock-data.json'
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
import type { OrderResponse, OrderStatus } from '@/types/order'
import type { WorkerStatisticsResponse } from '@/types/report'
import type { LabDecisionRequest, ReleaseWarrantyRequest, WarrantyRequestDetail, WarrantyRequestRow } from '@/types/warranty'
import { WARRANTY_SEED, type MockWarrantyRequest } from './mockWarrantySeed'
import { BATCH_STAGE_CODES, CANCELLABLE_STATUSES, DIA_SPECIAL_MIN, FAIL_1_LAST_STAGE_SEQ, RESTORE_TARGET, REWORK_STAGE_CODES, TECHNICAL_REASON_MIN_LENGTH as MIN_REASON } from '@/constants/productionRules'

/**
 * Production endpoints (Lab Leader + Worker) for `npm run dev:mock`. Simulates the server rules so the screens can be
 * tried end to end; the backend remains the source of truth. State lives in localStorage; delete the key below to reset.
 */
const KEY = 'ipoms.mock.production.v6'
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
type MockOrder = Omit<ProductionSetupResponse, 'orderId'> & { id: number; dealerName: string; branchName: string | null; priority: string; onHold: boolean; cancellation: CancellationResponse | null }
/** Factory roles never see price, discount, debt, tax code or dealer name (file 00 §2). */
const FACTORY_ROLES = ['LAB_LEAD', 'QC', 'WORKER']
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
interface MockState { orders: MockOrder[]; openJobs: string[]; jobs: MockJob[]; defects: MockDefect[]; warranties: MockWarrantyRequest[] }
export interface MockActor { name: string; employeeId: number | null; roles: readonly string[] }

const seed = database.production as unknown as {
  stages: ProductionStageResponse[]; blanks: MockBlank[]; parameters: Record<string, string>
} & MockState
const STAGES: ProductionStageResponse[] = seed.stages.map(stage => ({ ...stage, standardMinutes: STANDARD_MINUTES[stage.stageCode] ?? null }))

export class MockApiError extends Error {
  readonly status: number
  readonly code: string
  readonly errors: { field: string; message: string }[]
  constructor(status: number, code: string, message: string, errors: { field: string; message: string }[] = []) {
    super(message)
    this.status = status
    this.code = code
    this.errors = errors
  }
}

function read(): MockState {
  try {
    const saved = localStorage.getItem(KEY)
    if (saved) return JSON.parse(saved) as MockState
  } catch {
    // Fall back to the seed when storage is unavailable or corrupt.
  }
  return initialState()
}

function initialState(): MockState {
  const state = structuredClone({ orders: seed.orders, openJobs: seed.openJobs, jobs: seed.jobs, defects: DEFECT_SEED, warranties: WARRANTY_SEED })
  for (const job of state.jobs) {
    const lensId = state.orders.find(order => order.id === job.orderId)?.items.find(item => item.itemId === job.itemId)?.lensId
    Object.assign(job, { blankId: job.blankId ?? suggestedBlanks(lensId ?? 0)[0]?.id ?? null, replacesJobId: job.replacesJobId ?? null, reworkCount: job.reworkCount ?? 0 })
    if (LOG_SEED[job.id]) job.logs = LOG_SEED[job.id]
    job.step = stepOnEntry(job.stageId)
    if (job.step && job.status === 'FINISHED') job.step = 'PACKING'
    if (JOB_PATCHES[job.id]) Object.assign(job, JOB_PATCHES[job.id], { ownerEmployeeId: null, ownerName: null })
  }
  return state
}

/** Entering stage 5 starts with printing; other stages have no step. */
function stepOnEntry(stageId: number): StageStep | null {
  return stageOf(stageId).stageCode === 'PRINTING_PACKING' ? 'PRINTING' : null
}

function write(state: MockState) {
  try { localStorage.setItem(KEY, JSON.stringify(state)) } catch { /* the change only lasts for this request */ }
}

function today() {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date())
}

function requireRole(actor: MockActor, ...roles: string[]) {
  if (!roles.some(role => actor.roles.includes(role))) throw new MockApiError(403, 'FORBIDDEN', 'This action is not available for the current role.')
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

function orderRow(order: MockOrder): OrderResponse {
  const dealers = [...new Set(seed.orders.map(item => item.dealerName))]
  const lenses = order.items.reduce((total, item) => total + item.eyes.reduce((sum, eye) => sum + eye.quantity, 0), 0)
  const created = new Date(`${order.dueDate}T09:00:00`)
  created.setDate(created.getDate() - 5 - (order.id % 3))
  return {
    id: order.id, orderCode: order.orderCode, orderType: 'RX', status: order.status satisfies OrderStatus,
    dealerId: dealers.indexOf(order.dealerName) + 1, dealerName: order.dealerName,
    totalAmount: lenses * LENS_PRICE, createdAt: created.toISOString(),
  }
}

function listOrders(params: URLSearchParams, state: MockState): PageResponse<OrderResponse> {
  const keyword = (params.get('keyword') ?? '').trim().toLowerCase()
  const status = params.get('status')
  const dealerId = params.get('dealerId')
  const [sortField, sortDir] = (params.get('sort') ?? 'createdAt,desc').split(',')
  const rows = state.orders.map(orderRow)
    .filter(row => !status || row.status === status)
    .filter(row => !dealerId || String(row.dealerId) === dealerId)
    .filter(row => !keyword || [row.orderCode, row.dealerName].some(value => value.toLowerCase().includes(keyword)))
    .sort((a, b) => {
      const value = (row: OrderResponse) => sortField === 'totalAmount' ? String(row.totalAmount).padStart(12, '0') : row.createdAt
      return value(a).localeCompare(value(b)) * (sortDir === 'asc' ? 1 : -1)
    })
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

function page<T>(rows: T[], params: URLSearchParams): PageResponse<T> {
  const number = Number(params.get('page') ?? 0)
  const size = Math.max(1, Number(params.get('size') ?? 20))
  const totalPages = Math.max(1, Math.ceil(rows.length / size))
  return { content: rows.slice(number * size, number * size + size), page: number, size, totalElements: rows.length, totalPages, last: number >= totalPages - 1 }
}

function list(params: URLSearchParams, state: MockState, actor: MockActor): PageResponse<LabOrderSummaryResponse | PackingOrderResponse> {
  const codes = (params.get('statusCodes') ?? '').split(',').filter(Boolean)
  const keyword = (params.get('keyword') ?? '').trim().toLowerCase()
  const onHold = params.get('onHold')
  const [sortField, sortDir] = (params.get('sort') ?? 'dueDate,asc').split(',')
  const labView = actor.roles.includes('LAB_LEAD')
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
  if (method !== 'GET') requireRole(actor, match[2] === 'ready-to-delivery' ? 'WORKER' : 'LAB_LEAD')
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
      validateRelease(order, request, state, Number(seed.parameters.DIA_MAX ?? 70))
      order.draft = { items: request.items, savedAt: new Date().toISOString(), savedBy: actor.name }
      createJobs(order, request, state)
      Object.assign(order, { status: 'WAITING_FOR_PROCESS', expectedBlankDate: null, waitingBlankNote: null, changeRequest: null })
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
    id: job.id, jobNumber: job.jobNumber, orderId: job.orderId, orderCode: order?.orderCode ?? '—', orderStatus: order?.status ?? 'CANCELLED',
    itemId: job.itemId, lensName: item?.lensName ?? '—', eyes: eyes.map(eye => eye.eye), lensCount: eyes.reduce((sum, eye) => sum + eye.quantity, 0),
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
  if (order.status === 'WAITING_FOR_PROCESS') order.status = 'IN_PROCESS'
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
        status: byQc ? 'AWAITING_LAB_DECISION' : 'WAITING_QC_CONFIRMATION', source: byQc ? (job.qcGate ?? 'QC1') : 'SELF_CHECK',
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

const accountName = (employeeId: number | null) => database.accounts.find(account => account.employeeId === employeeId)?.fullName ?? '—'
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
    id: defect.id, status: defect.status, source: defect.source, failLevel: defect.failLevel, qcRecommendation: defect.qcRecommendation,
    orderId: order.id, orderCode: order.orderCode, priority: order.priority, itemId: job.itemId, lensId: item?.lensId ?? 0,
    lensName: item?.lensName ?? '—', coatingName: item?.coatingName ?? '—',
    prescription: (item?.eyes ?? []).map(({ eye, sph, cyl, axis, add }) => ({ eye, sph, cyl, axis, add })),
    skipArCoat: coatingSkipsAr(item?.coatingName ?? ''),
    jobId: job.id, jobNumber: job.jobNumber, jobStage: stageRef(job.stageId), routeStageIds: job.stageIds, blankCode: blankCode(job.blankId),
    arCoated: job.arCoated, reworkCount: job.reworkCount, eye: defect.eye,
    defectCode: code ?? { id: defect.defectCodeId, code: '—', name: '—', category: null },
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
  requireRole(actor, 'LAB_LEAD')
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
    case 'SAME_LENS': {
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
    case 'NEW_BLANK': {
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
    case 'REJECT_ITEM':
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

// ---- Warranty (UC-LL-12: Lab Leader decides, then releases) -----------------------------------

function warrantyRow(request: MockWarrantyRequest, state: MockState): WarrantyRequestRow {
  const job = findJob(state, request.jobId)
  const order = orderOf(state, job)
  const item = order.items.find(candidate => candidate.itemId === job.itemId)
  return {
    id: request.id, ticketCode: request.ticketCode, requestCode: request.requestCode, processingStatus: request.processingStatus,
    orderId: order.id, orderCode: order.orderCode, itemId: job.itemId, itemLabel: item ? `${item.lensName} · ${item.coatingName}` : '—',
    defectEyes: request.defectEyes, eyesToRework: request.eyesToRework, defectGroup: request.defectGroup,
    qcRecommendedResult: request.qc?.recommendedResult ?? null, faultAttribution: request.qc?.faultAttribution ?? null,
    oldLensStatus: request.oldLensStatus, repeatClaim: request.repeatClaim, qcVerifiedAt: request.qc?.verifiedAt ?? null,
    originalJobNumber: job.jobNumber, jobRecordedAt: request.jobRecordedAt, pricing: request.pricing, dealerResponse: request.dealerResponse,
    decision: request.decision, release: request.release,
  }
}

function warrantyDetail(request: MockWarrantyRequest, state: MockState): WarrantyRequestDetail {
  const job = findJob(state, request.jobId)
  const item = orderOf(state, job).items.find(candidate => candidate.itemId === job.itemId)
  const previousRequests = state.warranties
    .filter(other => other.id !== request.id && findJob(state, other.jobId).itemId === job.itemId && other.defectEyes.some(eye => request.defectEyes.includes(eye)))
    .filter(other => (other.decision?.decidedAt ?? other.qc?.verifiedAt ?? '') < (request.qc?.verifiedAt ?? new Date().toISOString()))
    .map(other => ({ requestCode: other.requestCode, processingStatus: other.processingStatus, eyes: other.defectEyes, decidedAt: other.decision?.decidedAt ?? null }))
  return {
    ...warrantyRow(request, state), lensId: item?.lensId ?? 0, coatingName: item?.coatingName ?? '—', skipArCoat: coatingSkipsAr(item?.coatingName ?? ''),
    prescription: (item?.eyes ?? []).map(({ eye, sph, cyl, axis, add, quantity }) => ({ eye, sph, cyl, axis, add, quantity })),
    description: request.description, media: request.media, qc: request.qc, previousRequests,
  }
}

function listWarranties(params: URLSearchParams, state: MockState): PageResponse<WarrantyRequestRow> {
  const statuses = (params.get('processingStatus') ?? '').split(',').filter(Boolean)
  const released = params.get('released')
  const keyword = (params.get('keyword') ?? '').trim().toLowerCase()
  const rows = state.warranties
    .filter(request => !statuses.length || statuses.includes(request.processingStatus))
    .filter(request => released === null || String(!!request.release) === released)
    .map(request => warrantyRow(request, state))
    .filter(row => !keyword || [row.ticketCode, row.requestCode, row.orderCode, row.originalJobNumber, row.release?.jobNumber ?? ''].some(value => value.toLowerCase().includes(keyword)))
  return page(rows, params)
}

function findWarranty(state: MockState, id: number) {
  const request = state.warranties.find(candidate => candidate.id === id)
  if (!request) throw new MockApiError(404, 'NOT_FOUND', 'The record does not exist or you do not have access to it.')
  return request
}

/** Mirrors canDecide / canApproveFree / decisionErrors in domains/warranty/constants/warrantyPolicy.ts. */
function labDecision(id: number, body: unknown, state: MockState, actor: MockActor): WarrantyRequestDetail {
  requireRole(actor, 'LAB_LEAD')
  const request = findWarranty(state, id)
  if (request.processingStatus !== 'AWAITING_LAB_DECISION') throw new MockApiError(409, 'WARRANTY_STATE_CHANGED', `${request.requestCode} has already been decided.`)
  const data = (body ?? {}) as LabDecisionRequest
  const reason = (data.reason ?? '').trim() || null
  const note = (data.note ?? '').trim() || null
  const status = ({ FREE: 'APPROVED_FREE', CHARGEABLE: 'CHARGEABLE', REJECTED: 'REJECTED' } as const)[data.result]
  if (!status) throw new MockApiError(400, 'VALIDATION_FAILED', 'Select a result.', [{ field: 'result', message: 'Required.' }])
  if (data.result === 'FREE' && request.repeatClaim && request.oldLensStatus !== 'RECEIVED_AT_LAB') {
    throw new MockApiError(400, 'OLD_LENS_REQUIRED', 'Repeat claim: the old lens must be received at the lab before a free Rework.')
  }
  const eyes = data.result === 'REJECTED' ? [] : [...new Set(data.eyes ?? [])]
  if (data.result !== 'REJECTED' && (!eyes.length || eyes.some(eye => !request.defectEyes.includes(eye)))) {
    throw new MockApiError(400, 'VALIDATION_FAILED', 'Select at least one eye of the request.', [{ field: 'eyes', message: 'Invalid.' }])
  }
  if (data.result === 'REJECTED' && (reason?.length ?? 0) < MIN_REASON) {
    throw new MockApiError(400, 'VALIDATION_FAILED', `Reason must be at least ${MIN_REASON} characters (currently ${reason?.length ?? 0}).`, [{ field: 'reason', message: 'Too short.' }])
  }
  if ((reason?.length ?? 0) > MAX_TEXT || (note?.length ?? 0) > MAX_TEXT) throw new MockApiError(400, 'VALIDATION_FAILED', `At most ${MAX_TEXT} characters.`)
  Object.assign(request, {
    processingStatus: status, eyesToRework: data.result === 'REJECTED' ? null : eyes,
    // Chargeable: CS quotes per eye next; the dealer has not answered yet.
    pricing: data.result === 'CHARGEABLE' ? { type: 'STANDARD', preferentialApproval: null } : null,
    dealerResponse: data.result === 'CHARGEABLE' ? 'PENDING' : null,
    decision: { result: data.result, reason, note, decidedBy: actor.name, decidedAt: new Date().toISOString() },
  })
  return warrantyDetail(request, state)
}

/** Mirrors canRelease in domains/warranty/constants/warrantyPolicy.ts. */
function releaseWarranty(id: number, body: unknown, state: MockState, actor: MockActor): WarrantyRequestDetail {
  requireRole(actor, 'LAB_LEAD')
  const request = findWarranty(state, id)
  if (request.release) throw new MockApiError(409, 'WARRANTY_STATE_CHANGED', `${request.requestCode} was already released.`)
  const free = request.processingStatus === 'APPROVED_FREE'
  const priceFinal = request.pricing?.type === 'STANDARD' || request.pricing?.preferentialApproval === 'APPROVED'
  if (!free && !(request.processingStatus === 'CHARGEABLE' && request.dealerResponse === 'AGREED' && priceFinal)) {
    throw new MockApiError(409, 'WARRANTY_NOT_RELEASABLE', 'Waiting for the dealer to agree and for the final price.')
  }
  const data = (body ?? {}) as ReleaseWarrantyRequest
  if (!['REUSE_ORIGINAL', 'NEW_BH_ORDER'].includes(data.productionMode)) throw new MockApiError(400, 'VALIDATION_FAILED', 'Select a production mode.')
  const jobNumber = (data.lenswareJob ?? '').trim().toUpperCase()
  if (!jobNumber) throw new MockApiError(400, 'VALIDATION_FAILED', 'LensWare JOB number is required.', [{ field: 'lenswareJob', message: 'Required.' }])
  if (jobNumberOpen(state, jobNumber)) throw new MockApiError(409, 'JOB_NUMBER_IN_USE', `JOB ${jobNumber} is already open.`, [{ field: 'lenswareJob', message: 'In use.' }])
  const original = findJob(state, request.jobId)
  const order = orderOf(state, original)
  const item = order.items.find(candidate => candidate.itemId === original.itemId)
  if (data.blankId !== undefined && !suggestedBlanks(item?.lensId ?? 0).some(blank => blank.id === data.blankId)) {
    throw new MockApiError(400, 'VALIDATION_FAILED', 'Select a suggested coded blank.', [{ field: 'blankId', message: 'Invalid blank.' }])
  }
  let target = order
  if (data.productionMode === 'REUSE_ORIGINAL') {
    order.status = 'WARRANTY_IN_PROGRESS'
  } else {
    // New warranty order "<code>-BH" at price 0 with only this lens pair (file 00 §5).
    target = structuredClone({ ...order, id: Math.max(...state.orders.map(candidate => candidate.id)) + 1, orderCode: `${order.orderCode}-BH`,
      status: 'WAITING_FOR_PROCESS' as const, items: item ? [item] : [], draft: null, changeRequest: null, cannotProduce: null, cancellation: null,
      expectedBlankDate: null, waitingBlankNote: null })
    state.orders.push(target)
  }
  // Route suggested from the coating; the request body carries no route.
  const stageIds = [...STAGES].sort((a, b) => a.seqNo - b.seqNo)
    .filter(stage => !(stage.stageCode === 'AR_COAT' && coatingSkipsAr(item?.coatingName ?? ''))).map(stage => stage.id)
  state.jobs.push({
    id: Math.max(0, ...state.jobs.map(candidate => candidate.id)) + 1, jobNumber, orderId: target.id, itemId: original.itemId, stageIds, stageId: stageIds[0],
    status: 'NOT_STARTED', qcGate: null, ownerEmployeeId: null, ownerName: null, startedAt: null, finishedAt: null, arCoated: false, logs: [],
    blankId: data.blankId ?? original.blankId, replacesJobId: original.id, reworkCount: 0, step: stepOnEntry(stageIds[0]),
  })
  request.release = { productionMode: data.productionMode, orderCode: target.orderCode, jobNumber, releasedBy: actor.name, releasedAt: new Date().toISOString() }
  return warrantyDetail(request, state)
}

/** UC-LL-07 / UC-QC-03: JOB with prescription, blank, route and links to the attempt it replaces / was replaced by. */
function jobDetail(job: MockJob, state: MockState): JobDetailResponse {
  const order = orderOf(state, job)
  const item = order.items.find(candidate => candidate.itemId === job.itemId)
  const link = (other: MockJob | undefined) => other ? { id: other.id, jobNumber: other.jobNumber } : null
  return {
    ...jobResponse(job, state), coatingName: item?.coatingName ?? '—', skipArCoat: coatingSkipsAr(item?.coatingName ?? ''),
    refractiveIndex: item?.refractiveIndex ?? '—',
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

/** Returns the response data, or undefined when the request is not a production endpoint. */
export function mockProduction(method: string | undefined, path: string, params: URLSearchParams, body: unknown, actor: MockActor): unknown {
  if (method === 'GET' && path === '/catalog/production-stages') return STAGES
  if (method === 'GET' && path === '/catalog/reason-categories') return REASON_CATEGORIES[params.get('group') ?? ''] ?? []
  if (method === 'GET' && path === '/blanks') return suggestedBlanks(Number(params.get('lensId')))
  const parameter = /^\/system-parameters\/([\w-]+)$/.exec(path)
  if (method === 'GET' && parameter) {
    const value = seed.parameters[parameter[1]]
    if (value === undefined) throw new MockApiError(404, 'NOT_FOUND', 'Parameter not found.')
    return { key: parameter[1], value }
  }

  const state = read()
  if (method === 'GET' && path === '/jobs') return listJobs(params, state)
  const jobPath = /^\/jobs\/(\d+)$/.exec(path)
  if (method === 'GET' && jobPath) return jobDetail(findJob(state, Number(jobPath[1])), state)
  if (method === 'GET' && path === '/warranty-requests') { requireRole(actor, 'LAB_LEAD'); return listWarranties(params, state) }
  const warrantyPath = /^\/warranty-requests\/(\d+)$/.exec(path)
  if (method === 'GET' && warrantyPath) { requireRole(actor, 'LAB_LEAD'); return warrantyDetail(findWarranty(state, Number(warrantyPath[1])), state) }
  if (method === 'GET' && path === '/reports/worker-statistics') { requireRole(actor, 'LAB_LEAD', 'DIRECTOR'); return workerStatistics(params, state) }
  if (method === 'GET' && path === '/process-logs') { requireRole(actor, 'LAB_LEAD', 'QC'); return listProcessLogs(params, state) }
  if (method === 'GET' && path === '/defect-reports') { requireRole(actor, 'LAB_LEAD', 'QC'); return listDefects(params, state) }
  // Lab and packing screens filter by statusCodes; the general order list does not.
  // Factory roles always get the production view, never the commercial one with price and dealer.
  const factory = actor.roles.some(role => FACTORY_ROLES.includes(role))
  if (method === 'GET' && path === '/rx-orders') return params.has('statusCodes') || factory ? list(params, state, actor) : listOrders(params, state)
  const detail = /^\/rx-orders\/(\d+)$/.exec(path)
  if (method === 'GET' && detail) {
    if (factory) throw new MockApiError(403, 'FORBIDDEN', 'This action is not available for the current role.')
    const order = state.orders.find(item => item.id === Number(detail[1]))
    if (!order) throw new MockApiError(404, 'ORDER_NOT_FOUND', 'Order not found.')
    return orderRow(order)
  }

  // Work on a copy so a failed action (e.g. one JOB of a batch) leaves nothing half changed.
  const draft = structuredClone(state)
  const defectAction = /^\/defect-reports\/(\d+)\/(disposition|confirm|dismiss)$/.exec(path)
  const defectHandlers = { disposition: decideDefect, confirm: confirmDefect, dismiss: dismissDefect }
  const warrantyAction = /^\/warranty-requests\/(\d+)\/(release|lab-decision)$/.exec(path)
  const result = warrantyAction && method === 'POST' ? (warrantyAction[2] === 'release' ? releaseWarranty : labDecision)(Number(warrantyAction[1]), body, draft, actor)
    : defectAction && method === 'POST' ? defectHandlers[defectAction[2] as keyof typeof defectHandlers](Number(defectAction[1]), body, draft, actor)
    : path.startsWith('/jobs') ? jobAction(method, path, body, draft, actor) : orderAction(method, path, body, draft, actor)
  if (result !== undefined && method !== 'GET') write(draft)
  return result
}
