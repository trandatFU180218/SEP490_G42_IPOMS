/**
 * Enums of the quality domain (one file per domain, docs/api-wiring-guide.md § Enum). Values are the backend enum names
 * (vn.ipoms.entity.enums) = DB V11 CHECK values; labels come from locales/<lang>/*.json, never from these codes.
 */
import type { DefectSource } from '@/types/quality'
import type { QcGate } from '@/types/production'

export { DEFECT_STATUS, DISPOSITION } from '@/types/quality'

/** defect_report.source (backend DefectSource). */
export const DEFECT_SOURCES = ['QC', 'WORKER'] as const satisfies readonly DefectSource[]
/** qc_check.checkpoint (backend QcCheckpoint). */
export const QC_CHECKPOINTS = ['QC1', 'QC2'] as const satisfies readonly QcGate[]
/** qc_check.result (backend QcResult). */
export const QC_RESULTS = ['PASS', 'FAIL'] as const
