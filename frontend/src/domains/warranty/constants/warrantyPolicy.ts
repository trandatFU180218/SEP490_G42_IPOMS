import type { StatusTone } from '@/components/common/StatusBadge'
import { REWORK_REUSE_ORIGINAL_DAYS, TECHNICAL_REASON_MIN_LENGTH } from '@/constants/productionRules'
import {
  LAB_DECISION_RESULT,
  PRODUCTION_MODE,
  WARRANTY_PROCESSING,
  type LabDecisionResult,
  type ProductionMode,
  type WarrantyProcessingStatus,
  type WarrantyRequestRow,
} from '@/types/warranty'
import type { EyeSide } from '@/types/production'

/**
 * Warranty rules for the Lab Leader (UC-LL-12, new flow: the Lab Leader makes the final decision).
 * Components read every rule from here; labels live in locales/<lang>/warranty.json.
 */

export { REWORK_REUSE_ORIGINAL_DAYS }
export const REJECT_REASON_MAX = 255
export const NOTE_MAX = 255
export const WARRANTY_PAGE_SIZE = 20
/** Rejection needs a technical explanation (GBR-LL-21, GBR-LL-31). */
export const REJECT_REASON_MIN = TECHNICAL_REASON_MIN_LENGTH

/** Label key (namespace "warranty") and badge color of every processing status. */
export const PROCESSING_PRESENTATION: Record<WarrantyProcessingStatus, { labelKey: string; tone: StatusTone }> = {
  AWAITING_QC: { labelKey: 'processing.AWAITING_QC', tone: 'neutral' },
  AWAITING_LAB_DECISION: { labelKey: 'processing.AWAITING_LAB_DECISION', tone: 'warning' },
  APPROVED_FREE: { labelKey: 'processing.APPROVED_FREE', tone: 'success' },
  CHARGEABLE: { labelKey: 'processing.CHARGEABLE', tone: 'info' },
  REJECTED: { labelKey: 'processing.REJECTED', tone: 'danger' },
  CLOSED: { labelKey: 'processing.CLOSED', tone: 'neutral' },
}

export function canDecide(request: Pick<WarrantyRequestRow, 'processingStatus'>): boolean {
  return request.processingStatus === WARRANTY_PROCESSING.AWAITING_LAB_DECISION
}

/** A repeat claim gets a free Rework only once the old lens is back at the lab (file 00 §5, §13). */
export function canApproveFree(request: Pick<WarrantyRequestRow, 'repeatClaim' | 'oldLensStatus'>): boolean {
  return !(request.repeatClaim && request.oldLensStatus !== 'RECEIVED_AT_LAB')
}

/** Chargeable: the price must be final (standard, or preferential approved by the Director) and the dealer must agree. */
function chargeableReady(request: WarrantyRequestRow): boolean {
  const priceFinal = request.pricing?.type === 'STANDARD' || request.pricing?.preferentialApproval === 'APPROVED'
  return request.dealerResponse === 'AGREED' && priceFinal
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
  if (request.pricing?.type === 'PREFERENTIAL' && request.pricing.preferentialApproval !== 'APPROVED') {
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

/** Today in factory time (Asia/Ho_Chi_Minh), yyyy-MM-dd. */
function todayIso(): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date())
}

/**
 * Suggested production mode: within REWORK_REUSE_ORIGINAL_DAYS of the JOB date → reuse the original order and JOB;
 * later → new warranty order "<code>-BH" with a new LensWare JOB. The Lab Leader may change it.
 */
export function suggestProductionMode(request: Pick<WarrantyRequestRow, 'jobRecordedAt'>, today = todayIso()): ProductionMode {
  const recorded = new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date(request.jobRecordedAt))
  const days = Math.round((Date.parse(today) - Date.parse(recorded)) / 86_400_000)
  return days <= REWORK_REUSE_ORIGINAL_DAYS ? PRODUCTION_MODE.REUSE_ORIGINAL : PRODUCTION_MODE.NEW_BH_ORDER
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
