import { isWarrantyOrderCode } from '@/constants/orderCode'
import { REWORK_REUSE_ORIGINAL_DAYS, TECHNICAL_REASON_MIN_LENGTH as MIN_REASON } from '@/constants/productionRules'
import {
  AUTO_CREATE_TICKET_ON_SUCCESS_DELIVERY, AXIS_MAX, CHARGEABLE_ORDER_CREATED_AT, CLOSE_ON_REWORK_DELIVERED, CS_CAN_SEE_DEALER_CONTACT, FAULT_ATTRIBUTIONS, FINISHED_PROCESSING,
  INSPECTION_MODES, SYMPTOM_GROUPS, WARRANTY_RESULTS, repeatClaimBlocksFree,
  WARRANTY_TEXT_MAX as MAX_TEXT, DEFECT_GROUP_CODES, eyesOfWarrantyEye, warrantyEyeOf, factoryDay, onDiopterStep, warrantyEndDate, warrantyFinalPrice,
} from '@/constants/warrantyRules'
import type { PageResponse } from '@/types/api'
import type { JobPrescriptionEye } from '@/types/production'
import type {
  LensmeterReading,
  OldLensStatus,
  ProductionMode,
  QcVerificationRequest,
  ReleaseWarrantyRequest,
  UpdateWarrantyRequestDto as UpdateWarrantyRequest,
  WarrantyMedia,
  WarrantyRequestDetailDto as WarrantyRequestDetail,
  WarrantyRequestRowDto as WarrantyRequestRow,
  DefectGroupCode,
  WarrantyEye,
  WarrantyTicketDetailDto as WarrantyTicketDetail,
  WarrantyTicketItem,
  WarrantyTicketRow,
} from '@/types/warranty'
import { salesDiscountMax } from '@/constants/orderRules'
import { MockApiError, page, requireRole, type MockActor } from './mockShared'
import { DELIVERED_ORDER_SEED, WARRANTY_SEED, WARRANTY_TICKET_SEED, type MockWarrantyRequest, type MockWarrantyTicket } from './mockWarrantySeed'
import { factoryDateTime, factoryYearMonth } from '@/constants/dateRules'

/**
 * Warranty endpoints for `npm run dev:mock`: tickets and request reception (CS), verification with the final result (QC),
 * chargeable price and dealer answer (CS), approval for production (Lab Leader), closing when the rework is delivered. Mirrors domains/warranty/constants/warrantyPolicy.ts;
 * the backend remains the source of truth. Order and JOB data come from mockProduction.ts through WarrantyHost.
 */

export interface WarrantyJobInfo {
  orderId: number; orderCode: string; itemId: number; jobNumber: string
  lensId: number; lensName: string; coatingName: string; hasArCoat: boolean; prescription: JobPrescriptionEye[]
  /** Saved amount of the whole order line (VND): pairs at the pair price, the rest at the single price. */
  unitPrice: number
}
export interface WarrantyOrderInfo { id: number; orderCode: string; status: string; dealerName: string; branchName: string | null; items: WarrantyTicketItem[] }
export interface WarrantyHost {
  jobInfo(jobId: number): WarrantyJobInfo
  order(orderId: number): WarrantyOrderInfo | undefined
  /** First JOB of an item of the order (the claim points to it). */
  jobOfItem(orderId: number, itemId: number): number | undefined
  /**
   * Checks the JOB number and blank, creates the warranty JOB (and order) and returns the order code it was created on.
   * `total`: frozen total of a new chargeable order (final price); ignored for "-BH" (0) and REUSE_ORIGINAL (no new order).
   */
  release(jobId: number, mode: ProductionMode, jobNumber: string, blankId: number | undefined, total: number): string
  /** The order is in the data scope of a Sales / dealer account (GBR-CM-23). */
  inScope(orderId: number, actor: MockActor): boolean
  /** Successful delivery date of the order, if recorded. */
  deliveredAt(orderId: number): string | null
}
export interface WarrantyState { warranties: MockWarrantyRequest[]; tickets: MockWarrantyTicket[]; deliveries: Record<string, string> }

const SYSTEM = 'System'
/** defect_group code G1–G8 (DB V11); anything else is a 400. */
const defectGroupOf = (value: unknown): DefectGroupCode => {
  if (!DEFECT_GROUP_CODES.includes(value as DefectGroupCode)) throw invalid('defectGroup', 'Select a defect group.')
  return value as DefectGroupCode
}
const now = () => factoryDateTime()
/** Only CS sees the warranty price; factory roles never do (GBR-CM-05). */
const commercial = (actor: MockActor) => actor.roles.includes('CS')
/** Dealer / branch names for CS to contact the dealer (CS_CAN_SEE_DEALER_CONTACT, PENDING). */
const dealerContact = (actor: MockActor) => commercial(actor) && CS_CAN_SEE_DEALER_CONTACT
const finalPrice = (request: MockWarrantyRequest) => warrantyFinalPrice(request.quote?.standardTotal ?? null, request.preferential)
const finished = (request: MockWarrantyRequest) => request.processingStatus !== null && FINISHED_PROCESSING.includes(request.processingStatus)
/** History actions whose detail is an amount (hidden from factory roles). */
const PRICE_ACTIONS = /^(quoted\.|preferentialProposed$)/
const vnd = (amount: number) => `${new Intl.NumberFormat('vi-VN').format(amount)} ₫`

/**
 * Standard price of one eye to rework = saved line amount of the original order ÷ number of lenses on the line.
 * PENDING: BE xác nhận cách chia (order_item.unit_price là giá cả dòng; chưa có giá riêng từng mắt).
 */
export const standardPrice = (job: WarrantyJobInfo) => {
  const lenses = job.prescription.reduce((sum, eye) => sum + eye.quantity, 0)
  return lenses ? Math.round(job.unitPrice / lenses) : 0
}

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
  if (request.qc) entries.push({ action: 'qcVerified', detail: request.qc.conclusion, by: request.qc.verifiedBy, at: request.qc.verifiedAt },
    { action: `qcResult.${request.qc.result}`, detail: request.qc.rejectReason, by: request.qc.verifiedBy, at: request.qc.verifiedAt })
  if (request.quote) entries.push({ action: 'quoted.STANDARD', detail: vnd(request.quote.standardTotal), by: request.quote.quotedBy, at: request.quote.quotedAt })
  const proposal = request.preferential
  if (proposal) entries.push({ action: 'preferentialProposed', detail: vnd(proposal.proposedAmount), by: proposal.proposedBy, at: proposal.proposedAt })
  if (proposal?.approvedAt) entries.push({ action: proposal.approval === 'REJECTED' ? 'priceRejected' : 'priceApproved', detail: null, by: proposal.approvedBy ?? '', at: proposal.approvedAt })
  if (request.closure?.outcome === 'REWORK_DELIVERED') entries.push({ action: 'reworkDelivered', detail: null, by: 'System', at: request.closure.closedAt })
  if (request.release) entries.push({ action: 'approvedForProduction', detail: `${request.release.orderCode} · ${request.release.jobNumber}`, by: request.release.releasedBy, at: request.release.releasedAt })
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
  if (!request) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
  return request
}

function findTicket(state: WarrantyState, id: number) {
  const ticket = state.tickets.find(candidate => candidate.id === id && !candidate.deleted)
  if (!ticket) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
  return ticket
}

// ---- Responses -----------------------------------------------------------------------------------

function requestRow(request: MockWarrantyRequest, state: WarrantyState, host: WarrantyHost, actor: MockActor): WarrantyRequestRow {
  const job = host.jobInfo(request.jobId)
  const ticket = state.tickets.find(candidate => candidate.id === request.ticketId)
  const order = host.order(job.orderId)
  return {
    id: request.id, ticketId: request.ticketId, ticketCode: ticket?.ticketCode ?? '-', requestCode: request.requestCode,
    requestStatus: request.requestStatus, processingStatus: request.processingStatus, submittedBy: request.submittedBy, submittedAt: request.submittedAt,
    dealerName: dealerContact(actor) ? order?.dealerName ?? null : null, branchName: dealerContact(actor) ? order?.branchName ?? null : null,
    orderId: job.orderId, orderCode: job.orderCode, itemId: job.itemId, itemLabel: `${job.lensName} · ${job.coatingName}`,
    eye: warrantyEyeOf(request.defectEyes), eyesToRework: request.eyesToRework, defectGroup: request.defectGroup,
    qcResult: request.qc?.result ?? null, faultAttribution: request.qc?.faultAttribution ?? null,
    oldLensStatus: request.oldLensStatus, repeatClaim: request.repeatClaim, qcVerifiedAt: request.qc?.verifiedAt ?? null,
    originalJobNumber: job.jobNumber, jobRecordedAt: request.jobRecordedAt, warrantyValidUntil: warrantyEndDate(ticket?.deliveredAt ?? request.submittedAt),
    pricing: request.quote || request.preferential
      ? { type: request.preferential ? 'PREFERENTIAL' : 'STANDARD', preferentialApproval: request.preferential?.approval ?? null, recorded: !!request.quote }
      : null,
    dealerResponse: request.dealerResponse, release: request.release, closure: request.closure, warrantyOrder: request.warrantyOrder ?? null,
  }
}

function requestDetail(request: MockWarrantyRequest, state: WarrantyState, host: WarrantyHost, actor: MockActor): WarrantyRequestDetail {
  const job = host.jobInfo(request.jobId)
  const previousRequests = state.warranties
    .filter(other => other.id !== request.id && other.submittedAt < request.submittedAt)
    .filter(other => host.jobInfo(other.jobId).itemId === job.itemId && other.defectEyes.some(eye => request.defectEyes.includes(eye)))
    .map(other => ({ requestCode: other.requestCode, processingStatus: other.processingStatus, eyes: other.defectEyes, decidedAt: other.qc?.verifiedAt ?? null }))
  const showCommercial = commercial(actor)
  const basisEyes = request.processingStatus === 'CHARGEABLE' || request.quote ? (request.eyesToRework ?? []).map(eye => ({ eye, standardPrice: standardPrice(job) })) : []
  return {
    ...requestRow(request, state, host, actor),
    lensId: job.lensId, coatingName: job.coatingName, hasArCoat: job.hasArCoat, prescription: job.prescription,
    description: request.description, supplements: request.supplements, media: request.media, csReview: request.csReview, qc: request.qc, physicalLensRequest: request.physicalLensRequest,
    quoteBasis: showCommercial && basisEyes.length ? { eyes: basisEyes, standardTotal: basisEyes.reduce((sum, eye) => sum + eye.standardPrice, 0) } : null,
    quote: showCommercial ? request.quote : null,
    preferentialProposal: showCommercial ? request.preferential : null,
    finalAmount: showCommercial ? finalPrice(request) : null,
    previousRequests,
    // The quoted amount stays with CS; QC and the Lab Leader only see that a price was recorded and its type (GBR-CM-05).
    history: [...request.history].reverse().map(entry => showCommercial || !PRICE_ACTIONS.test(entry.action) ? entry : { ...entry, detail: null }),
  }
}

// Requesters (Sales / Dealer / Branch, UC-SL-11/16): own scope only, no internal QC data (GBR-SL-35).
const requester = (actor: MockActor) => actor.roles.includes('SALES') || actor.roles.includes('DEALER')
function visibleTo(request: MockWarrantyRequest, host: WarrantyHost, actor: MockActor) {
  return !requester(actor) || host.inScope(host.jobInfo(request.jobId).orderId, actor)
}
/** Requester view (GBR-SL-35): read only, no lensmeter measurements, no internal history or earlier requests. */
function requesterDetail(detail: WarrantyRequestDetail): WarrantyRequestDetail {
  return { ...detail, qc: detail.qc ? { ...detail.qc, measurements: [], conclusion: '' } : null, history: [], previousRequests: [], supplements: [] }
}

function listRequests(params: URLSearchParams, state: WarrantyState, host: WarrantyHost, actor: MockActor): PageResponse<WarrantyRequestRow> {
  const csv = (name: string) => (params.get(name) ?? '').split(',').filter(Boolean)
  const requestStatuses = csv('requestStatus')
  const processingStatuses = csv('processingStatus')
  const released = params.get('released')
  const productionReady = params.get('productionReady') === 'true'
  const ticketId = params.get('ticketId')
  const orderId = params.get('orderId')
  const keyword = (params.get('keyword') ?? '').trim().toLowerCase()
  const rows = state.warranties
    .filter(request => !requestStatuses.length || requestStatuses.includes(request.requestStatus))
    .filter(request => !processingStatuses.length || (request.processingStatus !== null && processingStatuses.includes(request.processingStatus)))
    .filter(request => released === null || String(!!request.release) === released)
    .filter(request => !ticketId || String(request.ticketId) === ticketId)
    .filter(request => !orderId || String(host.jobInfo(request.jobId).orderId) === orderId)
    .filter(request => visibleTo(request, host, actor))
    .sort((a, b) => a.submittedAt.localeCompare(b.submittedAt))
    .map(request => requestRow(request, state, host, actor))
    .filter(row => !productionReady || productionApprovable(row))
    .filter(row => !keyword || [row.ticketCode, row.requestCode, row.orderCode, row.originalJobNumber, row.release?.jobNumber ?? ''].some(value => value.toLowerCase().includes(keyword)))
  return page(rows, params)
}

function ticketRow(ticket: MockWarrantyTicket, state: WarrantyState, host: WarrantyHost): WarrantyTicketRow {
  const order = host.order(ticket.orderId)
  const requests = state.warranties.filter(request => request.ticketId === ticket.id)
  return {
    id: ticket.id, ticketCode: ticket.ticketCode, orderId: ticket.orderId, orderCode: order?.orderCode ?? '-',
    dealerName: CS_CAN_SEE_DEALER_CONTACT ? order?.dealerName ?? '-' : '-', branchName: CS_CAN_SEE_DEALER_CONTACT ? order?.branchName ?? null : null,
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
  if (!order) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
  if (order.status !== 'SUCCESS_DELIVERY') throw new MockApiError(409, 'ORDER_STATE_CHANGED', `The order status has changed to ${order.status}. The screen has been refreshed.`)
  if (state.tickets.some(ticket => ticket.orderId === orderId && !ticket.deleted)) throw new MockApiError(409, 'WARRANTY_TICKET_EXISTS', 'A warranty ticket already exists for this order.')
  const deliveredAt = state.deliveries[orderId]
  if (!deliveredAt) throw new MockApiError(409, 'ORDER_STATE_CHANGED', 'The delivered date of this order is not recorded.')
  // warranty_ticket.ticket_code WT-YYMM-Seq (DB V11 CHECK, code_sequence WT per month).
  const prefix = `WT-${factoryYearMonth(at)}-`
  const seq = Math.max(0, ...state.tickets.filter(ticket => ticket.ticketCode.startsWith(prefix)).map(ticket => Number(ticket.ticketCode.slice(prefix.length)) || 0)) + 1
  const ticket: MockWarrantyTicket = {
    id: Math.max(0, ...state.tickets.map(candidate => candidate.id)) + 1, ticketCode: `${prefix}${String(seq).padStart(3, '0')}`,
    orderId, deliveredAt, createdBy: by, createdAt: at, deleted: null, history: [],
  }
  log(ticket, 'ticketCreated', by, null, at)
  state.tickets.push(ticket)
  return ticket
}

/** Success Delivery: the system creates the ticket of the order when it has none (AUTO_CREATE_TICKET_ON_SUCCESS_DELIVERY, PENDING). Call it when UC-CS-03 records a delivery. */
export function ensureWarrantyTicket(state: WarrantyState, host: WarrantyHost, orderId: number, deliveredAt: string) {
  state.deliveries[orderId] = deliveredAt
  if (!AUTO_CREATE_TICKET_ON_SUCCESS_DELIVERY) return
  // No ticket for a warranty Rework order ("-BH") (mục A3).
  const code = host.order(orderId)?.orderCode
  if (!code || isWarrantyOrderCode(code)) return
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
  // BE 20d264d: RejectClaimRequest { rejectReason }.
  const reason = requiredText((body as { rejectReason?: string; reason?: string }).rejectReason ?? (body as { reason?: string }).reason, 'reason')
  Object.assign(request, { requestStatus: 'REJECTED_BY_CS', csReview: { result: 'REJECTED', reason, reviewedBy: actor.name, reviewedAt: now() } })
  log(request, 'rejected', actor.name, reason)
}

const MEDIA_URL = /^data:(image|video)\//

/** Mirrors editableFields in warrantyPolicy.ts (UC-CS-06, mục A3). Fields outside the allowed set → 409 (MSG-CS-03). */
function updateRequest(request: MockWarrantyRequest, body: unknown, state: WarrantyState, host: WarrantyHost, actor: MockActor) {
  const data = (body ?? {}) as UpdateWarrantyRequest
  const submitted = request.requestStatus === 'SUBMITTED'
  const awaitingQc = request.requestStatus === 'ACCEPTED' && request.processingStatus === 'AWAITING_QC' && !request.qc
  if (!submitted && !awaitingQc) throw changed()
  const claimChange = data.itemId !== undefined || data.eye !== undefined || data.defectGroup !== undefined || data.description !== undefined || !!data.removeMediaIds?.length
  if (!submitted && claimChange) throw changed()
  if (submitted && data.appendNote !== undefined) throw invalid('appendNote', 'Edit the description directly while the request is Submitted.')
  const fields: string[] = []
  if (data.itemId !== undefined && data.itemId !== host.jobInfo(request.jobId).itemId) {
    const ticket = state.tickets.find(candidate => candidate.id === request.ticketId)
    const jobId = ticket ? host.jobOfItem(ticket.orderId, data.itemId) : undefined
    if (!jobId) throw invalid('itemId', 'Select an item of this ticket.')
    request.jobId = jobId
    fields.push('item')
  }
  if (data.eye) {
    const covered = host.jobInfo(request.jobId).prescription.filter(eye => eye.quantity > 0).map(eye => eye.eye)
    const eyes = eyesOfWarrantyEye(data.eye)
    if (!eyes.length || eyes.some(eye => !covered.includes(eye))) throw invalid('eye', 'Select at least one eye of the covered item.')
    if (eyes.join() !== request.defectEyes.join()) { request.defectEyes = eyes; fields.push('defectEyes') }
  }
  if (data.defectGroup !== undefined) {
    const group = defectGroupOf(data.defectGroup)
    if (group !== request.defectGroup) { request.defectGroup = group; fields.push('defectGroup') }
  }
  if (data.description !== undefined) {
    const description = requiredText(data.description, 'description')
    if (description !== request.description) { request.description = description; fields.push('description') }
  }
  if (data.appendNote !== undefined) {
    request.supplements = [...request.supplements, { note: requiredText(data.appendNote, 'appendNote'), by: actor.name, at: now() }]
    fields.push('note')
  }
  let media: WarrantyMedia[] = request.media
  if (data.removeMediaIds?.length) media = media.filter(item => !data.removeMediaIds?.includes(item.id))
  for (const item of data.addMedia ?? []) {
    if (!['IMAGE', 'VIDEO'].includes(item.type) || !MEDIA_URL.test(item.url)) throw invalid('media', 'Photo or video is not in a valid format.')
  }
  const nextId = Math.max(0, ...request.media.map(item => item.id)) + 1
  media = [...media, ...(data.addMedia ?? []).map((item, index) => ({ id: nextId + index, type: item.type, url: item.url }))]
  if (!media.length) throw invalid('media', 'The photo or video field is required.')
  if (media.length !== request.media.length || media.some((item, index) => item.id !== request.media[index]?.id)) fields.push('media')
  request.media = media
  if (!fields.length) throw invalid('form', 'Nothing to update.')
  log(request, 'updated', actor.name, fields.join(', '))
}

/** UC-CS-06 7.1 / 7.3: Sent back (from NOT_SENT / WAITING_RETURN), Received at lab (also after Sent back). Wrong order → 409. */
function oldLensStep(target: 'SENT_BACK' | 'RECEIVED_AT_LAB'): Action {
  return (request, _body, _state, _host, actor) => {
    const open = request.requestStatus === 'SUBMITTED' || (request.requestStatus === 'ACCEPTED' && !finished(request))
    const next: OldLensStatus[] = !open || request.oldLensStatus === 'RECEIVED_AT_LAB' ? [] : request.oldLensStatus === 'SENT_BACK' ? ['RECEIVED_AT_LAB'] : ['SENT_BACK', 'RECEIVED_AT_LAB']
    if (!next.includes(target)) throw new MockApiError(409, 'OLD_LENS_STATE_CHANGED', 'The old lens status has changed. The screen has been refreshed.')
    request.oldLensStatus = target
    log(request, `oldLens.${target}`, actor.name)
  }
}

/** UC-CS-14 (Report 3 bản 23/11): Accepted, Chargeable, no active "-BH" order. */
function chargeableOpen(request: MockWarrantyRequest) {
  return request.requestStatus === 'ACCEPTED' && request.processingStatus === 'CHARGEABLE' && !request.release && !request.warrantyOrder
}

/**
 * UC-CS-14 step 3–9 (BE POST /warranty-requests/{id}/warranty-order): CS creates the "-BH" order with the original price of
 * the remade eyes and a discount. Above the maximum discount a reason is required and the order waits for the Director.
 * TODO(CHECK): the mock only links the order code to the request; it does not add the order to the order lists / Lab queue.
 */
function createWarrantyOrder(request: MockWarrantyRequest, body: unknown, state: WarrantyState, host: WarrantyHost, actor: MockActor) {
  if (!chargeableOpen(request)) throw new MockApiError(409, 'WARRANTY_REQUEST_UPDATE_NOT_ALLOWED', 'The request is no longer eligible for a warranty order.')
  const data = (body ?? {}) as { discountInput?: string; discountValue?: number; discountApprovalReason?: string }
  const job = host.jobInfo(request.jobId)
  const original = (request.eyesToRework ?? []).length * standardPrice(job)
  const value = Number(data.discountValue)
  if (data.discountInput !== 'PERCENT' && data.discountInput !== 'AMOUNT') throw invalid('discountInput', 'Select the discount type.')
  if (!Number.isFinite(value) || value < 0 || (data.discountInput === 'PERCENT' && value > 100) || (data.discountInput === 'AMOUNT' && value > original)) {
    throw invalid('discountValue', 'Invalid discount.')
  }
  const percent = data.discountInput === 'PERCENT' ? value : original ? value * 100 / original : 0
  const overMax = percent > salesDiscountMax()
  if (overMax && !data.discountApprovalReason?.trim()) throw new MockApiError(422, 'DISCOUNT_APPROVAL_REASON_REQUIRED', 'A reason is required above the maximum discount.')
  const used = state.warranties.filter(other => other.warrantyOrder?.orderCode.startsWith(job.orderCode + '-BH')).length
  const orderCode = job.orderCode + '-BH' + (used ? String(used + 1) : '')
  const id = 900000 + request.id * 10 + used
  request.warrantyOrder = { id, orderCode }
  log(request, 'warrantyOrderCreated', actor.name, orderCode)
  return { id, orderCode, holdDiscount: overMax, holdCredit: false }
}

/** UC-CS-14 step 3.1 (BE POST /warranty-requests/{id}/decline-chargeable): Closed with the outcome "Dealer declined". */
function declineChargeable(request: MockWarrantyRequest, body: unknown, _state: WarrantyState, _host: WarrantyHost, actor: MockActor) {
  if (request.requestStatus !== 'ACCEPTED' || request.processingStatus !== 'CHARGEABLE') throw new MockApiError(409, 'WARRANTY_REQUEST_UPDATE_NOT_ALLOWED', 'The request has changed.')
  const reason = requiredText((body as { reason?: string }).reason, 'reason')
  request.warrantyOrder = null
  request.processingStatus = 'CLOSED'
  request.closure = { outcome: 'DEALER_DECLINED', closedAt: now() }
  log(request, 'dealerResponse.DECLINED', actor.name, reason)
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

/** Mirrors qcVerificationErrors in warrantyPolicy.ts: QC sets the final result (nhóm chốt 10/11). */
function qcVerification(request: MockWarrantyRequest, body: unknown, _state: WarrantyState, _host: WarrantyHost, actor: MockActor) {
  if (!awaitingQc(request)) throw new MockApiError(409, 'WARRANTY_STATE_CHANGED', 'This request is no longer waiting for QC verification.')
  const data = (body ?? {}) as QcVerificationRequest
  const mode = data.inspectionMode ?? 'REMOTE'
  const symptom = data.symptomGroup ?? null
  if ((data.inspectionMode && !INSPECTION_MODES.includes(data.inspectionMode))
    || (data.symptomGroup && !SYMPTOM_GROUPS.includes(data.symptomGroup))
    || !FAULT_ATTRIBUTIONS.includes(data.faultAttribution) || !WARRANTY_RESULTS.includes(data.result)) {
    throw invalid('form', 'Complete the verification result.')
  }
  if (data.result === 'FREE' && repeatClaimBlocksFree(request)) {
    throw new MockApiError(400, 'OLD_LENS_REQUIRED', 'Repeat claim: the old lens must be received at the lab before a free Rework.')
  }
  const rejected = data.result === 'REJECTED'
  const reworkEyes = rejected ? [] : [...new Set(data.reworkEyes ?? request.defectEyes)]
  if (!rejected && (!reworkEyes.length || reworkEyes.some(eye => !request.defectEyes.includes(eye)))) throw invalid('reworkEyes', 'Select at least one eye of the request.')
  const rejectReason = rejected ? String(data.rejectReason ?? '').trim() : null
  if (rejectReason !== null && rejectReason.length < MIN_REASON) throw invalid('rejectReason', `Reason must be at least ${MIN_REASON} characters (currently ${rejectReason.length}).`)
  if ((rejectReason?.length ?? 0) > MAX_TEXT) throw invalid('rejectReason', `At most ${MAX_TEXT} characters.`)
  const conclusion = String(data.conclusion ?? '').trim()
  const measurements = mode === 'REMOTE' || data.measurements === undefined ? [] : data.measurements.filter(reading => request.defectEyes.includes(reading.eye))
  const measured = mode === 'REMOTE' || data.measurements === undefined || (request.defectEyes.every(eye => measurements.some(reading => reading.eye === eye)) && measurements.every(readingValid))
  if (conclusion.length < MIN_REASON || !measured) {
    throw new MockApiError(400, 'WARRANTY_VERIFICATION_INCOMPLETE', 'Enter the measured lensmeter values and a technical conclusion of at least 20 characters.',
      [{ field: measured ? 'conclusion' : 'measurements', message: 'Incomplete.' }])
  }
  if (conclusion.length > MAX_TEXT) throw invalid('conclusion', `Exceeds the maximum length of ${MAX_TEXT} characters.`)
  const at = now()
  request.qc = {
    inspectionMode: data.inspectionMode ?? null, symptomGroup: symptom, faultAttribution: data.faultAttribution,
    result: data.result, reworkEyes, rejectReason, measurements, conclusion, verifiedBy: actor.name, verifiedAt: at,
  }
  request.processingStatus = ({ FREE: 'APPROVED_FREE', CHARGEABLE: 'CHARGEABLE', REJECTED: 'REJECTED' } as const)[data.result]
  request.eyesToRework = rejected ? null : reworkEyes
  // Chargeable: CS records the price per eye next (UC-CS-14).
  request.quote = null
  request.dealerResponse = null
  log(request, 'qcVerified', actor.name, conclusion)
  log(request, `qcResult.${data.result}`, actor.name, rejectReason)
}

function requestPhysicalLens(request: MockWarrantyRequest, body: unknown, _state: WarrantyState, _host: WarrantyHost, actor: MockActor) {
  if (!awaitingQc(request)) throw new MockApiError(409, 'WARRANTY_STATE_CHANGED', 'This request is no longer waiting for QC verification.')
  if (request.oldLensStatus !== 'NOT_SENT') throw new MockApiError(409, 'OLD_LENS_ALREADY_REQUESTED', 'The old lens has already been requested or received.')
  const reason = requiredText((body as { reason?: string }).reason, 'reason')
  request.oldLensStatus = 'WAITING_RETURN'
  request.physicalLensRequest = { reason, requestedBy: actor.name, requestedAt: now() }
  // The backend notifies CS, who asks the dealer to send the lens.
  log(request, 'physicalLensRequested', actor.name, reason)
}

// ---- Lab Leader: approve production (UC-LL-12) ---------------------------------------------------

/** Mirrors canApproveProduction in warrantyPolicy.ts. */
function productionApprovable(row: Pick<WarrantyRequestRow, 'processingStatus' | 'release'>) {
  return !row.release && row.processingStatus === 'APPROVED_FREE'
}

/** Mirrors canApproveProduction / releaseModes in warrantyPolicy.ts. Sets IN_PRODUCTION; the price is locked from then on. */
function release(request: MockWarrantyRequest, body: unknown, state: WarrantyState, host: WarrantyHost, actor: MockActor) {
  if (request.release) throw new MockApiError(409, 'WARRANTY_STATE_CHANGED', `${request.requestCode} was already approved for production.`)
  const free = request.processingStatus === 'APPROVED_FREE'
  // BE develop 821ad70: only free requests are released here; a chargeable one goes through its "-BH" order (UC-CS-14).
  if (!free) throw new MockApiError(400, 'BAD_REQUEST', 'Only free warranty requests can be released through this endpoint')
  const data = (body ?? {}) as ReleaseWarrantyRequest
  const days = Math.round((Date.parse(factoryDay(new Date())) - Date.parse(factoryDay(request.jobRecordedAt))) / 86_400_000)
  const modes: ProductionMode[] = !free ? (CHARGEABLE_ORDER_CREATED_AT === 'RELEASE' ? ['NEW_CHARGEABLE_ORDER'] : [])
    : days <= REWORK_REUSE_ORIGINAL_DAYS ? ['REUSE_ORIGINAL', 'NEW_BH_ORDER'] : ['NEW_BH_ORDER']
  if (!modes.includes(data.productionMode)) throw invalid('productionMode', 'Select a production mode.')
  const jobNumber = (data.lenswareJob ?? '').trim().toUpperCase()
  if (!jobNumber) throw invalid('lenswareJob', 'LensWare JOB number is required.')
  // Chargeable: finalPrice is not null here (checked above), so the order never gets 0 by default.
  const orderCode = host.release(request.jobId, data.productionMode, jobNumber, data.blankId, free ? 0 : finalPrice(request)!)
  request.release = { productionMode: data.productionMode, orderCode, jobNumber, releasedBy: actor.name, releasedAt: now() }
  request.processingStatus = 'IN_PRODUCTION'
  log(request, 'approvedForProduction', actor.name, `${orderCode} · ${jobNumber}`)
  void state
}

/**
 * Rework delivered (call it when UC-CS-03 records the delivery of the rework order: "-BH", new chargeable order, or the
 * original order back from WARRANTY_IN_PROGRESS): IN_PRODUCTION → CLOSED when CLOSE_ON_REWORK_DELIVERED (PENDING).
 */
export function closeDeliveredRework(state: WarrantyState, orderCode: string, at = now()) {
  if (!CLOSE_ON_REWORK_DELIVERED) return
  for (const request of state.warranties) {
    if (request.processingStatus !== 'IN_PRODUCTION' || request.release?.orderCode !== orderCode) continue
    request.processingStatus = 'CLOSED'
    request.closure = { outcome: 'REWORK_DELIVERED', closedAt: at }
    log(request, 'reworkDelivered', 'System', orderCode, at)
  }
}

// ---- Routes --------------------------------------------------------------------------------------

type Action = (request: MockWarrantyRequest, body: unknown, state: WarrantyState, host: WarrantyHost, actor: MockActor) => void
const ACTIONS: Record<string, { role: string; run: Action }> = {
  'POST accept': { role: 'CS', run: accept },
  'POST reject': { role: 'CS', run: reject },
  'POST old-lens/sent-back': { role: 'CS', run: oldLensStep('SENT_BACK') },
  'POST old-lens/received': { role: 'CS', run: oldLensStep('RECEIVED_AT_LAB') },
  'POST decline-chargeable': { role: 'CS', run: declineChargeable },
  'POST qc-verification': { role: 'QC', run: qcVerification },
  'POST request-physical-lens': { role: 'QC', run: requestPhysicalLens },
  'POST release': { role: 'LAB_LEADER', run: release },
}
const READERS = ['LAB_LEADER', 'QC', 'CS', 'SALES', 'DEALER']

/**
 * Submit a warranty request (UC-SL-11) from the order detail: Sales / Dealer / Branch, order Success Delivery in scope
 * (GBR-SL-34); one Submitted request per item and eye (MSG-SL-47). The order's ticket is created when missing.
 * Photos / videos arrive as data URLs on the mock (the backend uses multipart).
 */
function createRequest(body: unknown, state: WarrantyState, host: WarrantyHost, actor: MockActor) {
  const input = (body ?? {}) as { orderId?: number; itemId?: number; eye?: WarrantyEye; defectGroup?: string; description?: string; oldLensReturn?: boolean; media?: { type: 'IMAGE' | 'VIDEO'; url: string }[] }
  const orderId = Number(input.orderId)
  if (!host.inScope(orderId, actor)) throw new MockApiError(403, 'FORBIDDEN', 'You do not have permission to perform this action.')
  const order = host.order(orderId)
  if (!order || order.status !== 'SUCCESS_DELIVERY') throw new MockApiError(409, 'ORDER_NOT_DELIVERED', 'A warranty request can only be submitted for an order that has been delivered successfully.')
  const item = order.items.find(candidate => candidate.itemId === Number(input.itemId))
  if (!item) throw invalid('itemId', 'This field is required.')
  const eyes = (input.eye ? eyesOfWarrantyEye(input.eye) : []).filter(eye => item.eyes.includes(eye))
  if (!eyes.length) throw invalid('eye', 'This field is required.')
  const defectGroup = defectGroupOf(input.defectGroup)
  const description = requiredText(input.description, 'description')
  const media = (input.media ?? []).filter(file => MEDIA_URL.test(file.url))
  if (!media.length) throw invalid('media', 'Attach at least one photo or video.')
  const jobId = host.jobOfItem(orderId, item.itemId)
  if (jobId === undefined) throw new MockApiError(409, 'ITEM_HAS_NO_JOB', 'The lens of this item has no JOB.')
  const sameLens = (other: MockWarrantyRequest) => host.jobInfo(other.jobId).orderId === orderId && host.jobInfo(other.jobId).itemId === item.itemId && other.defectEyes.some(eye => eyes.includes(eye))
  const open = state.warranties.find(other => other.requestStatus === 'SUBMITTED' && sameLens(other))
  if (open) throw new MockApiError(409, 'WARRANTY_REQUEST_OPEN', open.requestCode)
  const deliveredAt = host.deliveredAt(orderId) ?? now()
  let ticket = state.tickets.find(candidate => candidate.orderId === orderId && !candidate.deleted)
  if (!ticket) { state.deliveries[orderId] = deliveredAt; ticket = createTicket(state, host, orderId, SYSTEM) }
  const id = Math.max(0, ...state.warranties.map(candidate => candidate.id)) + 1
  const yymm = factoryYearMonth()
  const request: MockWarrantyRequest = {
    id, ticketId: ticket.id, requestCode: `WR-${yymm}-${String(id).padStart(3, '0')}`, requestStatus: 'SUBMITTED', processingStatus: null,
    jobId, defectEyes: eyes, eyesToRework: null, defectGroup, description, oldLensStatus: input.oldLensReturn ? 'WAITING_RETURN' : 'NOT_SENT',
    repeatClaim: state.warranties.some(sameLens), jobRecordedAt: deliveredAt, submittedBy: actor.name, submittedAt: now(),
    csReview: null, qc: null, physicalLensRequest: null, supplements: [], quote: null, preferential: null, dealerResponse: null,
    release: null, closure: null,
    media: media.map((file, index) => ({ id: id * 100 + index, type: file.type, url: file.url, history: [] })), history: [],
  }
  log(request, 'submitted', actor.name)
  state.warranties.push(request)
  return request
}

/** Cancel (UC-SL-16 flow 3.5): only the account that submitted it, only while Submitted (GBR-SL-36; MSG-SL-54 otherwise). */
function cancelRequest(request: MockWarrantyRequest, actor: MockActor) {
  if (request.submittedBy !== actor.name) throw new MockApiError(403, 'FORBIDDEN', 'Only the account that submitted the request can cancel it.')
  if (request.requestStatus !== 'SUBMITTED') throw new MockApiError(409, 'WARRANTY_REQUEST_LOCKED', request.requestStatus)
  request.requestStatus = 'CANCELLED'
  log(request, 'cancelled', actor.name)
}

/** Returns the response data, or undefined when the request is not a warranty endpoint. Writes change `state` in place. */
export function mockWarranty(method: string | undefined, path: string, params: URLSearchParams, body: unknown, state: WarrantyState, host: WarrantyHost, actor: MockActor): unknown {
  if (path === '/warranty-requests' && method === 'GET') { requireRole(actor, ...READERS); return listRequests(params, state, host, actor) }
  const detailFor = (request: MockWarrantyRequest) => requester(actor) ? requesterDetail(requestDetail(request, state, host, actor)) : requestDetail(request, state, host, actor)
  if (path === '/warranty-requests' && method === 'POST') { requireRole(actor, 'SALES', 'DEALER'); return detailFor(createRequest(body, state, host, actor)) }
  const requestPath = /^\/warranty-requests\/(\d+)$/.exec(path)
  if (requestPath && method === 'GET') {
    requireRole(actor, ...READERS)
    const request = findRequest(state, Number(requestPath[1]))
    if (!visibleTo(request, host, actor)) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
    return detailFor(request)
  }
  const cancelPath = /^\/warranty-requests\/(\d+)\/cancel$/.exec(path)
  if (cancelPath && method === 'POST') {
    requireRole(actor, 'SALES', 'DEALER')
    const request = findRequest(state, Number(cancelPath[1]))
    if (!visibleTo(request, host, actor)) throw new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
    cancelRequest(request, actor)
    return detailFor(request)
  }
  if (requestPath && method === 'PUT') {
    requireRole(actor, 'CS')
    const request = findRequest(state, Number(requestPath[1]))
    updateRequest(request, body, state, host, actor)
    return requestDetail(request, state, host, actor)
  }
  const actionPath = /^\/warranty-requests\/(\d+)\/([\w/-]+)$/.exec(path)
  if (actionPath && method === 'POST' && actionPath[2] === 'warranty-order') {
    requireRole(actor, 'CS')
    return createWarrantyOrder(findRequest(state, Number(actionPath[1])), body, state, host, actor)
  }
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
