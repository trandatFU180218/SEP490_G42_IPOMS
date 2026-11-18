import { SYSTEM_PARAM_DEFAULTS } from '@/constants/systemParams'

/**
 * Production Worker rules that the business (DN) has NOT confirmed yet.
 * Each usage site is marked with "// PENDING: chờ DN chốt – xem workerPolicy.ts".
 */

/** Stages run as a batch ("Start selected" / "Complete selected"); every other stage runs one JOB at a time. */
export { BATCH_STAGE_CODES } from '@/constants/productionRules'

/** System parameter holding the station idle timeout in minutes, and the fallback when it is missing. */
export const IDLE_PARAM_KEY = 'STATION_IDLE_MINUTES'
export const IDLE_DEFAULT_MINUTES = SYSTEM_PARAM_DEFAULTS.STATION_IDLE_MINUTES

/**
 * Complete has no OK / NG, machine or note input (develop 17/11, chốt 17/11). NG is recorded when the worker reports a
 * defect during a running stage: that execution becomes STOPPED, ng_qty = reported eyes (BOTH = 2), stop_reason "Defect
 * reported"; a FINISHED execution has OK = lenses of the JOB, NG = 0. KPI: output counts FINISHED executions only, NG every
 * execution. stage_execution has no machine / note column (DB V11). Report 3 UC-WK-02 8.1, 8.2, 11.1 still describe the input.
 */
export const NG_FROM_WORKER_REPORTS = true

/** Worker defect description (defect_report.description VARCHAR(500), optional). */
export const DEFECT_DESCRIPTION_MAX_LENGTH = 500
