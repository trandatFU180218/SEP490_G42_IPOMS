import { FAIL_1_LAST_STAGE_SEQ } from '@/constants/productionRules'
import type { EyeSide, QcGate } from '@/types/production'
import type { DefectEye, FailLevel, QcEyeInspection, QcInspectionRequest, QcResult } from '@/types/quality'

/**
 * QC rules for UC-QC-01/02. QC records PASS / FAIL per eye (qc_inspection per job_lens, chốt 17/11) with optional lensmeter
 * readings; the rules the business (DN) has NOT confirmed yet are marked PENDING.
 */

/** QC may close a worker self-check report as "not a defect"; the JOB then resumes. PENDING: the spec / DB have no such branch. */
export const QC_CAN_DISMISS_SELF_CHECK = true

/** Self-check reports have no QC gate: up to stage 2 Surface (QC1) counts as FAIL 1, later stages as FAIL 2. */
export function selfCheckFailLevel(stageSeqNo: number): FailLevel {
  return stageSeqNo <= FAIL_1_LAST_STAGE_SEQ ? 'FAIL_1' : 'FAIL_2'
}

/** Dismiss reason length, same as other reasons. */
export const DISMISS_REASON_MAX_LENGTH = 255
/** defect_report.description and qc_inspection.remarks: VARCHAR(500), optional. */
export const QC_TEXT_MAX_LENGTH = 500

/**
 * Lensmeter readings (qc_inspection.measured_sph / _cyl DECIMAL(5,2), measured_axis SMALLINT): optional; SPH / CYL with at
 * most 2 decimals in the range of order_eye, AXIS a whole number 0–180. PENDING: tolerance table (GBR-QC-02) not known, so
 * the readings do not decide PASS / FAIL.
 */
export const READING_LIMITS = { power: 30, axisMin: 0, axisMax: 180 } as const

export type ReadingErrors = Partial<Record<'measuredSph' | 'measuredCyl' | 'measuredAxis', string>>

const twoDecimals = (value: number) => Math.abs(Math.round(value * 100) - value * 100) < 1e-6

/** i18n keys ("quality") of invalid readings of one eye; empty when valid. */
export function readingErrors(eye: Pick<QcEyeInspection, 'measuredSph' | 'measuredCyl' | 'measuredAxis'>): ReadingErrors {
  const errors: ReadingErrors = {}
  for (const key of ['measuredSph', 'measuredCyl'] as const) {
    const value = eye[key]
    if (value !== null && (!Number.isFinite(value) || Math.abs(value) > READING_LIMITS.power || !twoDecimals(value))) errors[key] = 'qc.validation.power'
  }
  const axis = eye.measuredAxis
  if (axis !== null && (!Number.isInteger(axis) || axis < READING_LIMITS.axisMin || axis > READING_LIMITS.axisMax)) errors.measuredAxis = 'qc.validation.axis'
  return errors
}

/** Text drafts of one eye; parsed to QcEyeInspection on submit. result null = not chosen yet. */
export interface EyeInspectionDraft { result: QcResult | null; sph: string; cyl: string; axis: string }
export const EMPTY_EYE_DRAFT: EyeInspectionDraft = { result: null, sph: '', cyl: '', axis: '' }
const parse = (text: string) => (text.trim() === '' ? null : Number(text.replace(',', '.')))
/** Draft → request row (null readings when empty). */
export function toEyeInspection(eye: EyeSide, draft: EyeInspectionDraft): QcEyeInspection {
  return { eye, result: draft.result ?? 'PASS', measuredSph: parse(draft.sph), measuredCyl: parse(draft.cyl), measuredAxis: parse(draft.axis) }
}

/** Eye of the defect report from the FAIL eyes (R, L, or BOTH), or null when every eye passed. */
export function failedEye(eyes: readonly Pick<QcEyeInspection, 'eye' | 'result'>[]): DefectEye | null {
  const failed = eyes.filter(eye => eye.result === 'FAIL').map(eye => eye.eye)
  if (!failed.length) return null
  return failed.length > 1 ? 'BOTH' : failed[0]
}

/** Every eye of the JOB passed ("Đạt cả cặp" records PASS for each eye at once). */
export const allPassed = (eyes: readonly Pick<QcEyeInspection, 'result'>[]) => eyes.length > 0 && eyes.every(eye => eye.result === 'PASS')

/** Request of the gate with one row per eye of the JOB, in R, L order. */
export function inspectionRequest(checkpoint: QcGate, eyes: readonly QcEyeInspection[]): QcInspectionRequest {
  const order: Record<EyeSide, number> = { R: 0, L: 1 }
  return { checkpoint, eyes: [...eyes].sort((a, b) => order[a.eye] - order[b.eye]) }
}
