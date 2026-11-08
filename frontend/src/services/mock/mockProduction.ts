import database from '@/data/mock-data.json'
import type { PageResponse } from '@/types/api'
import type {
  BatchCompleteRequest,
  BatchStartRequest,
  BlankSuggestionResponse,
  CancellationResponse,
  CompleteJobRequest,
  JobResponse,
  JobStatus,
  LabOrderStatus,
  LabOrderSummaryResponse,
  LabReasonRequest,
  PackingOrderResponse,
  ProductionSetupItemDraft,
  ProductionSetupResponse,
  ProductionStageResponse,
  QcGate,
  SaveProductionSetupRequest,
  WaitingBlankRequest,
} from '@/types/production'
import type { DefectReportRequest, DefectReportResponse } from '@/types/quality'

/**
 * Production endpoints (Lab Leader + Worker) for `npm run dev:mock`. Simulates the server rules so the screens can be
 * tried end to end; the backend remains the source of truth. State lives in localStorage; delete the key below to reset.
 */
const KEY = 'ipoms.mock.production.v2'
const MAX_TEXT = 255
const REVIEW_STATUSES: readonly LabOrderStatus[] = ['RECEIVED', 'WAITING_BLANK']
const CANCELLABLE: readonly LabOrderStatus[] = ['RECEIVED', 'WAITING_BLANK', 'WAITING_FOR_PROCESS', 'IN_PROCESS']
/** Mirrors BATCH_STAGE_CODES in domains/production/constants/workerPolicy.ts (services cannot import domains). */
const BATCH_STAGES = ['HARD_COAT', 'AR_COAT']
const CLOSED_JOB: readonly JobStatus[] = ['FINISHED', 'REPLACED', 'REJECTED']
const INACTIVE_JOB: readonly JobStatus[] = ['REPLACED', 'REJECTED']
const REPORTABLE_JOB: readonly JobStatus[] = ['NOT_STARTED', 'IN_PROGRESS', 'WAITING_QC']

type MockOrder = Omit<ProductionSetupResponse, 'orderId'> & { id: number; priority: string; onHold: boolean; cancellation: CancellationResponse | null }
type MockBlank = BlankSuggestionResponse & { blankCode: string | null; lensIds: number[] }
interface JobLog { stageId: number; employeeId: number; startedAt: string; finishedAt: string; okQty: number; ngQty: number; note: string | null }
interface MockJob {
  id: number; jobNumber: string; orderId: number; itemId: number; stageIds: number[]; stageId: number; status: JobStatus; qcGate: QcGate | null
  ownerEmployeeId: number | null; ownerName: string | null; startedAt: string | null; finishedAt: string | null; arCoated: boolean; logs: JobLog[]
}
type MockDefect = DefectReportRequest & { id: number; jobId: number; status: 'WAITING_QC_CONFIRMATION'; reportedBy: string; reportedAt: string }
interface MockState { orders: MockOrder[]; openJobs: string[]; jobs: MockJob[]; defects: MockDefect[] }
export interface MockActor { name: string; employeeId: number | null; roles: readonly string[] }

const seed = database.production as unknown as {
  stages: ProductionStageResponse[]; blanks: MockBlank[]; parameters: Record<string, string>
} & MockState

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
  return structuredClone({ orders: seed.orders, openJobs: seed.openJobs, jobs: seed.jobs, defects: seed.defects })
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
    id: order.id, orderCode: order.orderCode, status: order.status, dealerName: order.dealerName, branchName: order.branchName,
    customerName: order.customerName, priority: order.priority, dueDate: order.dueDate, itemCount: order.items.length, onHold: order.onHold,
    expectedBlankDate: order.expectedBlankDate, waitingBlankNote: order.waitingBlankNote, cannotProduce: order.cannotProduce,
    changeRequestState: order.changeRequest?.state ?? null, cancellation: order.cancellation,
  }
}

/** Factory roles other than the Lab Leader get the order without dealer or customer data. */
function packingRow(order: MockOrder, state: MockState): PackingOrderResponse {
  return { id: order.id, orderCode: order.orderCode, status: order.status, priority: order.priority, dueDate: order.dueDate, ...jobProgress(order, state) }
}

function detail(order: MockOrder): ProductionSetupResponse {
  const { id, priority: _priority, onHold: _onHold, cancellation: _cancellation, ...rest } = order
  return { orderId: id, ...rest }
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
    .filter(order => !keyword || (labView ? [order.orderCode, order.dealerName, order.branchName ?? '', order.customerName] : [order.orderCode, ...jobNumbers(order)])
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
  const stageIds = new Set(seed.stages.map(stage => stage.id))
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
    if (draft.diaSpecial && (!Number.isInteger(draft.dia) || (draft.dia ?? 0) < 40 || (draft.dia ?? 0) > diaMax || !draft.diaReason?.trim())) errors.push({ field: field('dia'), message: `Special diameter must be 40–${diaMax} with a reason.` })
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
    const stageIds = [...seed.stages].sort((a, b) => a.seqNo - b.seqNo).filter(stage => draft.stageIds.includes(stage.id)).map(stage => stage.id)
    state.jobs.push({
      id: nextId++, jobNumber: draft.jobNumber.trim().toUpperCase(), orderId: order.id, itemId: draft.itemId, stageIds, stageId: stageIds[0],
      status: 'NOT_STARTED', qcGate: null, ownerEmployeeId: null, ownerName: null, startedAt: null, finishedAt: null, arCoated: false, logs: [],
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
      order.cannotProduce = { reasonCategory: request.reasonCategory ?? null, reason: request.reason.trim(), reportedBy: actor.name, reportedAt: new Date().toISOString() }
      return summary(order)
    }
    case 'POST cancel': {
      if (!CANCELLABLE.includes(order.status)) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'This order cannot be cancelled in its current status.')
      const request = data as unknown as LabReasonRequest
      requireReason(request.reason)
      order.cancellation = { previousStatus: order.status, reasonCategory: request.reasonCategory ?? null, reason: request.reason.trim(), cancelledBy: actor.name, cancelledAt: new Date().toISOString() }
      order.status = 'CANCELLED'
      return summary(order)
    }
    case 'POST restore': {
      if (order.status !== 'CANCELLED' || !order.cancellation) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'Only a cancelled order can be restored.')
      const previous = order.cancellation.previousStatus
      order.status = previous === 'IN_PROCESS' ? 'WAITING_FOR_PROCESS' : previous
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
  const stage = seed.stages.find(candidate => candidate.id === id)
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
    stage: { id, stageCode, stageName, seqNo }, status: job.status, qcGate: job.qcGate,
    owner: job.ownerEmployeeId === null ? null : { employeeId: job.ownerEmployeeId, name: job.ownerName ?? '' },
    startedAt: job.startedAt, finishedAt: job.finishedAt, arCoated: job.arCoated,
    hasPendingChangeRequest: order?.changeRequest?.state === 'PENDING', hasOpenDefect: state.defects.some(defect => defect.jobId === job.id),
  }
}

function listJobs(params: URLSearchParams, state: MockState): PageResponse<JobResponse> {
  const code = (params.get('code') ?? '').trim().toUpperCase()
  const ids = (params.get('ids') ?? '').split(',').filter(Boolean).map(Number)
  const codes = (params.get('statusCodes') ?? '').split(',').filter(Boolean)
  const rows = state.jobs
    .filter(job => !code || job.jobNumber.toUpperCase() === code)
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

/** Surface ends at QC1; the stage before Printing & Packing ends at QC2; the last stage finishes the JOB. */
function completeJob(state: MockState, job: MockJob, actor: MockActor, okQty: number, ngQty: number, note: string | null, at: string) {
  if (job.status !== 'IN_PROGRESS') throw new MockApiError(409, 'JOB_STATE_CHANGED', `JOB ${job.jobNumber}: active Start is required.`)
  if (job.ownerEmployeeId !== actor.employeeId) throw new MockApiError(403, 'JOB_OWNER_ONLY', `Only ${job.ownerName}, who started this stage, can complete it.`)
  const lensCount = jobResponse(job, state).lensCount
  if (![okQty, ngQty].every(value => Number.isInteger(value) && value >= 0) || okQty + ngQty !== lensCount) {
    throw new MockApiError(400, 'JOB_QTY_MISMATCH', `JOB ${job.jobNumber}: OK + NG must equal ${lensCount}.`)
  }
  if ((note ?? '').length > MAX_TEXT) throw new MockApiError(400, 'VALIDATION_FAILED', `Note is limited to ${MAX_TEXT} characters.`)
  job.logs.push({ stageId: job.stageId, employeeId: actor.employeeId ?? 0, startedAt: job.startedAt ?? at, finishedAt: at, okQty, ngQty, note })
  const code = stageOf(job.stageId).stageCode
  if (code === 'AR_COAT') job.arCoated = true
  const nextId = job.stageIds[job.stageIds.indexOf(job.stageId) + 1]
  const next = nextId === undefined ? null : stageOf(nextId)
  Object.assign(job, { finishedAt: at, ownerEmployeeId: null, ownerName: null })
  if (code === 'SURFACE') Object.assign(job, { status: 'WAITING_QC', qcGate: 'QC1' })
  else if (!next) Object.assign(job, { status: 'FINISHED', qcGate: null })
  else if (next.stageCode === 'PRINTING_PACKING') Object.assign(job, { status: 'WAITING_QC', qcGate: 'QC2' })
  else Object.assign(job, { status: 'NOT_STARTED', qcGate: null, stageId: next.id, startedAt: null, finishedAt: null })
}

function batchJobs(state: MockState, ids: unknown): MockJob[] {
  if (!Array.isArray(ids) || !ids.length || new Set(ids).size !== ids.length) throw new MockApiError(400, 'BATCH_NOT_ALLOWED', 'Select at least one JOB, each only once.')
  const jobs = ids.map(id => findJob(state, Number(id)))
  const stageId = jobs[0].stageId
  if (!BATCH_STAGES.includes(stageOf(stageId).stageCode) || jobs.some(job => job.stageId !== stageId)) {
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
    jobs.forEach((job, index) => completeJob(state, job, actor, request.items[index].okQty, request.items[index].ngQty, request.note ?? null, at))
    return jobs.map(job => jobResponse(job, state))
  }

  const match = /^\/jobs\/(\d+)\/(start|complete|defect-reports)$/.exec(path)
  if (method !== 'POST' || !match) return undefined
  const job = findJob(state, Number(match[1]))
  switch (match[2]) {
    case 'start':
      requireRole(actor, 'WORKER')
      startJob(state, job, actor, at)
      return jobResponse(job, state)
    case 'complete': {
      requireRole(actor, 'WORKER')
      const request = data as unknown as CompleteJobRequest
      completeJob(state, job, actor, request.okQty, request.ngQty, request.note ?? null, at)
      return jobResponse(job, state)
    }
    default: {
      requireRole(actor, 'WORKER', 'QC')
      const request = data as unknown as DefectReportRequest
      const description = String(request.description ?? '')
      if (!description.trim() || description.length > MAX_TEXT || !request.defectCodeId || !request.responsibleEmployeeId) {
        throw new MockApiError(400, 'VALIDATION_FAILED', 'Description, defect code and responsible worker are required.')
      }
      if (state.defects.some(defect => defect.jobId === job.id)) throw new MockApiError(409, 'DEFECT_ALREADY_OPEN', 'An open defect report already exists.')
      if (!REPORTABLE_JOB.includes(job.status)) throw new MockApiError(409, 'JOB_STATE_CHANGED', 'A defect cannot be reported for this JOB now.')
      const defect: MockDefect = {
        ...request, description: description.trim(), id: Math.max(0, ...state.defects.map(item => item.id)) + 1, jobId: job.id,
        status: 'WAITING_QC_CONFIRMATION', reportedBy: actor.name, reportedAt: at,
      }
      state.defects.push(defect)
      Object.assign(job, { status: 'STOPPED', ownerEmployeeId: null, ownerName: null })
      const response: DefectReportResponse = { id: defect.id, jobId: job.id, status: defect.status, reportedBy: defect.reportedBy, reportedAt: defect.reportedAt }
      return response
    }
  }
}

/** Returns the response data, or undefined when the request is not a production endpoint. */
export function mockProduction(method: string | undefined, path: string, params: URLSearchParams, body: unknown, actor: MockActor): unknown {
  if (method === 'GET' && path === '/catalog/production-stages') return seed.stages
  if (method === 'GET' && path === '/blanks') return suggestedBlanks(Number(params.get('lensId')))
  const parameter = /^\/system-parameters\/([\w-]+)$/.exec(path)
  if (method === 'GET' && parameter) {
    const value = seed.parameters[parameter[1]]
    if (value === undefined) throw new MockApiError(404, 'NOT_FOUND', 'Parameter not found.')
    return { key: parameter[1], value }
  }

  const state = read()
  if (method === 'GET' && path === '/jobs') return listJobs(params, state)
  // Other roles' order screens do not send statusCodes and keep the generic "not implemented" answer.
  if (method === 'GET' && path === '/rx-orders' && params.has('statusCodes')) return list(params, state, actor)

  // Work on a copy so a failed action (e.g. one JOB of a batch) leaves nothing half changed.
  const draft = structuredClone(state)
  const result = path.startsWith('/jobs') ? jobAction(method, path, body, draft, actor) : orderAction(method, path, body, draft, actor)
  if (result !== undefined && method !== 'GET') write(draft)
  return result
}
