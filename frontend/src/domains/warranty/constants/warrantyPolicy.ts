import type { StatusTone } from '@/components/common/StatusBadge'
import { ATTACHMENT_MAX_BYTES } from '@/constants/systemParams'
import { ORDER_STATUS } from '@/types/order'
import { REWORK_REUSE_ORIGINAL_DAYS, TECHNICAL_REASON_MIN_LENGTH } from '@/constants/productionRules'
import {
  AUTO_CREATE_TICKET_ON_SUCCESS_DELIVERY, AXIS_MAX, CHARGEABLE_ORDER_CREATED_AT, CS_CAN_SEE_DEALER_CONTACT, CLOSE_ON_REWORK_DELIVERED, DIOPTER_STEP, FAULT_ATTRIBUTIONS,
  FINISHED_PROCESSING, INSPECTION_MODES, PREFERENTIAL_APPROVER, SYMPTOM_GROUPS, WARRANTY_RESULTS, repeatClaimBlocksFree,
  WARRANTY_MONTHS, WARRANTY_TEXT_MAX, factoryDay, onDiopterStep, warrantyEndDate, warrantyFinalPrice,
} from '@/constants/warrantyRules'
export { DEFECT_GROUP_CODES, isDefectGroupCode, eyesOfWarrantyEye, warrantyEyeOf } from '@/constants/warrantyRules'
import {
  WARRANTY_RESULT,
  PRODUCTION_MODE,
  WARRANTY_PROCESSING,
  WARRANTY_REQUEST_STATUS,
  type DiscountInput,
  type FaultAttribution,
  type InspectionMode,
  type LensmeterReading,
  type OldLensStatus,
  type OldLensStep,
  type PreferentialApproval,
  type ProductionMode,
  type SymptomGroup,
  type WarrantyProcessingStatus,
  type WarrantyRequestDetail,
  type WarrantyRequestRow,
  type WarrantyRequestStatus,
  type WarrantyResult,
  type WarrantyTicketRow,
} from '@/types/warranty'
import type { EyeSide } from '@/types/production'

/**
 * Warranty rules (UC-CS-04…07/11/14, UC-QC-05, UC-LL-12). Screens read every rule from here; labels live in
 * locales/<lang>/warranty.json.
 * Flow (nhóm chốt 10/11, chờ DN xác nhận lại): SUBMITTED → CS Accept (ACCEPTED + AWAITING_QC) / Reject (REJECTED_BY_CS) →
 * QC sets the final result: APPROVED_FREE / CHARGEABLE / REJECTED (final) → Chargeable: CS records price and dealer answer →
 * the Lab Leader approves production (IN_PRODUCTION) → CLOSED when the rework is delivered (CLOSE_ON_REWORK_DELIVERED).
 * Undecided points are flags in constants/warrantyRules.ts (PENDING).
 */

export {
  AUTO_CREATE_TICKET_ON_SUCCESS_DELIVERY, AXIS_MAX, CHARGEABLE_ORDER_CREATED_AT, CS_CAN_SEE_DEALER_CONTACT, CLOSE_ON_REWORK_DELIVERED, DIOPTER_STEP, FAULT_ATTRIBUTIONS,
  INSPECTION_MODES, PREFERENTIAL_APPROVER, SYMPTOM_GROUPS, WARRANTY_RESULTS,
  REWORK_REUSE_ORIGINAL_DAYS, WARRANTY_MONTHS, warrantyEndDate, warrantyFinalPrice,
}
export const REJECT_REASON_MAX = WARRANTY_TEXT_MAX
export const NOTE_MAX = WARRANTY_TEXT_MAX
export const DESCRIPTION_MAX = WARRANTY_TEXT_MAX
export const DEFECT_GROUP_MAX = 100
export const WARRANTY_PAGE_SIZE = 20
/** Lab Leader rejection needs a technical explanation (GBR-LL-21, GBR-LL-31). */
export const REJECT_REASON_MIN = TECHNICAL_REASON_MIN_LENGTH
/** QC conclusion: at least 20 characters (MSG-QC-07). */
export const CONCLUSION_MIN = TECHNICAL_REASON_MIN_LENGTH
export const MEDIA_ACCEPT = 'image/jpeg,image/png,image/webp,video/mp4,video/quicktime'
// PENDING: chờ nhóm chốt – dung lượng tối đa mỗi ảnh/video (mock lưu trong localStorage nên để nhỏ).
export const MEDIA_MAX_BYTES = Math.min(2 * 1024 * 1024, ATTACHMENT_MAX_BYTES)

/** Label key (namespace "warranty") and badge color of every processing status. */
export const PROCESSING_PRESENTATION: Record<WarrantyProcessingStatus, { labelKey: string; tone: StatusTone }> = {
  AWAITING_QC: { labelKey: 'processing.AWAITING_QC', tone: 'neutral' },
  APPROVED_FREE: { labelKey: 'processing.APPROVED_FREE', tone: 'success' },
  CHARGEABLE: { labelKey: 'processing.CHARGEABLE', tone: 'warning' },
  REJECTED: { labelKey: 'processing.REJECTED', tone: 'danger' },
  IN_PRODUCTION: { labelKey: 'processing.IN_PRODUCTION', tone: 'info' },
  CLOSED: { labelKey: 'processing.CLOSED', tone: 'neutral' },
}

export const REQUEST_STATUS_PRESENTATION: Record<WarrantyRequestStatus, { labelKey: string; tone: StatusTone }> = {
  SUBMITTED: { labelKey: 'requestStatus.SUBMITTED', tone: 'warning' },
  CANCELLED: { labelKey: 'requestStatus.CANCELLED', tone: 'neutral' },
  REJECTED_BY_CS: { labelKey: 'requestStatus.REJECTED_BY_CS', tone: 'danger' },
  ACCEPTED: { labelKey: 'requestStatus.ACCEPTED', tone: 'success' },
}

export const PREFERENTIAL_PRESENTATION: Record<PreferentialApproval, { labelKey: string; tone: StatusTone }> = {
  PENDING: { labelKey: 'preferential.PENDING', tone: 'warning' },
  APPROVED: { labelKey: 'preferential.APPROVED', tone: 'success' },
  REJECTED: { labelKey: 'preferential.REJECTED', tone: 'danger' },
}

export const OLD_LENS_PRESENTATION: Record<OldLensStatus, { labelKey: string; tone: StatusTone }> = {
  NOT_SENT: { labelKey: 'oldLens.NOT_SENT', tone: 'neutral' },
  WILL_BE_SENT: { labelKey: 'oldLens.WILL_BE_SENT', tone: 'warning' },
  WAITING_RETURN: { labelKey: 'oldLens.WAITING_RETURN', tone: 'warning' },
  SENT_BACK: { labelKey: 'oldLens.SENT_BACK', tone: 'info' },
  RECEIVED_AT_LAB: { labelKey: 'oldLens.RECEIVED_AT_LAB', tone: 'success' },
}

type RequestState = Pick<WarrantyRequestRow, 'requestStatus' | 'processingStatus'>

/** Today in factory time (Asia/Ho_Chi_Minh), yyyy-MM-dd. */
export function todayIso(): string {
  return factoryDay(new Date())
}

// ---- CS: tickets and requests ---------------------------------------------------------------------

/** MSG-CS-02: the request may still be sent after the end date; CS sees a warning. */
export function isWarrantyExpired(validUntil: string, today = todayIso()): boolean {
  return today > validUntil.slice(0, 10)
}

/** UC-CS-07: only a ticket without any linked request, whatever its status. */
export function canDeleteTicket(ticket: { requests: unknown[] }): boolean {
  return ticket.requests.length === 0
}

export function hasNewRequests(ticket: Pick<WarrantyTicketRow, 'newRequestCount'>): boolean {
  return ticket.newRequestCount > 0
}

/** UC-CS-11: Accept / Reject only while the request is SUBMITTED. */
export function canAcceptOrReject(request: RequestState): boolean {
  return request.requestStatus === WARRANTY_REQUEST_STATUS.SUBMITTED
}

/** REJECTED (Lab Leader) or CLOSED: no further step on the request. */
export function isFinished(request: Pick<RequestState, 'processingStatus'>): boolean {
  return request.processingStatus !== null && FINISHED_PROCESSING.includes(request.processingStatus)
}

/** Open = SUBMITTED, or ACCEPTED and not finished (UC-CS-06 precondition). */
export function isOpenRequest(request: RequestState): boolean {
  if (request.requestStatus === WARRANTY_REQUEST_STATUS.SUBMITTED) return true
  return request.requestStatus === WARRANTY_REQUEST_STATUS.ACCEPTED && !isFinished(request)
}

/**
 * What CS may change (UC-CS-06, mục A3): SUBMITTED – item (within the ticket), eyes, defect group, description, extra
 * photos; AWAITING_QC before QC concludes – only an added note and extra photos; once QC has concluded – read-only.
 * Saved photos / videos are evidence and are never removed (user 30/11). TODO(CHECK): the BE still deletes the ones a
 * PUT lists in removeMediaIds while SUBMITTED; it has to refuse them too (be-missing 71).
 */
/** Who edits a request (BE develop 3447217): the requester (Sales / Dealer / Branch, UC-SL-18) or CS (UC-CS-06). */
export type WarrantyEditor = 'REQUESTER' | 'CS'

type EditableState = RequestState & { qc: unknown; ticketId?: number | null }

/**
 * What may change, by editor (BE develop 3447217; file 00 still lets CS edit everything: BE is followed).
 * Requester: Submitted → item, eyes, defect group, description, photos; Accepted + Awaiting QC before QC → note + photos.
 * CS: only a note appended to the description (no photo), while Submitted or Awaiting QC, and only when the order has a
 * ticket (no ticket → BE 404, be-missing 74).
 */
export function editableFields(request: EditableState, editor: WarrantyEditor) {
  const submitted = request.requestStatus === WARRANTY_REQUEST_STATUS.SUBMITTED
  const accepted = request.requestStatus === WARRANTY_REQUEST_STATUS.ACCEPTED && request.processingStatus === WARRANTY_PROCESSING.AWAITING_QC
  if (editor === 'CS') {
    const note = (submitted || accepted) && request.ticketId != null
    return { item: false, eyes: false, group: false, description: false, appendNote: note, addMedia: false }
  }
  const awaitingQc = accepted && !request.qc
  return {
    item: submitted, eyes: submitted, group: submitted, description: submitted,
    appendNote: awaitingQc, addMedia: submitted || awaitingQc,
  }
}

export function canUpdateRequestInfo(request: EditableState, editor: WarrantyEditor): boolean {
  return Object.values(editableFields(request, editor)).some(Boolean)
}

/** Old lens statuses CS may record next (UC-CS-06 steps 7.1 / 7.3). Only CS records them. */
export function oldLensNextStatuses(request: RequestState & Pick<WarrantyRequestRow, 'oldLensStatus'>): OldLensStep[] {
  if (!isOpenRequest(request)) return []
  if (request.oldLensStatus === 'SENT_BACK') return ['RECEIVED_AT_LAB']
  if (request.oldLensStatus === 'RECEIVED_AT_LAB') return []
  return ['SENT_BACK', 'RECEIVED_AT_LAB']
}

/**
 * UC-CS-14 Process Chargeable Remake (Report 3 bản 23/11, BE develop 88e5e74 / 4286f96): an Accepted Chargeable request
 * without an active warranty order → CS creates the "-BH" order or records that the dealer declined. The BE sends the newest
 * "-BH" order even when Cancelled; a cancelled one counts as none, so CS creates "-BH2", "-BH3"… (step 1.1).
 */
export function canProcessChargeable(request: RequestState & Pick<WarrantyRequestRow, 'release' | 'warrantyOrder'>): boolean {
  return request.requestStatus === WARRANTY_REQUEST_STATUS.ACCEPTED && request.processingStatus === WARRANTY_PROCESSING.CHARGEABLE
    && !request.release && (!request.warrantyOrder || request.warrantyOrder.status === ORDER_STATUS.CANCELLED)
}

/** UC-CS-14: note and reason (discount above the maximum) of the "-BH" warranty order. */
export const CHARGEABLE_NOTE_MAX = 500
export const CHARGEABLE_REASON_MAX = 500

/**
 * UC-CS-14 step 5: discount of the "-BH" order, required, as a percentage (0–100) or an amount (≤ the original price when it
 * is known). Returns the error (i18n key, "warranty") and the discount in VND to preview (null when it cannot be computed).
 */
export function chargeableDiscount(mode: DiscountInput, input: string, original: number | null): { error: string | null; amount: number | null } {
  if (!input.trim()) return { error: 'chargeable.errors.discountRequired', amount: null }
  const value = Number(input.replace(',', '.'))
  if (!Number.isFinite(value) || value < 0 || (mode === 'PERCENT' && value > 100) || (mode === 'AMOUNT' && original !== null && value > original)) {
    return { error: 'chargeable.errors.discountInvalid', amount: null }
  }
  if (original === null) return { error: null, amount: null }
  return { error: null, amount: mode === 'PERCENT' ? Math.round(original * value / 100) : Math.round(value) }
}

// ---- QC verification (UC-QC-05) ------------------------------------------------------------------

export function canVerify(request: RequestState): boolean {
  return request.requestStatus === WARRANTY_REQUEST_STATUS.ACCEPTED && request.processingStatus === WARRANTY_PROCESSING.AWAITING_QC
}

/** QC asks for the physical lens when the photos are inconclusive; not once it is on its way or at the lab. */
export function canRequestPhysicalLens(request: RequestState & Pick<WarrantyRequestRow, 'oldLensStatus'>): boolean {
  return canVerify(request) && request.oldLensStatus === 'NOT_SENT'
}

export interface QcVerificationForm {
  inspectionMode?: InspectionMode | null
  symptomGroup?: SymptomGroup | null
  faultAttribution: FaultAttribution | null
  result: WarrantyResult | null
  reworkEyes?: EyeSide[]
  rejectReason: string
  measurements?: LensmeterReading[]
  conclusion: string
}

export const LENSMETER_FIELDS = ['sph', 'cyl', 'axis', 'add'] as const
/** What the user typed, kept as text so "-" or "-4." can be entered. */
export type ReadingDraft = Record<(typeof LENSMETER_FIELDS)[number], string>
export const EMPTY_READING: ReadingDraft = { sph: '', cyl: '', axis: '', add: '' }

const toNumber = (text: string) => (text.trim() === '' ? null : Number(text.trim().replace(',', '.')))

export function toReading(eye: EyeSide, draft: ReadingDraft): LensmeterReading {
  return { eye, sph: toNumber(draft.sph), cyl: toNumber(draft.cyl), axis: toNumber(draft.axis), add: toNumber(draft.add) }
}

/** GBR-CM-13 errors of one reading as i18n keys ("warranty"), per field. */
export function readingErrors(reading: LensmeterReading) {
  const errors: Partial<Record<'sph' | 'cyl' | 'axis' | 'add', string>> = {}
  if (reading.sph === null) errors.sph = 'qcVerify.validation.sphRequired'
  else if (!onDiopterStep(reading.sph)) errors.sph = 'qcVerify.validation.step'
  if (reading.cyl !== null && !onDiopterStep(reading.cyl)) errors.cyl = 'qcVerify.validation.step'
  if (reading.cyl !== null && reading.cyl !== 0) {
    if (reading.axis === null) errors.axis = 'qcVerify.validation.axisRequired'
    else if (!Number.isInteger(reading.axis) || reading.axis < 0 || reading.axis > AXIS_MAX) errors.axis = 'qcVerify.validation.axisRange'
  } else if (reading.axis !== null && (!Number.isInteger(reading.axis) || reading.axis < 0 || reading.axis > AXIS_MAX)) errors.axis = 'qcVerify.validation.axisRange'
  if (reading.add !== null && (reading.add < 0 || !onDiopterStep(reading.add))) errors.add = 'qcVerify.validation.add'
  return errors
}

/** A repeat claim gets a free Rework only once the old lens is back at the lab (GBR-CS-02). */
export function canApproveFree(request: Pick<WarrantyRequestRow, 'repeatClaim' | 'oldLensStatus'>): boolean {
  return !repeatClaimBlocksFree(request)
}

/**
 * Errors of the QC verification form (UC-QC-05, final result): measurements per defective eye for a physical inspection;
 * Free blocked by a repeat claim without the old lens; eyes to rework for Free / Chargeable; reason for Rejected.
 */
export function qcVerificationErrors(form: QcVerificationForm, request: Pick<WarrantyRequestRow, 'defectEyes' | 'repeatClaim' | 'oldLensStatus'>) {
  const errors: Partial<Record<'inspectionMode' | 'symptomGroup' | 'faultAttribution' | 'result' | 'reworkEyes' | 'rejectReason' | 'measurements' | 'conclusion', string>> = {}
  if (!form.faultAttribution) errors.faultAttribution = 'qcVerify.validation.required'
  if (!form.result) errors.result = 'qcVerify.validation.required'
  else if (form.result === WARRANTY_RESULT.FREE && !canApproveFree(request)) errors.result = 'qcVerify.repeatBlocksFree'
  if (form.result && form.result !== WARRANTY_RESULT.REJECTED && form.reworkEyes !== undefined) {
    if (!form.reworkEyes.length) errors.reworkEyes = 'qcVerify.validation.eyesRequired'
    else if (form.reworkEyes.some(eye => !request.defectEyes.includes(eye))) errors.reworkEyes = 'qcVerify.validation.eyesInvalid'
  }
  if (form.result === WARRANTY_RESULT.REJECTED) {
    const reason = form.rejectReason.trim()
    if (reason.length < REJECT_REASON_MIN) errors.rejectReason = 'qcVerify.validation.reasonTooShort'
    else if (form.rejectReason.length > REJECT_REASON_MAX) errors.rejectReason = 'qcVerify.validation.tooLong'
  }
  if (form.inspectionMode === 'PHYSICAL' && form.measurements !== undefined) {
    const missing = request.defectEyes.some(eye => !form.measurements!.some(reading => reading.eye === eye))
    if (missing || form.measurements.some(reading => Object.keys(readingErrors(reading)).length)) errors.measurements = 'qcVerify.validation.incomplete'
  }
  const conclusion = form.conclusion.trim()
  if (conclusion.length < CONCLUSION_MIN) errors.conclusion = 'qcVerify.validation.incomplete'
  else if (form.conclusion.length > NOTE_MAX) errors.conclusion = 'qcVerify.validation.tooLong'
  return errors
}

// ---- Lab Leader: approve production (UC-LL-12) --------------------------------------------------------

/**
 * The Lab Leader approves production of a Free request only (BE develop 821ad70). A Chargeable request goes through its
 * "-BH" warranty order (UC-CS-14), released like an ordinary order (Order Setup, UC-LL-01).
 * PENDING: chờ nhóm chốt – không có nhánh từ chối ở bước duyệt sản xuất (vd. hết phôi thì xử lý thế nào).
 */
export function canApproveProduction(request: Pick<WarrantyRequestRow, 'processingStatus' | 'release'>): boolean {
  return !request.release && request.processingStatus === WARRANTY_PROCESSING.APPROVED_FREE
}

/** i18n key ("warranty") explaining why production cannot be approved, or null. */
export function releaseBlockReason(request: WarrantyRequestRow): string | null {
  if (request.release) return 'release.blocked.released'
  if (request.processingStatus === WARRANTY_PROCESSING.APPROVED_FREE) return null
  if (request.processingStatus === WARRANTY_PROCESSING.CHARGEABLE) return request.warrantyOrder ? 'release.blocked.chargeableOrder' : 'release.blocked.chargeablePending'
  return 'release.blocked.notApproved'
}

/** Free Rework within REWORK_REUSE_ORIGINAL_DAYS of the JOB date: the original order and JOB may be reused. */
export function canReuseOriginal(request: Pick<WarrantyRequestRow, 'jobRecordedAt'>, today = todayIso()): boolean {
  return Math.round((Date.parse(today) - Date.parse(factoryDay(request.jobRecordedAt))) / 86_400_000) <= REWORK_REUSE_ORIGINAL_DAYS
}

/** Suggested mode: Chargeable → new order; Free → original order within the reuse window, later a "-BH" order. */
export function suggestProductionMode(request: Pick<WarrantyRequestRow, 'jobRecordedAt' | 'processingStatus'>, today = todayIso()): ProductionMode {
  if (request.processingStatus === WARRANTY_PROCESSING.CHARGEABLE) return PRODUCTION_MODE.NEW_CHARGEABLE_ORDER
  return canReuseOriginal(request, today) ? PRODUCTION_MODE.REUSE_ORIGINAL : PRODUCTION_MODE.NEW_BH_ORDER
}

/**
 * Free: original order + JOB (only within 1 month of the JOB date) or a "-BH" order. Chargeable: a new order with a
 * normal code, created at approval (CHARGEABLE_ORDER_CREATED_AT, PENDING).
 */
export function releaseModes(request: Pick<WarrantyRequestRow, 'processingStatus' | 'jobRecordedAt'>, today = todayIso()): ProductionMode[] {
  if (request.processingStatus === WARRANTY_PROCESSING.CHARGEABLE) return CHARGEABLE_ORDER_CREATED_AT === 'RELEASE' ? [PRODUCTION_MODE.NEW_CHARGEABLE_ORDER] : []
  return canReuseOriginal(request, today) ? [PRODUCTION_MODE.REUSE_ORIGINAL, PRODUCTION_MODE.NEW_BH_ORDER] : [PRODUCTION_MODE.NEW_BH_ORDER]
}

/** Repeat claim banner (MSG-CS-01) and expired banner (MSG-CS-02) shown to CS. */
export function requestWarnings(request: Pick<WarrantyRequestDetail, 'repeatClaim' | 'warrantyValidUntil'>, today = todayIso()) {
  return { repeat: request.repeatClaim, expired: isWarrantyExpired(request.warrantyValidUntil, today) }
}
