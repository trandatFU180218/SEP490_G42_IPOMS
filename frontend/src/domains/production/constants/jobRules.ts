import { LAB_ORDER_STATUS, type JobResponse } from '@/types/production'
import { STAGE_CODE } from './productionRoute'
import { BATCH_STAGE_CODES } from './workerPolicy'
import { JOB_DISPLAY_STATUS, jobDisplayStatus, type JobDisplayStatus } from './productionEnums'

/**
 * Confirmed JOB rules for the worker station (UC-WK-01…04). The server checks them again on every action;
 * the screen uses them to hide or disable buttons and to explain why. Return values are i18n keys in "production".
 */

/** States a worker can scan into the station list. */
const SCANNABLE: readonly JobDisplayStatus[] = [JOB_DISPLAY_STATUS.NOT_STARTED, JOB_DISPLAY_STATUS.IN_PROGRESS]
/** States from which a defect can still be reported (a stopped JOB already has an open report). */
const REPORTABLE: readonly JobDisplayStatus[] = [JOB_DISPLAY_STATUS.NOT_STARTED, JOB_DISPLAY_STATUS.IN_PROGRESS, JOB_DISPLAY_STATUS.WAITING_QC]

export function isOwner(job: JobResponse, employeeId: number | null | undefined): boolean {
  return !!job.owner && job.owner.employeeId === employeeId
}

/** Why a scanned JOB cannot enter the list, or null when it can. */
export function scanBlock(job: JobResponse, employeeId: number | null | undefined, listedIds: readonly number[]): string | null {
  if (listedIds.includes(job.id)) return 'job.scan.alreadyListed'
  if (job.orderStatus === LAB_ORDER_STATUS.CANCELLED) return 'job.scan.orderCancelled'
  if (!SCANNABLE.includes(jobDisplayStatus(job))) return `job.scan.blocked.${jobDisplayStatus(job)}`
  if (jobDisplayStatus(job) === JOB_DISPLAY_STATUS.IN_PROGRESS && !isOwner(job, employeeId)) return 'job.scan.ownedByOther'
  return null
}

export function isBatchStage(stageCode: string): boolean {
  return BATCH_STAGE_CODES.includes(stageCode)
}

/** Why Start is not allowed, or null. */
export function startBlock(job: JobResponse): string | null {
  if (job.orderStatus === LAB_ORDER_STATUS.CANCELLED) return 'job.scan.orderCancelled'
  if (jobDisplayStatus(job) !== JOB_DISPLAY_STATUS.NOT_STARTED) return 'job.rules.notStartable'
  if (job.hasPendingChangeRequest) return 'job.rules.changeRequestPending'
  if (job.stage.stageCode === STAGE_CODE.AR_COAT && job.arCoated) return 'job.rules.arCoatedOnce'
  return null
}

/** Why Complete is not allowed, or null. */
export function completeBlock(job: JobResponse, employeeId: number | null | undefined): string | null {
  if (jobDisplayStatus(job) !== JOB_DISPLAY_STATUS.IN_PROGRESS) return 'job.rules.startFirst'
  if (!isOwner(job, employeeId)) return 'job.rules.ownerOnly'
  return null
}

export function canReportDefect(job: JobResponse): boolean {
  return REPORTABLE.includes(jobDisplayStatus(job)) && !job.hasOpenDefect
}

/** Batch rule: same batch stage for every JOB, and each JOB passes the single-JOB check. */
export function batchBlock(jobs: readonly JobResponse[], action: 'start' | 'complete', employeeId: number | null | undefined): string | null {
  if (!jobs.length) return 'job.batch.empty'
  const stageCode = jobs[0].stage.stageCode
  if (!isBatchStage(stageCode) || jobs.some(job => job.stage.stageCode !== stageCode)) return 'job.batch.mixedStages'
  const blocked = jobs.some(job => action === 'start' ? startBlock(job) : completeBlock(job, employeeId))
  return blocked ? 'job.batch.notAvailable' : null
}

/** OK and NG are whole numbers ≥ 0 and add up to the lenses of the JOB. */
export function okNgError(okQty: number, ngQty: number, lensCount: number): string | null {
  if (![okQty, ngQty].every(value => Number.isInteger(value) && value >= 0)) return 'job.complete.invalidQty'
  if (okQty + ngQty !== lensCount) return 'job.complete.qtyMismatch'
  return null
}

/**
 * QC station (UC-QC-01/02): a JOB can be taken when it waits at QC1 / QC2, or when a worker stopped it with a
 * self-check report that QC has to confirm. Returns an i18n key in "production", or null.
 */
export function qcScanBlock(job: JobResponse): string | null {
  if (job.orderStatus === LAB_ORDER_STATUS.CANCELLED) return 'job.scan.orderCancelled'
  if (jobDisplayStatus(job) === JOB_DISPLAY_STATUS.WAITING_QC) return null
  if (jobDisplayStatus(job) === JOB_DISPLAY_STATUS.STOPPED && job.hasOpenDefect) return null
  return 'job.qcScan.notAtQc'
}
