import type { JobDisplayStatus, LabOrderStatus, LensStatus, ProductionJobStatus, StageExecutionStatus } from '@/types/production'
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
export const LENS_STATUSES = ['IN_PRODUCTION', 'WAITING_QC1', 'PASS_1', 'FAIL_1', 'WAITING_QC2', 'PASS_2', 'FAIL_2', 'WAITING_DISPOSITION', 'REWORK', 'REMADE', 'REJECTED',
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
  REJECTED: 'REJECTED',
} as const satisfies Record<JobDisplayStatus, JobDisplayStatus>

export interface JobStatuses { jobStatus: ProductionJobStatus; stageStatus: StageExecutionStatus; lensStatus: LensStatus }

const FAILED_LENS: readonly LensStatus[] = ['FAIL_1', 'FAIL_2', 'WAITING_DISPOSITION']
const DONE_LENS: readonly LensStatus[] = ['READY_TO_DELIVERY', 'DELIVERED']

/**
 * Station label of a JOB from the three backend enums.
 * PENDING (14/11, not confirmed by BE / DN): FE reading of DB V11. REMADE → Replaced, REJECTED → Rejected,
 * COMPLETED / ready → Finished, FAIL_* / WAITING_DISPOSITION → Fail (Lab decision), then the current stage:
 * STOPPED → Stopped (defect reported, waiting QC), IN_PROCESS → In progress, FINISHED → Waiting QC (stage done, gate check
 * pending), NOT_STARTED → Not started.
 */
export function jobDisplayStatus(job: JobStatuses & { status?: string }): JobDisplayStatus {
  if (job.status && Object.values(JOB_DISPLAY_STATUS).includes(job.status as JobDisplayStatus)) {
    return job.status as JobDisplayStatus
  }
  if (job.lensStatus === 'REJECTED') return 'REJECTED'
  if (job.lensStatus === 'REMADE') return 'REPLACED'
  if (job.jobStatus === 'COMPLETED' || (job.lensStatus && DONE_LENS.includes(job.lensStatus))) return 'FINISHED'
  if (job.lensStatus && FAILED_LENS.includes(job.lensStatus)) return 'FAIL'
  if (job.jobStatus === 'STOPPED' || job.stageStatus === 'STOPPED') return 'STOPPED'
  if (job.stageStatus === 'IN_PROCESS') return 'IN_PROGRESS'
  if (job.stageStatus === 'FINISHED') return 'WAITING_QC'
  return 'NOT_STARTED'
}

/** Inverse of jobDisplayStatus for the mock (one consistent triple per station status). PENDING like jobDisplayStatus. */
export function jobStatusesOf(status: JobDisplayStatus, qcGate: 'QC1' | 'QC2' | null = null): JobStatuses {
  const passed: LensStatus = qcGate === 'QC2' ? 'PASS_1' : 'IN_PRODUCTION'
  switch (status) {
    case 'NOT_STARTED': return { jobStatus: 'ACTIVE', stageStatus: 'NOT_STARTED', lensStatus: passed }
    case 'IN_PROGRESS': return { jobStatus: 'ACTIVE', stageStatus: 'IN_PROCESS', lensStatus: passed }
    case 'WAITING_QC': return { jobStatus: 'ACTIVE', stageStatus: 'FINISHED', lensStatus: passed }
    case 'STOPPED': return { jobStatus: 'ACTIVE', stageStatus: 'STOPPED', lensStatus: passed }
    case 'FAIL': return { jobStatus: 'ACTIVE', stageStatus: 'STOPPED', lensStatus: 'WAITING_DISPOSITION' }
    case 'FINISHED': return { jobStatus: 'COMPLETED', stageStatus: 'FINISHED', lensStatus: 'READY_TO_DELIVERY' }
    case 'REPLACED': return { jobStatus: 'STOPPED', stageStatus: 'STOPPED', lensStatus: 'REMADE' }
    case 'REJECTED': return { jobStatus: 'STOPPED', stageStatus: 'STOPPED', lensStatus: 'REJECTED' }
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
 * every JOB of the order, its remakes and warranty remakes follow them. 8 stages since develop 2c472b6 (production_stage
 * 1 Preparation, 2 Surface, 3 QC1, 4 Hard Coat, 5 AR Coat, 6 Printing, 7 QC2, 8 Packing): every stage but 5 is always run
 * (locked); stage 5 AR Coat is ticked when at least one lens line has a coating with AR (coating.has_ar_coat).
 * PENDING: Report 3 / decision 15/11 still describe 5 stages (QC1 inside Surface, QC2 inside Printing & Packing); FE follows BE.
 */
export const REQUIRED_STAGE_CODES: readonly string[] = ['PREPARATION', 'SURFACE', 'HARD_COAT', 'PRINTING', 'PRINTING_PACKING', 'PACKING', 'QC1', 'QC2']
/** QC checkpoints are stages of their own: a JOB entering one waits for QC (status WAITING_QC, qcGate = the code). */
export const QC_STAGE_CODES: readonly string[] = ['QC1', 'QC2']
export const isQcStageCode = (code: string) => QC_STAGE_CODES.includes(code)
export const OPTIONAL_STAGE_CODE = 'AR_COAT'
/** Stage 4 suggested when at least one line's coating has AR. */
export const suggestArCoat = (items: readonly { hasArCoat: boolean }[]) => items.some(item => item.hasArCoat)
// TODO(CHECK): hỏi chú Thế Anh – đơn có dòng Coat One lẫn dòng có AR dùng chung công đoạn 4 (có thể cần order_item_stage).
export const hasMixedCoatings = (items: readonly { hasArCoat: boolean }[]) => items.some(item => item.hasArCoat) && items.some(item => !item.hasArCoat)

// Chạy theo lô (chú Thế Anh 10/11): chỉ Hard Coat / AR Coat gộp nhiều JOB vào 1 mẻ, 1 thợ Start và Complete cả mẻ.
export const BATCH_STAGE_CODES: readonly string[] = ['HARD_COAT', 'AR_COAT']

// PENDING: chờ DN chốt – Dia "Special" (tài liệu chỉ có 60/65/70).
export const DIA_SPECIAL_MIN = 40

/** Same-lens correction (Rework) goes back to Surface or Hard Coat only (file 00 §3). */
export const REWORK_STAGE_CODES: readonly string[] = ['SURFACE', 'HARD_COAT']

// PENDING: chờ DN chốt – self-check FAIL level: up to this stage seqNo counts as FAIL 1, later as FAIL 2.
export const FAIL_1_LAST_STAGE_SEQ = 3

/** Warranty Rework: within this many days of the JOB date the original order and JOB are reused (file 00 §5: 1 month). */
export const REWORK_REUSE_ORIGINAL_DAYS = 30
