import { FAIL_1_LAST_STAGE_SEQ } from '@/constants/productionRules'
import type { FailLevel } from '@/types/quality'

/**
 * QC rules that the business (DN) has NOT confirmed yet. Usage sites are marked
 * "// PENDING: chờ DN chốt – xem qcPolicy.ts".
 */

/** Pass / Fail per pair or per eye is CHƯA BIẾT (file 00 §3); the prototype passes or fails the whole JOB (pair). */
export const QC_RESULT_UNIT = 'PAIR' as const

/** QC may close a worker self-check report as "not a defect"; the JOB then resumes. The spec has no such branch. */
export const QC_CAN_DISMISS_SELF_CHECK = true

/** Self-check reports have no QC gate: before or at Surface counts as FAIL 1, later stages as FAIL 2. */
export function selfCheckFailLevel(stageSeqNo: number): FailLevel {
  return stageSeqNo <= FAIL_1_LAST_STAGE_SEQ ? 'FAIL_1' : 'FAIL_2'
}

/** Lensmeter readings are free text until the tolerance table (GBR-QC-02) is known. */
export const MEASUREMENTS_MAX_LENGTH = 255
/** Dismiss reason length, same as other reasons. */
export const DISMISS_REASON_MAX_LENGTH = 255
