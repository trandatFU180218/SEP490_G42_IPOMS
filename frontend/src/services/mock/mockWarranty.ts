import { TECHNICAL_REASON_MIN_LENGTH as MIN_REASON } from '@/constants/productionRules'
import { AXIS_MAX, FINISHED_PROCESSING, REJECTED_AUTO_CLOSE, WARRANTY_TEXT_MAX as MAX_TEXT, factoryDay, onDiopterStep, warrantyEndDate } from '@/constants/warrantyRules'
import type { PageResponse } from '@/types/api'
import type { EyeSide, JobPrescriptionEye } from '@/types/production'
import type {
  LabDecisionRequest,
  LensmeterReading,
  OldLensStatus,
  ProductionMode,
  QcVerificationRequest,
  ReleaseWarrantyRequest,
  UpdateWarrantyRequest,
  WarrantyMedia,
  WarrantyQuoteRequest,
  WarrantyRequestDetail,
  WarrantyRequestRow,
  WarrantyTicketDetail,
  WarrantyTicketItem,
  WarrantyTicketRow,
} from '@/types/warranty'
import { MockApiError, page, requireRole, type MockActor } from './mockShared'
import { DELIVERED_ORDER_SEED, WARRANTY_SEED, WARRANTY_TICKET_SEED, type MockWarrantyRequest, type MockWarrantyTicket } from './mockWarrantySeed'

/**
 * Warranty endpoints for `npm run dev:mock`: tickets and request reception (CS), verification (QC), decision and
 * release (Lab Leader), chargeable price and dealer answer (CS). Mirrors domains/warranty/constants/warrantyPolicy.ts;
 * the backend remains the source of truth. Order and JOB data come from mockProduction.ts through WarrantyHost.
 */

export interface WarrantyJobInfo {
  orderId: number; orderCode: string; itemId: number; jobNumber: string
  lensId: number; lensName: string; coatingName: string; skipArCoat: boolean; prescription: JobPrescriptionEye[]
}
export interface WarrantyOrderInfo { id: number; orderCode: string; status: string; dealerName: string; branchName: string | null; items: WarrantyTicketItem[] }
export interface WarrantyHost {
  jobInfo(jobId: number): WarrantyJobInfo
  order(orderId: number): WarrantyOrderInfo | undefined
  /** Checks the JOB number and blank, creates the warranty JOB (and order) and returns the order code it was created on. */
  release(jobId: number, mode: ProductionMode, jobNumber: string, blankId: number | undefined): string
}
export interface WarrantyState { warranties: MockWarrantyRequest[]; tickets: MockWarrantyTicket[]; deliveries: Record<string, string> }

const SYSTEM = 'System'
const DEFECT_GROUP_MAX = 100
const now = () => new Date().toISOString()
/** CS sees dealer / branch names and the warranty price; factory roles never do (file 00 §2). */
const commercial = (actor: MockActor) => actor.roles.includes('CS')
const finished = (request: MockWarrantyRequest) => request.processingStatus !== null && FINISHED_PROCESSING.includes(request.processingStatus)
const vnd = (amount: number) => `${new Intl.NumberFormat('vi-VN').format(amount)} ₫`

/** Mock standard price of one eye of an item (VND, VAT included); the backend reads the original order's saved price. */
export const standardPrice = (itemId: number) => 850_000 + (itemId % 4) * 120_000

/** MSG-CS-03 */
const changed = () => new MockApiError(409, 'WARRANTY_STATE_CHANGED', 'This warranty request has changed and can no longer be updated. The screen has been refreshed.')
const invalid = (field: string, message: string) => new MockApiError(400, 'VALIDATION_FAILED', message, [{ field, message }])

function log(target: { history: MockWarrantyRequest['history'] }, action: string, by: string, detail: string | null = null, at = now()) {
  target.history.push({ action, detail, by, at })
}

function requiredText(value: unknown, field: string, max = MAX_TEXT): string {
  const text = String(value ?? '').trim()
  if (!text) throw invalid(field, `The ${field} field is required.`)
  if (text.length > max) throw invalid(field, `Exceeds the maximum length of ${max} characters.`)
  return text
}

// ---- State ---------------------------------------------------------------------------------------

/** History of a seeded request, rebuilt from its saved steps. */
function seedHistory(request: MockWarrantyRequest): MockWarrantyRequest['history'] {
  const entries: MockWarrantyRequest['history'] = [{ action: 'submitted', detail: null, by: request.submittedBy, at: request.submittedAt }]
  const review = request.csReview
  if (review) entries.push({ action: review.result === 'ACCEPTED' ? 'accepted' : 'rejected', detail: review.reason, by: review.reviewedBy, at: review.reviewedAt })
  const lens = request.physicalLensRequest
  if (lens) entries.push({ action: 'physicalLensRequested', detail: lens.reason, by: lens.requestedBy, at: lens.requestedAt })
  if (request.qc) entries.push({ action: 'qcVerified', detail: request.qc.conclusion, by: request.qc.verifiedBy, at: request.qc.verifiedAt })
  if (request.decision) entries.push({ action: `decided.${request.decision.result}`, detail: request.decision.reason, by: request.decision.decidedBy, at: request.decision.decidedAt })
  if (request.quote) entries.push({ action: `quoted.${request.quote.pricingType}`, detail: vnd(request.quote.finalAmount), by: request.quote.quotedBy, at: request.quote.quotedAt })
  if (request.quote?.approvedAt) entries.push({ action: 'priceApproved', detail: null, by: request.quote.approvedBy ?? '', at: request.quote.approvedAt })
  if (request.release) entries.push({ action: 'released', detail: `${request.release.orderCode} · ${request.release.jobNumber}`, by: request.release.releasedBy, at: request.release.releasedAt })
  return entries.sort((a, b) => a.at.localeCompare(b.at))
}

export function initialWarrantyState(host: WarrantyHost): WarrantyState {
  const state: WarrantyState = structuredClone({ warranties: WARRANTY_SEED, tickets: WARRANTY_TICKET_SEED, deliveries: {} })
  for (const ticket of state.tickets) {
    state.deliveries[ticket.orderId] = ticket.deliveredAt
    if (!ticket.history.length) log(ticket, 'ticketCreated', ticket.createdBy, null, ticket.createdAt)
  }
  for (const request of state.warranties) request.history = seedHistory(request)
  for (const order of DELIVERED_ORDER_SEED) {
    state.deliveries[order.id] = order.deliveredAt
    if (order.autoTicket) ensureWarrantyTicket(state, host, order.id, order.deliveredAt)
  }
  return state
}

function findRequest(state: WarrantyState, id: number) {
  const request = state.warranties.find(candidate => candidate.id === id)
  if (!request) throw new MockApiError(404, 'NOT_FOUND', 'The record does not exist or you do not have access to it.')
  return request
}

function findTicket(state: WarrantyState, id: number) {
  const ticket = state.tickets.find(candidate => candidate.id === id && !candidate.deleted)
  if (!ticket) throw new MockApiError(404, 'NOT_FOUND', 'The record does not exist or you do not have access to it.')
  return ticket
}

// ---- Responses -----------------------------------------------------------------------------------

function requestRow(request: MockWarrantyRequest, state: WarrantyState, host: WarrantyHost, actor: MockActor): WarrantyRequestRow {
  const job = host.jobInfo(request.jobId)
  const ticket = state.tickets.find(candidate => candidate.id === request.ticketId)
  const order = host.order(job.orderId)
  const showCommercial = commercial(actor)
  return {
    id: request.id, ticketId: request.ticketId, ticketCode: ticket?.ticketCode ?? '—', requestCode: request.requestCode,
    requestStatus: request.requestStatus, processingStatus: request.processingStatus, submittedBy: request.submittedBy, submittedAt: request.submittedAt,
    dealerName: showCommercial ? order?.dealerName ?? null : null, branchName: showCommercial ? order?.branchName ?? null : null,
    orderId: job.orderId, orderCode: job.orderCode, itemId: job.itemId, itemLabel: `${job.lensName} · ${job.coatingName}`,
    defectEyes: request.defectEyes, eyesToRework: request.eyesToRework, defectGroup: request.defectGroup,
    qcRecommendedResult: request.qc?.recommendedResult ?? null, faultAttribution: request.qc?.faultAttribution ?? null,
    oldLensStatus: request.oldLensStatus, repeatClaim: request.repeatClaim, qcVerifiedAt: request.qc?.verifiedAt ?? null,
    originalJobNumber: job.jobNumber, jobRecordedAt: request.jobRecordedAt, warrantyValidUntil: warrantyEndDate(ticket?.deliveredAt ?? request.submittedAt),
    pricing: request.quote ? { type: request.quote.pricingType, preferentialApproval: request.quote.preferentialApproval } : null,
    dealerResponse: request.dealerResponse, decision: request.decision, release: request.release, closure: request.closure,
  }
}

function requestDetail(request: MockWarrantyRequest, state: WarrantyState, host: WarrantyHost, actor: MockActor): WarrantyRequestDetail {
  const job = host.jobInfo(request.jobId)
  const previousRequests = state.warranties
    .filter(other => other.id !== request.id && other.submittedAt < request.submittedAt)
    .filter(other => host.jobInfo(other.jobId).itemId === job.itemId && other.defectEyes.some(eye => request.defectEyes.includes(eye)))
    .map(other => ({ requestCode: other.requestCode, processingStatus: other.processingStatus, eyes: other.defectEyes, decidedAt: other.decision?.decidedAt ?? null }))
  const showCommercial = commercial(actor)
  const basisEyes = request.processingStatus === 'CHARGEABLE' || request.quote ? (request.eyesToRework ?? []).map(eye => ({ eye, standardPrice: standardPrice(job.itemId) })) : []
  return {
    ...requestRow(request, state, host, actor),
    lensId: job.lensId, coatingName: job.coatingName, skipArCoat: job.skipArCoat, prescription: job.prescription,
    description: request.description, media: request.media, csReview: request.csReview, qc: request.qc, physicalLensRequest: request.physicalLensRequest,
    quoteBasis: showCommercial && basisEyes.length ? { eyes: basisEyes, standardTotal: basisEyes.reduce((sum, eye) => sum + eye.standardPrice, 0) } : null,
    quote: showCommercial ? request.quote : null,
    previousRequests,
    // The quoted amount stays with CS; QC and the Lab Leader only see that a price was recorded and its type (GBR-CM-05).
    history: [...request.history].reverse().map(entry => showCommercial || !entry.action.startsWith('quoted.') ? entry : { ...entry, detail: null }),
  }
}

function listRequests(params: URLSearchParams, state: WarrantyState, host: WarrantyHost, actor: MockActor): PageResponse<WarrantyRequestRow> {
  const csv = (name: string) => (params.get(name) ?? '').split(',').filter(Boolean)
  const requestStatuses = csv('requestStatus')
  const processingStatuses = csv('processingStatus')
  const released = params.get('released')
  const ticketId = params.get('ticketId')
  const keyword = (params.get('keyword') ?? '').trim().toLowerCase()
  const rows = state.warranties
    .filter(request => !requestStatuses.length || requestStatuses.includes(request.requestStatus))
    .filter(request => !processingStatuses.length || (request.processingStatus !== null && processingStatuses.includes(request.processingStatus)))
    .filter(request => released === null || String(!!request.release) === released)
    .filter(request => !ticketId || String(request.ticketId) === ticketId)
    .sort((a, b) => a.submittedAt.localeCompare(b.submittedAt))
    .map(request => requestRow(request, state, host, actor))
    .filter(row => !keyword || [row.ticketCode, row.requestCode, row.orderCode, row.originalJobNumber, row.release?.jobNumber ?? ''].some(value => value.toLowerCase().includes(keyword)))
  return page(rows, params)
}

function ticketRow(ticket: MockWarrantyTicket, state: WarrantyState, host: WarrantyHost): WarrantyTicketRow {
  const order = host.order(ticket.orderId)
  const requests = state.warranties.filter(request => request.ticketId === ticket.id)
  return {
    id: ticket.id, ticketCode: ticket.ticketCode, orderId: ticket.orderId, orderCode: order?.orderCode ?? '—',
    dealerName: order?.dealerName ?? '—', branchName: order?.branchName ?? null,
    deliveredAt: ticket.deliveredAt, validUntil: warrantyEndDate(ticket.deliveredAt),
    newRequestCount: requests.filter(request => request.requestStatus === 'SUBMITTED').length,
    hasOngoingRequest: requests.some(request => request.requestStatus === 'ACCEPTED' && !finished(request)),
    createdBy: ticket.createdBy, createdAt: ticket.createdAt,
  }
}

function ticketDetail(ticket: MockWarrantyTicket, state: WarrantyState, host: WarrantyHost, actor: MockActor): WarrantyTicketDetail {
  return {
    ...ticketRow(ticket, state, host),
    items: host.order(ticket.orderId)?.items ?? [],
    requests: state.warranties.filter(request => request.ticketId === ticket.id)
      .sort((a, b) => b.submittedAt.localeCompare(a.submittedAt)).map(request => requestRow(request, state, host, actor)),
    history: [...ticket.history].reverse(),
  }
}

function listTickets(params: URLSearchParams, state: WarrantyState, host: WarrantyHost): PageResponse<WarrantyTicketRow> {
  const keyword = (params.get('keyword') ?? '').trim().toLowerCase()
  const value = (name: string) => params.get(name) ?? ''
  const rows = state.tickets.filter(ticket => !ticket.deleted)
    .sort((a, b) => b.createdAt.localeCompare(a.createdAt))
    .filter(ticket => {
      if (!keyword) return true
      const order = host.order(ticket.orderId)
      return [ticket.ticketCode, order?.orderCode ?? '', ...(order?.items.map(item => item.jobNumber ?? '') ?? [])].some(text => text.toLowerCase().includes(keyword))
    })
    .map(ticket => ticketRow(ticket, state, host))
    .filter(row => (!value('createdFrom') || factoryDay(row.createdAt) >= value('createdFrom')) && (!value('createdTo') || factoryDay(row.createdAt) <= value('createdTo')))
    .filter(row => (!value('validFrom') || row.validUntil >= value('validFrom')) && (!value('validTo') || row.validUntil <= value('validTo')))
    .filter(row => value('hasNew') !== 'true' || row.newRequestCount > 0)
    .filter(row => value('hasOngoing') !== 'true' || row.hasOngoingRequest)
  return page(rows, params)
}

// ---- Tickets (UC-CS-04, 07) ----------------------------------------------------------------------

function createTicket(state: WarrantyState, host: WarrantyHost, orderId: number, by: string, at = now()): MockWarrantyTicket {
  const order = host.order(orderId)
  if (!order) throw new MockApiError(404, 'NOT_FOUND', 'The record does not exist or you do not have access to it.')
  if (order.status !== 'SUCCESS_DELIVERY') throw new MockApiError(409, 'ORDER_STATUS_CHANGED', `The order status has changed to ${order.status}. The screen has been refreshed.`)
  if (state.tickets.some(ticket => ticket.orderId === orderId && !ticket.deleted)) throw new MockApiError(409, 'WARRANTY_TICKET_EXISTS', 'A warranty ticket already exists for this order.')
  const deliveredAt = state.deliveries[orderId]
  if (!deliveredAt) throw new MockApiError(409, 'ORDER_STATUS_CHANGED', 'The delivered date of this order is not recorded.')
  const base = `TK-${String(orderId).padStart(4, '0')}`
  const taken = state.tickets.filter(ticket => ticket.ticketCode.startsWith(base)).length
  const ticket: MockWarrantyTicket = {
    id: Math.max(0, ...state.tickets.map(candidate => candidate.id)) + 1, ticketCode: taken ? `${base}-${taken + 1}` : base,
    orderId, deliveredAt, createdBy: by, createdAt: at, deleted: null, history: [],
  }
  log(ticket, 'ticketCreated', by, null, at)
  state.tickets.push(ticket)
  return ticket
}

/** Success Delivery: the system creates the ticket of the order when it has none [Đề xuất 09/11]. Call it when UC-CS-03 records a delivery. */
export function ensureWarrantyTicket(state: WarrantyState, host: WarrantyHost, orderId: number, deliveredAt: string) {
  state.deliveries[orderId] = deliveredAt
  if (!state.tickets.some(ticket => ticket.orderId === orderId && !ticket.deleted)) createTicket(state, host, orderId, SYSTEM, deliveredAt)
}

function deleteTicket(ticket: MockWarrantyTicket, body: unknown, state: WarrantyState, actor: MockActor) {
  const reason = requiredText((body as { reason?: string } | null)?.reason, 'reason')
  if (state.warranties.some(request => request.ticketId === ticket.id)) throw new MockApiError(409, 'WARRANTY_TICKET_HAS_REQUESTS', 'This ticket has warranty requests and cannot be deleted.')
  ticket.deleted = { reason, by: actor.name, at: now() }
  log(ticket, 'ticketDeleted', actor.name, reason)
}

// ---- CS: reception, claim corrections, old lens, chargeable price (UC-CS-06, 11, 14) --------------

function accept(request: MockWarrantyRequest, _body: unknown, _state: WarrantyState, _host: WarrantyHost, actor: MockActor) {
  if (request.requestStatus !== 'SUBMITTED') throw changed()
  Object.assign(request, { requestStatus: 'ACCEPTED', processingStatus: 'AWAITING_QC', csReview: { result: 'ACCEPTED', reason: null, reviewedBy: actor.name, reviewedAt: now() } })
  log(request, 'accepted', actor.name)
}

function reject(request: MockWarrantyRequest, body: unknown, _state: WarrantyState, _host: WarrantyHost, actor: MockActor) {
  if (request.requestStatus !== 'SUBMITTED') throw changed()
  const reason = requiredText((body as { reason?: string }).reason, 'reason')
  Object.assign(request, { requestStatus: 'REJECTED_BY_CS', csReview: { result: 'REJECTED', reason, reviewedBy: actor.name, reviewedAt: now() } })
  log(request, 'rejected', actor.name, reason)
}

const MEDIA_URL = /^data:(image|video)\//

function updateRequest(request: MockWarrantyRequest, body: unknown, host: WarrantyHost, actor: MockActor) {
  const data = (body ?? {}) as UpdateWarrantyRequest
  const submitted = request.requestStatus === 'SUBMITTED'
  const awaitingQc = request.requestStatus === 'ACCEPTED' && request.processingStatus === 'AWAITING_QC' && !request.qc
  if (!submitted && !awaitingQc) throw changed()
  const fields: string[] = []
  if (submitted && data.defectEyes) {
    const covered = host.jobInfo(request.jobId).prescription.filter(eye => eye.quantity > 0).map(eye => eye.eye)
    const eyes = [...new Set(data.defectEyes)] as EyeSide[]
    if (!eyes.length || eyes.some(eye => !covered.includes(eye))) throw invalid('defectEyes', 'Select at least one eye of the covered item.')
    if (eyes.join() !== request.defectEyes.join()) { request.defectEyes = eyes; fields.push('defectEyes') }
  }
  if (submitted && data.defectGroup !== undefined) {
    const group = requiredText(data.defectGroup, 'defectGroup', DEFECT_GROUP_MAX)
    if (group !== request.defectGroup) { request.defectGroup = group; fields.push('defectGroup') }
  }
  if (data.description !== undefined) {
    const description = requiredText(data.description, 'description')
    if (description !== request.description) { request.description = description; fields.push('description') }
  }
  let media: WarrantyMedia[] = request.media
  if (submitted && data.removeMediaIds?.length) media = media.filter(item => !data.removeMediaIds?.includes(item.id))
  for (const item of data.addMedia ?? []) {
    if (!['IMAGE', 'VIDEO'].includes(item.type) || !MEDIA_URL.test(item.url)) throw invalid('media', 'Photo or video is not in a valid format.')
  }
  const nextId = Math.max(0, ...request.media.map(item => item.id)) + 1
  media = [...media, ...(data.addMedia ?? []).map((item, index) => ({ id: nextId + index, type: item.type, url: item.url }))]
  if (!media.length) throw invalid('media', 'The photo or video field is required.')
  if (media.length !== request.media.length || media.some((item, index) => item.id !== request.media[index]?.id)) fields.push('media')
  request.media = media
  if (fields.length) log(request, 'updated', actor.name, fields.join(', '))
}

function oldLensStatus(request: MockWarrantyRequest, body: unknown, _state: WarrantyState, _host: WarrantyHost, actor: MockActor) {
  const status = (body as { status?: OldLensStatus }).status
  const open = request.requestStatus === 'SUBMITTED' || (request.requestStatus === 'ACCEPTED' && !finished(request))
  const next: OldLensStatus[] = !open || request.oldLensStatus === 'RECEIVED_AT_LAB' ? [] : request.oldLensStatus === 'SENT_BACK' ? ['RECEIVED_AT_LAB'] : ['SENT_BACK', 'RECEIVED_AT_LAB']
  if (!status || !next.includes(status)) throw changed()
  request.oldLensStatus = status
  log(request, `oldLens.${status}`, actor.name)
}

function chargeableOpen(request: MockWarrantyRequest) {
  return request.requestStatus === 'ACCEPTED' && request.processingStatus === 'CHARGEABLE' && !request.release
}

function quote(request: MockWarrantyRequest, body: unknown, _state: WarrantyState, host: WarrantyHost, actor: MockActor) {
  if (!chargeableOpen(request)) throw changed()
  const data = (body ?? {}) as WarrantyQuoteRequest
  const itemId = host.jobInfo(request.jobId).itemId
  const eyes = (request.eyesToRework ?? []).map(eye => ({ eye, standardPrice: standardPrice(itemId) }))
  const standardTotal = eyes.reduce((sum, eye) => sum + eye.standardPrice, 0)
  if (!eyes.length) throw new MockApiError(400, 'VALIDATION_FAILED', 'The standard price cannot be calculated.')
  let discountPercent: number | null = null
  let finalAmount = standardTotal
  if (data.pricingType === 'PREFERENTIAL') {
    const byPercent = data.discountPercent !== undefined && data.discountPercent !== null
    const byAmount = data.finalAmount !== undefined && data.finalAmount !== null
    if (byPercent === byAmount) throw invalid('value', 'Enter a discount percentage or a final amount.')
    if (byPercent) {
      if (!(Number(data.discountPercent) > 0 && Number(data.discountPercent) < 100)) throw invalid('value', 'The discount must be between 0 and 100%.')
      discountPercent = Number(data.discountPercent)
      finalAmount = Math.round(standardTotal * (1 - discountPercent / 100))
    } else {
      finalAmount = Math.round(Number(data.finalAmount))
      if (!(finalAmount >= 0 && finalAmount < standardTotal)) throw invalid('value', 'The preferential price must be lower than the standard price.')
    }
  } else if (data.pricingType !== 'STANDARD') throw invalid('pricingType', 'Select a pricing method.')
  // A new price cancels the earlier dealer agreement; a preferential one is approved again (UC-CS-14 step 5.2).
  request.quote = {
    pricingType: data.pricingType, eyes, standardTotal, discountPercent, finalAmount,
    preferentialApproval: data.pricingType === 'PREFERENTIAL' ? 'PENDING' : null, approvedBy: null, approvedAt: null, quotedBy: actor.name, quotedAt: now(),
  }
  request.dealerResponse = 'PENDING'
  log(request, `quoted.${data.pricingType}`, actor.name, vnd(finalAmount))
}

function dealerResponse(request: MockWarrantyRequest, body: unknown, _state: WarrantyState, _host: WarrantyHost, actor: MockActor) {
  if (!chargeableOpen(request)) throw changed()
  const response = (body as { response?: string }).response
  if (response !== 'AGREED' && response !== 'DECLINED') throw invalid('response', 'Select the dealer response.')
  const final = request.quote && (request.quote.pricingType === 'STANDARD' || request.quote.preferentialApproval === 'APPROVED')
  if (!final) throw new MockApiError(409, 'PRICE_NOT_APPROVED', 'The preferential price is pending approval or was rejected.')
  request.dealerResponse = response
  if (response === 'DECLINED') {
    request.processingStatus = 'CLOSED'
    request.closure = { outcome: 'DEALER_DECLINED', closedAt: now() }
  }
  log(request, `dealerResponse.${response}`, actor.name)
}

// ---- QC (UC-QC-05) -------------------------------------------------------------------------------

function awaitingQc(request: MockWarrantyRequest) {
  return request.requestStatus === 'ACCEPTED' && request.processingStatus === 'AWAITING_QC'
}

function readingValid(reading: LensmeterReading) {
  const step = (value: number | null) => value === null || (Number.isFinite(value) && onDiopterStep(value))
  const axisOk = reading.axis === null || (Number.isInteger(reading.axis) && reading.axis >= 0 && reading.axis <= AXIS_MAX)
  return reading.sph !== null && step(reading.sph) && step(reading.cyl) && axisOk
    && !(reading.cyl !== null && reading.cyl !== 0 && reading.axis === null) && (reading.add === null || (reading.add >= 0 && step(reading.add)))
}

function qcVerification(request: MockWarrantyRequest, body: unknown, _state: WarrantyState, _host: WarrantyHost, actor: MockActor) {
  if (!awaitingQc(request)) throw new MockApiError(409, 'WARRANTY_STATE_CHANGED', 'This request is no longer waiting for QC verification.')
  const data = (body ?? {}) as QcVerificationRequest
  if (!['PHYSICAL', 'REMOTE'].includes(data.inspectionMode) || !['COATING_PEELING', 'DECENTRATION_WRONG_POWER', 'BLANK_DEFECT', 'COLOUR_CHANGE'].includes(data.symptomGroup)
    || !['FACTORY', 'CUSTOMER_USE'].includes(data.faultAttribution) || !['FREE', 'CHARGEABLE', 'REJECTED'].includes(data.recommendedResult)) {
    throw invalid('form', 'Complete the verification result.')
  }
  const conclusion = String(data.conclusion ?? '').trim()
  const measurements = data.inspectionMode === 'REMOTE' ? [] : (data.measurements ?? []).filter(reading => request.defectEyes.includes(reading.eye))
  const measured = data.inspectionMode === 'REMOTE' || (request.defectEyes.every(eye => measurements.some(reading => reading.eye === eye)) && measurements.every(readingValid))
  if (conclusion.length < MIN_REASON || !measured) {
    throw new MockApiError(400, 'WARRANTY_VERIFICATION_INCOMPLETE', 'Enter the measured lensmeter values and a technical conclusion of at least 20 characters.',
      [{ field: measured ? 'conclusion' : 'measurements', message: 'Incomplete.' }])
  }
  if (conclusion.length > MAX_TEXT) throw invalid('conclusion', `Exceeds the maximum length of ${MAX_TEXT} characters.`)
  request.qc = {
    inspectionMode: data.inspectionMode, symptomGroup: data.symptomGroup, faultAttribution: data.faultAttribution, recommendedResult: data.recommendedResult,
    measurements, conclusion, verifiedBy: actor.name, verifiedAt: now(),
  }
  request.processingStatus = 'AWAITING_LAB_DECISION'
  log(request, 'qcVerified', actor.name, conclusion)
}

function requestPhysicalLens(request: MockWarrantyRequest, body: unknown, _state: WarrantyState, _host: WarrantyHost, actor: MockActor) {
  if (!awaitingQc(request)) throw new MockApiError(409, 'WARRANTY_STATE_CHANGED', 'This request is no longer waiting for QC verification.')
  if (request.oldLensStatus !== 'NOT_REQUIRED') throw new MockApiError(409, 'OLD_LENS_ALREADY_REQUESTED', 'The old lens has already been requested or received.')
  const reason = requiredText((body as { reason?: string }).reason, 'reason')
  request.oldLensStatus = 'WAITING_RETURN'
  request.physicalLensRequest = { reason, requestedBy: actor.name, requestedAt: now() }
  // The backend notifies CS, who asks the dealer to send the lens.
  log(request, 'physicalLensRequested', actor.name, reason)
}

// ---- Lab Leader (UC-LL-12) -----------------------------------------------------------------------

/** Mirrors canDecide / canApproveFree / decisionErrors in warrantyPolicy.ts. Rejected stays REJECTED unless REJECTED_AUTO_CLOSE (PENDING). */
function labDecision(request: MockWarrantyRequest, body: unknown, _state: WarrantyState, _host: WarrantyHost, actor: MockActor) {
  if (request.processingStatus !== 'AWAITING_LAB_DECISION') throw new MockApiError(409, 'WARRANTY_STATE_CHANGED', `${request.requestCode} has already been decided.`)
  const data = (body ?? {}) as LabDecisionRequest
  const reason = (data.reason ?? '').trim() || null
  const note = (data.note ?? '').trim() || null
  const status = ({ FREE: 'APPROVED_FREE', CHARGEABLE: 'CHARGEABLE', REJECTED: REJECTED_AUTO_CLOSE ? 'CLOSED' : 'REJECTED' } as const)[data.result]
  if (!status) throw invalid('result', 'Select a result.')
  if (data.result === 'FREE' && request.repeatClaim && request.oldLensStatus !== 'RECEIVED_AT_LAB') {
    throw new MockApiError(400, 'OLD_LENS_REQUIRED', 'Repeat claim: the old lens must be received at the lab before a free Rework.')
  }
  const eyes = data.result === 'REJECTED' ? [] : [...new Set(data.eyes ?? [])]
  if (data.result !== 'REJECTED' && (!eyes.length || eyes.some(eye => !request.defectEyes.includes(eye)))) throw invalid('eyes', 'Select at least one eye of the request.')
  if (data.result === 'REJECTED' && (reason?.length ?? 0) < MIN_REASON) {
    throw invalid('reason', `Reason must be at least ${MIN_REASON} characters (currently ${reason?.length ?? 0}).`)
  }
  if ((reason?.length ?? 0) > MAX_TEXT || (note?.length ?? 0) > MAX_TEXT) throw invalid('reason', `At most ${MAX_TEXT} characters.`)
  const at = now()
  Object.assign(request, {
    processingStatus: status, eyesToRework: data.result === 'REJECTED' ? null : eyes,
    // Chargeable: CS quotes per eye next (UC-CS-14).
    quote: null, dealerResponse: null,
    decision: { result: data.result, reason, note, decidedBy: actor.name, decidedAt: at },
    closure: data.result === 'REJECTED' && REJECTED_AUTO_CLOSE ? { outcome: 'LAB_REJECTED', closedAt: at } : null,
  })
  log(request, `decided.${data.result}`, actor.name, reason)
}

/** Mirrors canRelease / releaseModes in warrantyPolicy.ts. */
function release(request: MockWarrantyRequest, body: unknown, _state: WarrantyState, host: WarrantyHost, actor: MockActor) {
  if (request.release) throw new MockApiError(409, 'WARRANTY_STATE_CHANGED', `${request.requestCode} was already released.`)
  const free = request.processingStatus === 'APPROVED_FREE'
  const priceFinal = request.quote?.pricingType === 'STANDARD' || request.quote?.preferentialApproval === 'APPROVED'
  if (!free && !(request.processingStatus === 'CHARGEABLE' && request.dealerResponse === 'AGREED' && priceFinal)) {
    throw new MockApiError(409, 'WARRANTY_NOT_RELEASABLE', 'Waiting for the dealer to agree and for the final price.')
  }
  const data = (body ?? {}) as ReleaseWarrantyRequest
  const modes: ProductionMode[] = free ? ['REUSE_ORIGINAL', 'NEW_BH_ORDER'] : ['NEW_CHARGEABLE_ORDER']
  if (!modes.includes(data.productionMode)) throw invalid('productionMode', 'Select a production mode.')
  const jobNumber = (data.lenswareJob ?? '').trim().toUpperCase()
  if (!jobNumber) throw invalid('lenswareJob', 'LensWare JOB number is required.')
  const orderCode = host.release(request.jobId, data.productionMode, jobNumber, data.blankId)
  request.release = { productionMode: data.productionMode, orderCode, jobNumber, releasedBy: actor.name, releasedAt: now() }
  log(request, 'released', actor.name, `${orderCode} · ${jobNumber}`)
}

// ---- Routes --------------------------------------------------------------------------------------

type Action = (request: MockWarrantyRequest, body: unknown, state: WarrantyState, host: WarrantyHost, actor: MockActor) => void
const ACTIONS: Record<string, { role: string; run: Action }> = {
  'POST accept': { role: 'CS', run: accept },
  'POST reject': { role: 'CS', run: reject },
  'PUT old-lens-status': { role: 'CS', run: oldLensStatus },
  'POST quote': { role: 'CS', run: quote },
  'POST dealer-response': { role: 'CS', run: dealerResponse },
  'POST qc-verification': { role: 'QC', run: qcVerification },
  'POST request-physical-lens': { role: 'QC', run: requestPhysicalLens },
  'POST lab-decision': { role: 'LAB_LEAD', run: labDecision },
  'POST release': { role: 'LAB_LEAD', run: release },
}
const READERS = ['LAB_LEAD', 'QC', 'CS']

/** Returns the response data, or undefined when the request is not a warranty endpoint. Writes change `state` in place. */
export function mockWarranty(method: string | undefined, path: string, params: URLSearchParams, body: unknown, state: WarrantyState, host: WarrantyHost, actor: MockActor): unknown {
  if (path === '/warranty-requests' && method === 'GET') { requireRole(actor, ...READERS); return listRequests(params, state, host, actor) }
  const requestPath = /^\/warranty-requests\/(\d+)$/.exec(path)
  if (requestPath && method === 'GET') { requireRole(actor, ...READERS); return requestDetail(findRequest(state, Number(requestPath[1])), state, host, actor) }
  if (requestPath && method === 'PUT') {
    requireRole(actor, 'CS')
    const request = findRequest(state, Number(requestPath[1]))
    updateRequest(request, body, host, actor)
    return requestDetail(request, state, host, actor)
  }
  const actionPath = /^\/warranty-requests\/(\d+)\/([\w-]+)$/.exec(path)
  const action = actionPath ? ACTIONS[`${method} ${actionPath[2]}`] : undefined
  if (actionPath && action) {
    requireRole(actor, action.role)
    const request = findRequest(state, Number(actionPath[1]))
    action.run(request, body ?? {}, state, host, actor)
    return requestDetail(request, state, host, actor)
  }

  if (path === '/warranty-tickets' && method === 'GET') { requireRole(actor, 'CS'); return listTickets(params, state, host) }
  const ticketPath = /^\/warranty-tickets\/(\d+)$/.exec(path)
  if (ticketPath && method === 'GET') { requireRole(actor, 'CS'); return ticketDetail(findTicket(state, Number(ticketPath[1])), state, host, actor) }
  if (ticketPath && method === 'DELETE') { requireRole(actor, 'CS'); deleteTicket(findTicket(state, Number(ticketPath[1])), body, state, actor); return null }
  const createPath = /^\/rx-orders\/(\d+)\/warranty-tickets$/.exec(path)
  if (createPath && method === 'POST') { requireRole(actor, 'CS'); return ticketDetail(createTicket(state, host, Number(createPath[1]), actor.name), state, host, actor) }
  return undefined
}
