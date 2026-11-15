import { SYSTEM_PARAM_DEFAULTS } from '@/constants/systemParams'

/**
 * Production Worker rules that the business (DN) has NOT confirmed yet.
 * Each usage site is marked with "// PENDING: chờ DN chốt – xem workerPolicy.ts".
 */

/** Stages run as a batch ("Start selected" / "Complete selected"); every other stage runs one JOB at a time. */
export { BATCH_STAGE_CODES } from '@/constants/productionRules'

/**
 * Optional machine on Complete (file 00 §3: "máy tùy chọn"). There is no machine catalog yet, so it is a free-text
 * field stored in process.machine. Switch to a picker once the catalog exists.
 */
export const MACHINE_SELECT_ENABLED = true
export const MACHINE_MAX_LENGTH = 50

/** System parameter holding the station idle timeout in minutes, and the fallback when it is missing. */
export const IDLE_PARAM_KEY = 'STATION_IDLE_MINUTES'
export const IDLE_DEFAULT_MINUTES = SYSTEM_PARAM_DEFAULTS.STATION_IDLE_MINUTES

/**
 * Complete dialog pre-fills OK = lenses of the JOB, NG = 0. The rule says OK and NG are required; whether a
 * pre-filled value counts as "entered" is not confirmed. false leaves both fields empty.
 */
// PENDING: chờ DN chốt – OK/NG điền sẵn có tính là bắt buộc nhập không.
export const PREFILL_OK_NG = true

/** Completion note and defect description limit. */
export const NOTE_MAX_LENGTH = 255

/**
 * Stage 5 is printing → QC2 → packing (file 00 §3). How Start/Complete are scanned around QC2 is CHƯA BIẾT.
 * 'TWO_SCANS' (prototype v15): printing is started and completed, QC2 passes the JOB, then packing is started and
 * completed. The server drives it through JobResponse.step; the station only shows the step.
 */
// PENDING: chờ DN chốt cách ghi Start/Complete quanh QC2.
export const QC2_SCAN_MODE = 'TWO_SCANS' as const
