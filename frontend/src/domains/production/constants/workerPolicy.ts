import { STAGE_CODE } from './productionRoute'

/**
 * Production Worker rules that the business (DN) has NOT confirmed yet.
 * Each usage site is marked with "// PENDING: chờ DN chốt – xem workerPolicy.ts".
 */

/** Stages run as a batch ("Start selected" / "Complete selected"); every other stage runs one JOB at a time. */
export const BATCH_STAGE_CODES: readonly string[] = [STAGE_CODE.HARD_COAT, STAGE_CODE.AR_COAT]

/** Machine picker on Start/Complete. Off until a machine catalog exists. */
export const MACHINE_SELECT_ENABLED = false

/** System parameter holding the station idle timeout in minutes, and the fallback when it is missing. */
export const IDLE_PARAM_KEY = 'IDLE'
export const IDLE_DEFAULT_MINUTES = 5

/** Completion note and defect description limit. */
export const NOTE_MAX_LENGTH = 255
