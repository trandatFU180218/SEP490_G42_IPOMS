import type { JobDisplayStatus, LabOrderStatus, LensStatus, ProductionJobStatus, QcGate, StageExecutionStatus } from '@/types/production'
import { factoryDay } from './warrantyRules'
import { systemParamNumber } from './systemParams'

/**
 * Rule values read by both the domain policy files and the dev mock (services/mock), so a value changes in one
 * place. Domains re-export them from their policy files (labLeaderPolicy.ts, workerPolicy.ts, disposition.ts,
 * qcPolicy.ts); screens keep importing from there. Values marked PENDING are not confirmed by the business yet.
 */

/** Backend enums of a JOB (DB V11), in seed order: value lists for filters and the translations (job.backend.*). */
export const PRODUCTION_JOB_STATUSES = ['ACTIVE', 'COMPLETED', 'STOPPED'] as const satisfies readonly ProductionJobStatus[]
export const STAGE_EXECUTION_STATUSES = ['NOT_STARTED', 'IN_PROCESS', 'FINISHED', 'STOPPED'] as const satisfies readonly StageExecutionStatus[]
export const LENS_STATUSES = ['IN_PRODUCTION', 'WAITING_QC1', 'PASS_1', 'FAIL_1', 'WAITING_QC2', 'PASS_2', 'FAIL_2', 'REWORK', 'REMADE', 'CANCELLED',
  'READY_TO_DELIVERY', 'DELIVERED'] as const satisfies readonly LensStatus[]

/** Station statuses (derived): labels job.status.<code>. */
export const JOB_DISPLAY_STATUS = {
  NOT_STARTED: 'NOT_STARTED',
  IN_PROGRESS: 'IN_PROGRESS',
  WAITING_QC: 'WAITING_QC',
  STOPPED: 'STOPPED',
  FAIL: 'FAIL',
  FINISHED: 'FINISHED',
  REPLACED: 'REPLACED',
  CANCELLED: 'CANCELLED',
} as const satisfies Record<JobDisplayStatus, JobDisplayStatus>

export interface JobStatuses { jobStatus: ProductionJobStatus; stageStatus: StageExecutionStatus; lensStatus: LensStatus }

const FAILED_LENS: readonly LensStatus[] = ['FAIL_1', 'FAIL_2']
/** Lenses that passed QC2 (stage 5 may still have to run, see jobDisplayStatus). */
const DONE_LENS: readonly LensStatus[] = ['PASS_2', 'READY_TO_DELIVERY', 'DELIVERED']

// ---- QC gates (file 00 §3; BE WorkerStationServiceImpl / QcInspectionServiceImpl) -----------------------------------
// G1: a stage starts when the previous stage of the order's stages is FINISHED (server).
// G2: QC1 is recorded when stage 2 Surface is FINISHED → lenses WAITING_QC1.
// G3: stage 3 Hard Coat starts when every lens of the JOB is PASS_1.
// G4: QC2 is recorded when the last coating stage is FINISHED (stage 4 AR Coat) → lenses WAITING_QC2.
// G5: stage 5 Printing & Packing starts when lenses are PASS_2. Ready to delivery (packing, UC-WK-05) when every lens of
// the order is PASS_2 and stage 5 is FINISHED.

/** QC step reached when a stage finishes (G2, G4), or null. routeStageCodes: the stages of the order. */
export function qcGateAfterStage(stageCode: string, routeStageCodes: readonly string[]): QcGate | null {
  if (stageCode === 'SURFACE') return 'QC1'
  if (stageCode === 'AR_COAT') return 'QC2'
  // PENDING: file 00 §3 does not name the checkpoint of a route without AR Coat (Coat One): after Hard Coat, as the BE.
  if (stageCode === 'HARD_COAT' && !routeStageCodes.includes('AR_COAT')) return 'QC2'
  return null
}
/** Lens status set when the stage of a gate finishes. */
export const WAITING_LENS_OF_GATE: Readonly<Record<QcGate, LensStatus>> = { QC1: 'WAITING_QC1', QC2: 'WAITING_QC2' }
/** Lens status after a QC PASS / FAIL at each gate. */
export const PASS_LENS_OF_GATE: Readonly<Record<QcGate, LensStatus>> = { QC1: 'PASS_1', QC2: 'PASS_2' }
export const FAIL_LENS_OF_GATE: Readonly<Record<QcGate, LensStatus>> = { QC1: 'FAIL_1', QC2: 'FAIL_2' }
/** QC queues: lens statuses of a JOB whose latest record of stage 2 (QC1) / the last coating stage (QC2) is FINISHED. */
export const QC_QUEUE_LENS: Readonly<Record<QcGate, readonly LensStatus[]>> = {
  QC1: ['IN_PRODUCTION', 'REWORK', 'WAITING_QC1'],
  QC2: ['PASS_1', 'WAITING_QC2'],
}

/** QC step the JOB is waiting for, from its lens statuses (WAITING_QC1 / WAITING_QC2), or null. */
export function qcGateOf(lensStatuses: readonly LensStatus[]): QcGate | null {
  if (lensStatuses.includes('WAITING_QC1')) return 'QC1'
  if (lensStatuses.includes('WAITING_QC2')) return 'QC2'
  return null
}
/** G3: every lens of the JOB passed QC1 (a lens already past QC2 counts too). */
export const passedQc1 = (lensStatuses: readonly LensStatus[]) => lensStatuses.length > 0 && lensStatuses.every(status => status === 'PASS_1' || DONE_LENS.includes(status))
/** G5: every lens of the order passed QC2. */
export const passedQc2 = (lensStatuses: readonly LensStatus[]) => lensStatuses.length > 0 && lensStatuses.every(status => status === 'PASS_2')

/**
 * Station label of a JOB from the three backend enums.
 * PENDING (not confirmed by BE / DN): FE reading of DB V11 + the gates above. REMADE → Replaced, REJECTED → Rejected,
 * COMPLETED / ready / PASS_2 with a FINISHED stage → Finished, FAIL_* → Fail (Lab decision), STOPPED → Stopped (stage/job stopped),
 * WAITING_QC1 / WAITING_QC2 → Waiting QC, IN_PROCESS → In progress, otherwise Not started (a FINISHED
 * stage without a QC wait means the next stage of the order may start, G1).
 * PENDING: develop (17/11) also accepts a ready-made `status` from the server; it wins when it is a known station status.
 */
export function jobDisplayStatus(job: JobStatuses & { status?: string }): JobDisplayStatus {
  if (job.status && Object.values(JOB_DISPLAY_STATUS).includes(job.status as JobDisplayStatus)) {
    return job.status as JobDisplayStatus
  }
  if (job.lensStatus === 'CANCELLED') return 'CANCELLED'
  if (job.lensStatus === 'REMADE') return 'REPLACED'
  // PASS_2 alone does not finish the JOB: stage 5 starts after QC2.
  const stageStillOpen = job.lensStatus === 'PASS_2' && job.stageStatus !== 'FINISHED'
  if (job.jobStatus === 'COMPLETED' || (!stageStillOpen && job.lensStatus && DONE_LENS.includes(job.lensStatus))) return 'FINISHED'
  if (job.lensStatus && FAILED_LENS.includes(job.lensStatus)) return 'FAIL'
  if (job.jobStatus === 'STOPPED' || job.stageStatus === 'STOPPED') return 'STOPPED'
  if (job.lensStatus && qcGateOf([job.lensStatus])) return 'WAITING_QC'
  if (job.stageStatus === 'IN_PROCESS') return 'IN_PROGRESS'
  return 'NOT_STARTED'
}

/**
 * Backend enums for a station status, used by the mock. The mock passes the real lens status (job_lens) when it has one;
 * the fallback keeps one consistent triple per station status. PENDING like jobDisplayStatus.
 */
export function jobStatusesOf(status: JobDisplayStatus, qcGate: QcGate | null = null, lensStatus?: LensStatus): JobStatuses {
  const lens = (fallback: LensStatus) => lensStatus ?? fallback
  switch (status) {
    case 'NOT_STARTED': return { jobStatus: 'ACTIVE', stageStatus: 'NOT_STARTED', lensStatus: lens('IN_PRODUCTION') }
    case 'IN_PROGRESS': return { jobStatus: 'ACTIVE', stageStatus: 'IN_PROCESS', lensStatus: lens('IN_PRODUCTION') }
    case 'WAITING_QC': return { jobStatus: 'ACTIVE', stageStatus: 'FINISHED', lensStatus: lens(WAITING_LENS_OF_GATE[qcGate ?? 'QC1']) }
    case 'STOPPED': return { jobStatus: 'ACTIVE', stageStatus: 'STOPPED', lensStatus: lens('IN_PRODUCTION') }
    case 'FAIL': return { jobStatus: 'ACTIVE', stageStatus: 'FINISHED', lensStatus: lens(FAIL_LENS_OF_GATE[qcGate ?? 'QC1']) }
    case 'FINISHED': return { jobStatus: 'COMPLETED', stageStatus: 'FINISHED', lensStatus: lens('PASS_2') }
    case 'REPLACED': return { jobStatus: 'STOPPED', stageStatus: 'STOPPED', lensStatus: 'REMADE' }
    case 'CANCELLED': return { jobStatus: 'STOPPED', stageStatus: 'STOPPED', lensStatus: 'CANCELLED' }
  }
}

// PENDING: tiêu chí "đơn gấp" chưa chốt (rx_order.is_urgent hay còn N ngày tới hạn, mục A4). Hiện: Urgent HOẶC còn ≤ DUE_SOON_DAYS ngày (kể cả quá hạn).
/** system_parameter DUE_SOON_DAYS (GBR-CM-27, seed 1). */
export const dueSoonDays = () => systemParamNumber('DUE_SOON_DAYS')

/** Order shown as "Due soon" on the Lab screens. Fields the response does not carry are left out. */
export function isDueSoon(order: { isUrgent?: boolean | null; dueDate?: string | null; status?: string | null }, today = factoryDay(new Date())): boolean {
  // A cancelled order has no delivery to hurry. PENDING: other closed statuses (Reject, Success Delivery) once DN confirms.
  if (order.status === 'CANCELLED') return false
  if (order.isUrgent) return true
  if (!order.dueDate) return false
  const days = Math.round((Date.parse(order.dueDate.slice(0, 10)) - Date.parse(today)) / 86_400_000)
  return days <= dueSoonDays()
}

/** GBR-LL-21: rejection / warranty rejection / Cannot produce explanations need at least 20 characters. */
export const TECHNICAL_REASON_MIN_LENGTH = 20

// PENDING: chờ DN chốt – Hủy được tới trạng thái nào (file 00 §2, B2).
export const CANCELLABLE_STATUSES: readonly LabOrderStatus[] = ['RECEIVED', 'WAITING_BLANK', 'READY_FOR_PRODUCTION', 'IN_PROCESS']

// PENDING: chờ DN chốt – Restore về đúng trạng thái trước khi hủy [Nhóm]; hiện đơn đang In Process về Ready for Production.
export const RESTORE_TARGET: Partial<Record<LabOrderStatus, LabOrderStatus>> = { IN_PROCESS: 'READY_FOR_PRODUCTION' }

/**
 * Stages of an order (DB V11 rx_order_stage, GBR-LL-10, decision 15/11): the Lab Leader sets them once for the whole order;
 * every JOB of the order, its remakes and warranty remakes follow them. 5 stages (production_stage 1 Preparation, 2 Surface,
 * 3 Hard Coat, 4 AR Coat, 5 Printing & Packing; codes as the BE ProductionStageResponse): 1, 2, 3, 5 always run (locked);
 * stage 4 AR Coat is ticked when the lens line has a coating with AR (coating.has_ar_coat; Coat One = 0) and can be changed.
 * QC1 / QC2 are QC steps closing stage 2 / the last stage before stage 5 (AR Coat, or Hard Coat without it), not stages.
 */
export const REQUIRED_STAGE_CODES: readonly string[] = ['PREPARATION', 'SURFACE', 'HARD_COAT', 'PRINTING_PACKING']
export const OPTIONAL_STAGE_CODE = 'AR_COAT'
/** Stage 4 suggested when the lens line's coating has AR (one lens pair per order since 16/11, file 00). */
export const suggestArCoat = (items: readonly { hasArCoat: boolean }[]) => items.some(item => item.hasArCoat)

// Chạy theo lô (chú Thế Anh 10/11): chỉ Hard Coat / AR Coat gộp nhiều JOB vào 1 mẻ, 1 thợ Start và Complete cả mẻ.
export const BATCH_STAGE_CODES: readonly string[] = ['HARD_COAT', 'AR_COAT']

// PENDING: chờ DN chốt – Dia "Special" (tài liệu chỉ có 60/65/70).
export const DIA_SPECIAL_MIN = 40

/** Same-lens correction (Rework) goes back to Surface or Hard Coat only (file 00 §3). */
export const REWORK_STAGE_CODES: readonly string[] = ['SURFACE', 'HARD_COAT']

// PENDING: chờ DN chốt – self-check FAIL level: up to stage 2 Surface (QC1) counts as FAIL 1, later stages as FAIL 2.
export const FAIL_1_LAST_STAGE_SEQ = 2

/** Warranty Rework: within this many days of the JOB date the original order and JOB are reused (file 00 §5: 1 month). */
export const REWORK_REUSE_ORIGINAL_DAYS = 30
