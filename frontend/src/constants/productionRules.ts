import type { LabOrderStatus } from '@/types/production'
import { factoryDay } from './warrantyRules'
import { systemParamNumber } from './systemParams'

/**
 * Rule values read by both the domain policy files and the dev mock (services/mock), so a value changes in one
 * place. Domains re-export them from their policy files (labLeaderPolicy.ts, workerPolicy.ts, disposition.ts,
 * qcPolicy.ts); screens keep importing from there. Values marked PENDING are not confirmed by the business yet.
 */

// PENDING: tiêu chí "đơn gấp" chưa chốt (priority Urgent hay còn N ngày tới hạn, mục A4). Hiện: Urgent HOẶC còn ≤ DUE_SOON_DAYS ngày (kể cả quá hạn).
/** system_parameter DUE_SOON_DAYS (GBR-CM-27, seed 1). */
export const dueSoonDays = () => systemParamNumber('DUE_SOON_DAYS')

/** Order shown as "Due soon" on the Lab screens. Fields the response does not carry are left out. */
export function isDueSoon(order: { priority?: string | null; dueDate?: string | null; status?: string | null }, today = factoryDay(new Date())): boolean {
  // A cancelled order has no delivery to hurry. PENDING: other closed statuses (Reject, Success Delivery) once DN confirms.
  if (order.status === 'CANCELLED') return false
  if (order.priority === 'Urgent') return true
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

// Chạy theo lô (chú Thế Anh 10/11): chỉ Hard Coat / AR Coat gộp nhiều JOB vào 1 mẻ, 1 thợ Start và Complete cả mẻ.
export const BATCH_STAGE_CODES: readonly string[] = ['HARD_COAT', 'AR_COAT']

// PENDING: chờ DN chốt – Dia "Special" (tài liệu chỉ có 60/65/70).
export const DIA_SPECIAL_MIN = 40

/** Same-lens correction (Rework) goes back to Surface or Hard Coat only (file 00 §3). */
export const REWORK_STAGE_CODES: readonly string[] = ['SURFACE', 'HARD_COAT']

// PENDING: chờ DN chốt – self-check FAIL level: up to this stage seqNo counts as FAIL 1, later as FAIL 2.
export const FAIL_1_LAST_STAGE_SEQ = 2

/** Warranty Rework: within this many days of the JOB date the original order and JOB are reused (file 00 §5: 1 month). */
export const REWORK_REUSE_ORIGINAL_DAYS = 30
