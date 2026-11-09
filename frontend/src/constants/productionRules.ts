import type { LabOrderStatus } from '@/types/production'

/**
 * Rule values read by both the domain policy files and the dev mock (services/mock), so a value changes in one
 * place. Domains re-export them from their policy files (labLeaderPolicy.ts, workerPolicy.ts, disposition.ts,
 * qcPolicy.ts); screens keep importing from there. Values marked PENDING are not confirmed by the business yet.
 */

/** GBR-LL-21: rejection / warranty rejection / Cannot produce explanations need at least 20 characters. */
export const TECHNICAL_REASON_MIN_LENGTH = 20

// PENDING: chờ DN chốt – Hủy được tới trạng thái nào (file 00 §2, B2).
export const CANCELLABLE_STATUSES: readonly LabOrderStatus[] = ['RECEIVED', 'WAITING_BLANK', 'WAITING_FOR_PROCESS', 'IN_PROCESS']

// PENDING: chờ DN chốt – Restore về đúng trạng thái trước khi hủy [Nhóm]; hiện đơn đang In Process về Ready for Production.
export const RESTORE_TARGET: Partial<Record<LabOrderStatus, LabOrderStatus>> = { IN_PROCESS: 'WAITING_FOR_PROCESS' }

// PENDING: chờ DN chốt – công đoạn chạy theo lô (A12).
export const BATCH_STAGE_CODES: readonly string[] = ['HARD_COAT', 'AR_COAT']

// PENDING: chờ DN chốt – Dia "Special" (tài liệu chỉ có 60/65/70).
export const DIA_SPECIAL_MIN = 40

/** Same-lens correction (Rework) goes back to Surface or Hard Coat only (file 00 §3). */
export const REWORK_STAGE_CODES: readonly string[] = ['SURFACE', 'HARD_COAT']

// PENDING: chờ DN chốt – self-check FAIL level: up to this stage seqNo counts as FAIL 1, later as FAIL 2.
export const FAIL_1_LAST_STAGE_SEQ = 2

/** Warranty Rework: within this many days of the JOB date the original order and JOB are reused (file 00 §5: 1 month). */
export const REWORK_REUSE_ORIGINAL_DAYS = 30
