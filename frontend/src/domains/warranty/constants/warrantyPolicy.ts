import type { StatusTone } from '@/components/common/StatusBadge'
import { REWORK_REUSE_ORIGINAL_DAYS, TECHNICAL_REASON_MIN_LENGTH } from '@/constants/productionRules'
import { AXIS_MAX, DIOPTER_STEP, FINISHED_PROCESSING, REJECTED_AUTO_CLOSE, WARRANTY_MONTHS, WARRANTY_TEXT_MAX, factoryDay, onDiopterStep, warrantyEndDate } from '@/constants/warrantyRules'
import {
  LAB_DECISION_RESULT,
  PRODUCTION_MODE,
  WARRANTY_PROCESSING,
  WARRANTY_REQUEST_STATUS,
  type FaultAttribution,
  type InspectionMode,
  type LabDecisionResult,
  type LensmeterReading,
  type OldLensStatus,
  type PricingType,
  type ProductionMode,
  type SymptomGroup,
  type WarrantyProcessingStatus,
  type WarrantyRequestDetail,
  type WarrantyRequestRow,
  type WarrantyRequestStatus,
  type WarrantyTicketRow,
} from '@/types/warranty'
import type { EyeSide } from '@/types/production'

/**
 * Warranty rules (UC-CS-04…07/11/14, UC-QC-05, UC-LL-12). Screens read every rule from here; labels live in
 * locales/<lang>/warranty.json. services/mock/mockWarranty.ts applies the same rules.
 */

export { AXIS_MAX, DIOPTER_STEP, REJECTED_AUTO_CLOSE, REWORK_REUSE_ORIGINAL_DAYS, WARRANTY_MONTHS, warrantyEndDate }
export const REJECT_REASON_MAX = WARRANTY_TEXT_MAX
export const NOTE_MAX = WARRANTY_TEXT_MAX
export const DESCRIPTION_MAX = WARRANTY_TEXT_MAX
export const DEFECT_GROUP_MAX = 100
export const WARRANTY_PAGE_SIZE = 20
/** Lab Leader rejection needs a technical explanation (GBR-LL-21, GBR-LL-31). */
export const REJECT_REASON_MIN = TECHNICAL_REASON_MIN_LENGTH
/** QC conclusion: at least 20 characters (MSG-QC-07). */
export const CONCLUSION_MIN = TECHNICAL_REASON_MIN_LENGTH
export const SYMPTOM_GROUPS: readonly SymptomGroup[] = ['COATING_PEELING', 'DECENTRATION_WRONG_POWER', 'BLANK_DEFECT', 'COLOUR_CHANGE']
export const FAULT_ATTRIBUTIONS: readonly FaultAttribution[] = ['FACTORY', 'CUSTOMER_USE']
export const INSPECTION_MODES: readonly InspectionMode[] = ['PHYSICAL', 'REMOTE']
export const DECISION_RESULTS: readonly LabDecisionResult[] = [LAB_DECISION_RESULT.FREE, LAB_DECISION_RESULT.CHARGEABLE, LAB_DECISION_RESULT.REJECTED]
export const MEDIA_ACCEPT = 'image/jpeg,image/png,image/webp,video/mp4,video/quicktime'
// PENDING: chờ nhóm chốt – dung lượng tối đa mỗi ảnh/video (mock lưu trong localStorage nên để nhỏ).
export const MEDIA_MAX_BYTES = 2 * 1024 * 1024

/** Label key (namespace "warranty") and badge color of every processing status. */
export const PROCESSING_PRESENTATION: Record<WarrantyProcessingStatus, { labelKey: string; tone: StatusTone }> = {
  AWAITING_QC: { labelKey: 'processing.AWAITING_QC', tone: 'neutral' },
  AWAITING_LAB_DECISION: { labelKey: 'processing.AWAITING_LAB_DECISION', tone: 'warning' },
  APPROVED_FREE: { labelKey: 'processing.APPROVED_FREE', tone: 'success' },
  CHARGEABLE: { labelKey: 'processing.CHARGEABLE', tone: 'info' },
  REJECTED: { labelKey: 'processing.REJECTED', tone: 'danger' },
  CLOSED: { labelKey: 'processing.CLOSED', tone: 'neutral' },
}

export const REQUEST_STATUS_PRESENTATION: Record<WarrantyRequestStatus, { labelKey: string; tone: StatusTone }> = {
  SUBMITTED: { labelKey: 'requestStatus.SUBMITTED', tone: 'warning' },
  CANCELLED: { labelKey: 'requestStatus.CANCELLED', tone: 'neutral' },
  REJECTED_BY_CS: { labelKey: 'requestStatus.REJECTED_BY_CS', tone: 'danger' },
  ACCEPTED: { labelKey: 'requestStatus.ACCEPTED', tone: 'success' },
}

export const OLD_LENS_PRESENTATION: Record<OldLensStatus, { labelKey: string; tone: StatusTone }> = {
  NOT_REQUIRED: { labelKey: 'oldLens.NOT_REQUIRED', tone: 'neutral' },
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
 * Which claim fields CS may correct (UC-CS-06): everything while SUBMITTED; while AWAITING_QC only the description
 * and extra photos for QC; once QC has recorded its verification the claim is read-only.
 */
export function editableFields(request: RequestState & { qc: unknown }): { eyes: boolean; group: boolean; description: boolean; media: boolean } {
  if (request.requestStatus === WARRANTY_REQUEST_STATUS.SUBMITTED) return { eyes: true, group: true, description: true, media: true }
  const awaitingQc = request.requestStatus === WARRANTY_REQUEST_STATUS.ACCEPTED && request.processingStatus === WARRANTY_PROCESSING.AWAITING_QC && !request.qc
  return { eyes: false, group: false, description: awaitingQc, media: awaitingQc }
}

export function canUpdateRequestInfo(request: RequestState & { qc: unknown }): boolean {
  const fields = editableFields(request)
  return fields.description || fields.media
}

/** Old lens statuses CS may record next (UC-CS-06 steps 7.1 / 7.3). Only CS records them. */
export function oldLensNextStatuses(request: RequestState & Pick<WarrantyRequestRow, 'oldLensStatus'>): OldLensStatus[] {
  if (!isOpenRequest(request)) return []
  if (request.oldLensStatus === 'SENT_BACK') return ['RECEIVED_AT_LAB']
  if (request.oldLensStatus === 'RECEIVED_AT_LAB') return []
  return ['SENT_BACK', 'RECEIVED_AT_LAB']
}

/** UC-CS-14: CS sets the price of an accepted Chargeable request until it is released for production. */
export function canQuote(request: RequestState & Pick<WarrantyRequestRow, 'release'>): boolean {
  return request.requestStatus === WARRANTY_REQUEST_STATUS.ACCEPTED && request.processingStatus === WARRANTY_PROCESSING.CHARGEABLE && !request.release
}

/** Price the dealer can be asked about: standard, or preferential approved by the Director. */
export function isPriceFinal(pricing: WarrantyRequestRow['pricing']): boolean {
  return pricing?.type === 'STANDARD' || pricing?.preferentialApproval === 'APPROVED'
}

/** The dealer's answer is recorded on a final price, until production is released (UC-CS-14 step 9.1). */
export function canRecordDealerResponse(request: RequestState & Pick<WarrantyRequestRow, 'release' | 'pricing'>): boolean {
  return canQuote(request) && isPriceFinal(request.pricing)
}

export interface QuoteForm {
  pricingType: PricingType | null
  /** Preferential: discount in percent, or the final amount. */
  preferentialBy: 'PERCENT' | 'AMOUNT'
  discountPercent: string
  finalAmount: string
}

/** Final amount of a quote form, or null when it cannot be computed yet. */
export function quoteFinalAmount(form: QuoteForm, standardTotal: number): number | null {
  if (form.pricingType === 'STANDARD') return standardTotal
  if (form.pricingType !== 'PREFERENTIAL') return null
  if (form.preferentialBy === 'AMOUNT') {
    const amount = Number(form.finalAmount)
    return form.finalAmount.trim() && Number.isFinite(amount) ? Math.round(amount) : null
  }
  const percent = Number(form.discountPercent)
  return form.discountPercent.trim() && Number.isFinite(percent) ? Math.round(standardTotal * (1 - percent / 100)) : null
}

/** Field errors of the quote form as i18n keys ("warranty"). A preferential price is lower than the standard one. */
export function quoteErrors(form: QuoteForm, standardTotal: number) {
  const errors: Partial<Record<'pricingType' | 'value', string>> = {}
  if (!form.pricingType) errors.pricingType = 'quote.validation.typeRequired'
  if (form.pricingType === 'PREFERENTIAL') {
    const final = quoteFinalAmount(form, standardTotal)
    if (final === null) errors.value = 'quote.validation.valueRequired'
    else if (form.preferentialBy === 'PERCENT' && !(Number(form.discountPercent) > 0 && Number(form.discountPercent) < 100)) errors.value = 'quote.validation.percentRange'
    else if (!(final >= 0 && final < standardTotal)) errors.value = 'quote.validation.amountRange'
  }
  return errors
}

// ---- QC verification (UC-QC-05) ------------------------------------------------------------------

export function canVerify(request: RequestState): boolean {
  return request.requestStatus === WARRANTY_REQUEST_STATUS.ACCEPTED && request.processingStatus === WARRANTY_PROCESSING.AWAITING_QC
}

/** QC asks for the physical lens when the photos are inconclusive; not once it is on its way or at the lab. */
export function canRequestPhysicalLens(request: RequestState & Pick<WarrantyRequestRow, 'oldLensStatus'>): boolean {
  return canVerify(request) && request.oldLensStatus === 'NOT_REQUIRED'
}

export interface QcVerificationForm {
  inspectionMode: InspectionMode | null
  symptomGroup: SymptomGroup | null
  faultAttribution: FaultAttribution | null
  recommendedResult: LabDecisionResult | null
  measurements: LensmeterReading[]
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

/** Errors of the QC verification form; measurements are required per defective eye for a physical inspection. */
export function qcVerificationErrors(form: QcVerificationForm, defectEyes: EyeSide[]) {
  const errors: Partial<Record<'inspectionMode' | 'symptomGroup' | 'faultAttribution' | 'recommendedResult' | 'measurements' | 'conclusion', string>> = {}
  if (!form.inspectionMode) errors.inspectionMode = 'qcVerify.validation.required'
  if (!form.symptomGroup) errors.symptomGroup = 'qcVerify.validation.required'
  if (!form.faultAttribution) errors.faultAttribution = 'qcVerify.validation.required'
  if (!form.recommendedResult) errors.recommendedResult = 'qcVerify.validation.required'
  if (form.inspectionMode === 'PHYSICAL') {
    const missing = defectEyes.some(eye => !form.measurements.some(reading => reading.eye === eye))
    if (missing || form.measurements.some(reading => Object.keys(readingErrors(reading)).length)) errors.measurements = 'qcVerify.validation.incomplete'
  }
  const conclusion = form.conclusion.trim()
  if (conclusion.length < CONCLUSION_MIN) errors.conclusion = 'qcVerify.validation.incomplete'
  else if (form.conclusion.length > NOTE_MAX) errors.conclusion = 'qcVerify.validation.tooLong'
  return errors
}

// ---- Lab Leader (UC-LL-12) -------------------------------------------------------------------------

export function canDecide(request: Pick<WarrantyRequestRow, 'processingStatus'>): boolean {
  return request.processingStatus === WARRANTY_PROCESSING.AWAITING_LAB_DECISION
}

/** A repeat claim gets a free Rework only once the old lens is back at the lab (GBR-CS-02). */
export function canApproveFree(request: Pick<WarrantyRequestRow, 'repeatClaim' | 'oldLensStatus'>): boolean {
  return !(request.repeatClaim && request.oldLensStatus !== 'RECEIVED_AT_LAB')
}

/** Chargeable: the price must be final (standard, or preferential approved by the Director) and the dealer must agree. */
function chargeableReady(request: WarrantyRequestRow): boolean {
  return request.dealerResponse === 'AGREED' && isPriceFinal(request.pricing)
}

export function canRelease(request: WarrantyRequestRow): boolean {
  if (request.release) return false
  if (request.processingStatus === WARRANTY_PROCESSING.APPROVED_FREE) return true
  return request.processingStatus === WARRANTY_PROCESSING.CHARGEABLE && chargeableReady(request)
}

/** i18n key ("warranty") explaining why Release is not available, or null. */
export function releaseBlockReason(request: WarrantyRequestRow): string | null {
  if (request.release) return 'release.blocked.released'
  if (request.processingStatus === WARRANTY_PROCESSING.APPROVED_FREE) return null
  if (request.processingStatus !== WARRANTY_PROCESSING.CHARGEABLE) return 'release.blocked.notApproved'
  if (!request.pricing) return 'release.blocked.quotePending'
  if (request.pricing.type === 'PREFERENTIAL' && request.pricing.preferentialApproval !== 'APPROVED') {
    return request.pricing.preferentialApproval === 'REJECTED' ? 'release.blocked.priceRejected' : 'release.blocked.pricePending'
  }
  if (request.dealerResponse === 'DECLINED') return 'release.blocked.dealerDeclined'
  if (request.dealerResponse !== 'AGREED') return 'release.blocked.dealerPending'
  return null
}

/** Chargeable request still waiting for the dealer or the price: shown read-only with this badge. */
export function isWaitingDealerOrPrice(request: WarrantyRequestRow): boolean {
  return request.processingStatus === WARRANTY_PROCESSING.CHARGEABLE && !request.release && !chargeableReady(request)
}

/**
 * Suggested mode of a free Rework: within REWORK_REUSE_ORIGINAL_DAYS of the JOB date → reuse the original order and JOB;
 * later → new warranty order "<code>-BH" with a new LensWare JOB. The Lab Leader may change it.
 */
export function suggestProductionMode(request: Pick<WarrantyRequestRow, 'jobRecordedAt' | 'processingStatus'>, today = todayIso()): ProductionMode {
  if (request.processingStatus === WARRANTY_PROCESSING.CHARGEABLE) return PRODUCTION_MODE.NEW_CHARGEABLE_ORDER
  const days = Math.round((Date.parse(today) - Date.parse(factoryDay(request.jobRecordedAt))) / 86_400_000)
  return days <= REWORK_REUSE_ORIGINAL_DAYS ? PRODUCTION_MODE.REUSE_ORIGINAL : PRODUCTION_MODE.NEW_BH_ORDER
}

/** Free: original order + JOB or a "-BH" order. Chargeable: always a new order with a normal code. */
export function releaseModes(request: Pick<WarrantyRequestRow, 'processingStatus'>): ProductionMode[] {
  return request.processingStatus === WARRANTY_PROCESSING.CHARGEABLE
    ? [PRODUCTION_MODE.NEW_CHARGEABLE_ORDER]
    : [PRODUCTION_MODE.REUSE_ORIGINAL, PRODUCTION_MODE.NEW_BH_ORDER]
}

export interface DecisionForm {
  result: LabDecisionResult | null
  eyes: EyeSide[]
  reason: string
  note: string
}

/** Field errors of the Decide dialog as i18n keys ("warranty"); empty object when valid. */
export function decisionErrors(form: DecisionForm, request: Pick<WarrantyRequestRow, 'defectEyes' | 'repeatClaim' | 'oldLensStatus'>) {
  const errors: Partial<Record<'result' | 'eyes' | 'reason' | 'note', string>> = {}
  if (!form.result) errors.result = 'decide.validation.resultRequired'
  else if (form.result === LAB_DECISION_RESULT.FREE && !canApproveFree(request)) errors.result = 'decide.repeatBlocksFree'
  if (form.result && form.result !== LAB_DECISION_RESULT.REJECTED) {
    if (!form.eyes.length) errors.eyes = 'decide.validation.eyesRequired'
    else if (form.eyes.some(eye => !request.defectEyes.includes(eye))) errors.eyes = 'decide.validation.eyesInvalid'
  }
  const reason = form.reason.trim()
  if (form.result === LAB_DECISION_RESULT.REJECTED && reason.length < REJECT_REASON_MIN) errors.reason = 'decide.validation.reasonTooShort'
  if (form.reason.length > REJECT_REASON_MAX) errors.reason = 'decide.validation.tooLong'
  if (form.note.length > NOTE_MAX) errors.note = 'decide.validation.tooLong'
  return errors
}

/** Repeat claim banner (MSG-CS-01) and expired banner (MSG-CS-02) shown to CS. */
export function requestWarnings(request: Pick<WarrantyRequestDetail, 'repeatClaim' | 'warrantyValidUntil'>, today = todayIso()) {
  return { repeat: request.repeatClaim, expired: isWarrantyExpired(request.warrantyValidUntil, today) }
}
