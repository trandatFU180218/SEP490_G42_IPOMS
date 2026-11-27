import { passedQc1, passedQc2 } from '@/constants/productionRules'
import { LAB_ORDER_STATUS, type JobResponse, type QcGate } from '@/types/production'
import { STAGE_CODE } from './orderStages'
import { BATCH_STAGE_CODES } from './workerPolicy'
import { JOB_DISPLAY_STATUS, jobDisplayStatus, type JobDisplayStatus } from './productionEnums'

/**
 * Confirmed JOB rules for the worker station (UC-WK-01…05) and the QC gates G1–G5 (phương án C, chốt 16/11). The server
 * checks them again on every action; the screen uses them to hide or disable buttons and to explain why. Return values
 * are i18n keys in "production".
 */

/** States a worker can scan into the station list; a JOB waiting for QC stays listed with "Waiting QC1 / QC2". */
const SCANNABLE: readonly JobDisplayStatus[] = [JOB_DISPLAY_STATUS.NOT_STARTED, JOB_DISPLAY_STATUS.IN_PROGRESS, JOB_DISPLAY_STATUS.WAITING_QC]
/** States from which a worker can still report a defect (a stopped JOB already has an open report). */
const REPORTABLE: readonly JobDisplayStatus[] = [JOB_DISPLAY_STATUS.NOT_STARTED, JOB_DISPLAY_STATUS.IN_PROGRESS]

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

/** QC step the JOB is waiting for (G2 / G4), or null: shown instead of Start ("Waiting QC1" / "Waiting QC2"). */
export function waitingQcGate(job: JobResponse): QcGate | null {
  return jobDisplayStatus(job) === JOB_DISPLAY_STATUS.WAITING_QC ? job.qcGate ?? 'QC1' : null
}

/** Why Start is not allowed, or null. */
export function startBlock(job: JobResponse): string | null {
  if (job.orderStatus === LAB_ORDER_STATUS.CANCELLED) return 'job.scan.orderCancelled'
  const gate = waitingQcGate(job)
  if (gate) return `job.rules.waiting${gate}`
  if (jobDisplayStatus(job) !== JOB_DISPLAY_STATUS.NOT_STARTED) return 'job.rules.notStartable'
  if (job.hasPendingRecall) return 'job.rules.recallPending'
  // G3: Hard Coat starts only when every lens of the JOB passed QC1 (a Rework sent back to Hard Coat keeps REWORK lenses).
  const lenses = (job.lenses ?? []).map(lens => lens.lensStatus)
  if (job.stage.stageCode === STAGE_CODE.HARD_COAT && lenses.length && !lenses.includes('REWORK') && !passedQc1(lenses)) return 'job.rules.waitingQC1'
  if (job.stage.stageCode === STAGE_CODE.AR_COAT && job.arCoated) return 'job.rules.arCoatedOnce'
  // G5: stage 5 starts only after every lens passed QC2.
  if (job.stage.stageCode === STAGE_CODE.PRINTING_PACKING && lenses.length && !passedQc2(lenses)) return 'job.rules.waitingQC2'
  return null
}

/** Why Complete is not allowed, or null. GBR-WK-01: only the worker who started the stage (or the batch) completes it. */
export function completeBlock(job: JobResponse, employeeId: number | null | undefined): string | null {
  if (jobDisplayStatus(job) !== JOB_DISPLAY_STATUS.IN_PROGRESS) return 'job.rules.startFirst'
  if (!isOwner(job, employeeId)) return isBatchStage(job.stage.stageCode) ? 'job.rules.batchOwnerOnly' : 'job.rules.ownerOnly'
  return null
}

export function canReportDefect(job: JobResponse): boolean {
  return REPORTABLE.includes(jobDisplayStatus(job)) && !job.hasOpenDefect
}

/**
 * Batch rule (coating_batch, GBR-WK-01): one batch stage for every JOB, each JOB passes the single-JOB check; Complete
 * takes one batch (same batch code) started by this worker; the server checks that every JOB of the batch is included.
 */
export function batchBlock(jobs: readonly JobResponse[], action: 'start' | 'complete', employeeId: number | null | undefined): string | null {
  if (!jobs.length) return 'job.batch.empty'
  const stageCode = jobs[0].stage.stageCode
  if (!isBatchStage(stageCode) || jobs.some(job => job.stage.stageCode !== stageCode)) return 'job.batch.mixedStages'
  if (action === 'complete') {
    const ownerBlock = jobs.map(job => completeBlock(job, employeeId)).find(Boolean)
    if (ownerBlock) return ownerBlock === 'job.rules.batchOwnerOnly' ? ownerBlock : 'job.batch.notAvailable'
    if (new Set(jobs.map(job => job.batchCode ?? '')).size > 1) return 'job.batch.mixedBatches'
    return null
  }
  return jobs.some(job => startBlock(job)) ? 'job.batch.notAvailable' : null
}

/**
 * QC station (UC-QC-01/02): a JOB can be taken when it waits at QC1 / QC2. Returns an i18n key in "production", or null.
 */
export function qcScanBlock(job: JobResponse): string | null {
  if (job.orderStatus === LAB_ORDER_STATUS.CANCELLED) return 'job.scan.orderCancelled'
  if (jobDisplayStatus(job) === JOB_DISPLAY_STATUS.WAITING_QC) return null
  return 'job.qcScan.notAtQc'
}
