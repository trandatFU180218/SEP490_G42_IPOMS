import type { JobLensResponse } from '@/types/production'
import { DISPOSITION, type DefectEye, type DefectReportDetailResponse, type DispositionCode } from '@/types/quality'

/**
 * Remake / Rework wording (file 00 §1.1). Code uses the DB V11 codes REMAKE (new blank) / REWORK (same lens) / REJECTED.
 * The word shown for each code is chosen here only:
 * - false (default, DN meaning): REMAKE = "Remake", REWORK = "Rework".
 * - true: keep the swapped words of the Report 3 spec (REMAKE = "Rework", REWORK = "Remake").
 * Every label is shown with a description of what happens, so the meaning stays clear either way.
 */
// PENDING: chờ nhóm chốt có giữ nhãn đảo của spec hay không.
export const SPEC_SWAPPED_TERMS = false

const TERM: Record<DispositionCode, 'remake' | 'rework' | 'reject'> = SPEC_SWAPPED_TERMS
  ? { REMAKE: 'rework', REWORK: 'remake', CANCELLED: 'reject' }
  : { REMAKE: 'remake', REWORK: 'rework', CANCELLED: 'reject' }

/** Source of a defect report as an i18n key: worker self-check, or the QC checkpoint (DB V11 source + checkpoint). */
export function defectSourceKey(report: Pick<DefectReportDetailResponse, 'source' | 'checkpoint'>): string {
  return report.source === 'WORKER' ? 'disposition.source.WORKER' : `disposition.source.${report.checkpoint ?? 'QC'}`
}

/** i18n keys in the "quality" namespace: the short label and the description that goes with it. */
export function dispositionLabelKey(code: DispositionCode): string {
  return `disposition.terms.${TERM[code]}`
}
export function dispositionDescriptionKey(code: DispositionCode): string {
  return `disposition.descriptions.${code}`
}

/** REWORK goes back to Surface (2) or Hard Coat (3) only (file 00 §3; UC-LL-08 note). */
export { REWORK_STAGE_CODES } from '@/constants/productionRules'
/** Maximum REWORK decisions per JOB. CHƯA BIẾT (file 00 §3), so there is no limit. */
// PENDING: chờ DN chốt giới hạn số lần Rework.
export const REWORK_MAX_TIMES: number | null = null
/** Reject needs a technical explanation of at least 20 characters (GBR-LL-21). */
export { TECHNICAL_REASON_MIN_LENGTH as REJECT_REASON_MIN_LENGTH } from '@/constants/productionRules'
export const DISPOSITION_REASON_MAX_LENGTH = 255

/** Why REWORK is not offered, as an i18n key, or null when it is. AR is never applied twice (GBR-CM-26). */
export function sameLensBlockKey(report: Pick<DefectReportDetailResponse, 'arCoated' | 'reworkCount'>): string | null {
  if (report.arCoated) return 'disposition.blocked.arCoated'
  if (REWORK_MAX_TIMES !== null && report.reworkCount >= REWORK_MAX_TIMES) return 'disposition.blocked.reworkLimit'
  return null
}

/** Lens statuses that no longer keep the old JOB open (the server's check before a remake). */
const LENS_DONE_ON_OLD_JOB = new Set<string>(['PASS_2', 'READY_TO_DELIVERY', 'DELIVERED', 'REMADE', 'CANCELLED'])

/**
 * A remake keeps the old JOB number by default (GBR-LL-26). When one eye is remade while the other is still made on the
 * old JOB, that JOB stays open and its number is taken (one open JOB per number, GBR-LL-04), so the Lab Leader enters
 * the new number from LensWare; the server refuses the old one (409 JOB_NUMBER_IN_USE). null while the lenses are not
 * known: the old number is shown and the server decides.
 */
export function remakeNeedsNewJobNumber(lenses: readonly JobLensResponse[] | undefined, eye: DefectEye): boolean | null {
  if (!lenses) return null
  if (eye === 'BOTH') return false
  return lenses.some(lens => lens.eye !== eye && !LENS_DONE_ON_OLD_JOB.has(lens.lensStatus))
}

/** Decisions the Lab Leader may take for this report. */
export function allowedDispositions(report: Pick<DefectReportDetailResponse, 'arCoated' | 'reworkCount'>): DispositionCode[] {
  return [DISPOSITION.REMAKE, ...(sameLensBlockKey(report) ? [] : [DISPOSITION.REWORK]), DISPOSITION.REJECTED]
}
