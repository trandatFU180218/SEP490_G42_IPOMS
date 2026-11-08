import { DISPOSITION, type DefectReportDetailResponse, type DispositionCode } from '@/types/quality'

/**
 * Remake / Rework wording (file 00 §1.1). Code always uses the meaning codes NEW_BLANK / SAME_LENS / REJECT_ITEM.
 * The word shown for each code is chosen here only:
 * - false (default, DN meaning): NEW_BLANK = "Remake", SAME_LENS = "Rework".
 * - true: keep the swapped words of the Report 3 spec (NEW_BLANK = "Rework", SAME_LENS = "Remake").
 * Every label is shown with a description of what happens, so the meaning stays clear either way.
 */
// PENDING: chờ nhóm chốt có giữ nhãn đảo của spec hay không.
export const SPEC_SWAPPED_TERMS = false

const TERM: Record<DispositionCode, 'remake' | 'rework' | 'reject'> = SPEC_SWAPPED_TERMS
  ? { NEW_BLANK: 'rework', SAME_LENS: 'remake', REJECT_ITEM: 'reject' }
  : { NEW_BLANK: 'remake', SAME_LENS: 'rework', REJECT_ITEM: 'reject' }

/** i18n keys in the "quality" namespace: the short label and the description that goes with it. */
export function dispositionLabelKey(code: DispositionCode): string {
  return `disposition.terms.${TERM[code]}`
}
export function dispositionDescriptionKey(code: DispositionCode): string {
  return `disposition.descriptions.${code}`
}

/** SAME_LENS goes back to Surface (2) or Hard Coat (3) only (file 00 §3; UC-LL-08 note). */
export { REWORK_STAGE_CODES } from '@/constants/productionRules'
/** Maximum SAME_LENS decisions per JOB. CHƯA BIẾT (file 00 §3), so there is no limit. */
// PENDING: chờ DN chốt giới hạn số lần Rework.
export const REWORK_MAX_TIMES: number | null = null
/** Reject needs a technical explanation of at least 20 characters (GBR-LL-21). */
export { TECHNICAL_REASON_MIN_LENGTH as REJECT_REASON_MIN_LENGTH } from '@/constants/productionRules'
export const DISPOSITION_REASON_MAX_LENGTH = 255

/** Why SAME_LENS is not offered, as an i18n key, or null when it is. AR is never applied twice (GBR-CM-26). */
export function sameLensBlockKey(report: Pick<DefectReportDetailResponse, 'arCoated' | 'reworkCount'>): string | null {
  if (report.arCoated) return 'disposition.blocked.arCoated'
  if (REWORK_MAX_TIMES !== null && report.reworkCount >= REWORK_MAX_TIMES) return 'disposition.blocked.reworkLimit'
  return null
}

/** Decisions the Lab Leader may take for this report. */
export function allowedDispositions(report: Pick<DefectReportDetailResponse, 'arCoated' | 'reworkCount'>): DispositionCode[] {
  return [DISPOSITION.NEW_BLANK, ...(sameLensBlockKey(report) ? [] : [DISPOSITION.SAME_LENS]), DISPOSITION.REJECT_ITEM]
}
