import type { DefectReportRequest, DefectSource, DefectStatus, DispositionCode, FailLevel, QcInspectionResponse } from '@/types/quality'
import type { JobDisplayStatus as JobStatus, QcGate } from '@/types/production'

/**
 * Extra sample data for `npm run dev:mock`: stage standard times, finished stage logs (some faster than half the
 * standard time) and defect reports in each state. Kept here so data/mock-data.json does not need reformatting.
 */

/** Standard minutes per stage (production_stage.standard_minutes). Sample values. */
export const STANDARD_MINUTES: Record<string, number> = { PREPARATION: 10, SURFACE: 40, HARD_COAT: 120, AR_COAT: 180, PRINTING_PACKING: 15 }

export interface MockJobLog {
  stageId: number; employeeId: number; startedAt: string; finishedAt: string; okQty: number; ngQty: number; machine: string | null; note: string | null
  /** stage_execution.is_rework: run again after a Lab Leader Rework. */
  isRework?: boolean
  /** stage_execution.status: FINISHED (default) or STOPPED when the worker reported a defect during it (stop_reason). */
  status?: 'FINISHED' | 'STOPPED'
  stopReason?: string | null
}

const log = (stageId: number, employeeId: number, from: string, to: string, machine: string | null = null): MockJobLog => ({
  stageId, employeeId, startedAt: `2026-11-07T${from}:00`, finishedAt: `2026-11-07T${to}:00`, okQty: 2, ngQty: 0, machine, note: null,
})

/**
 * Finished JOBs with their stage history (5 stages of production_stage; stage 5 = printing, packing is the order's Ready to
 * delivery, UC-WK-05). LW-260440 Hard Coat and LW-260460 Preparation were faster than ½ standard.
 */
export const LOG_SEED: Record<number, MockJobLog[]> = {
  9: [log(1, 8, '08:00', '08:12'), log(2, 8, '08:20', '09:05', 'CNC-01'), log(3, 8, '09:30', '10:15', 'HC-02'), log(4, 8, '10:30', '13:40', 'AR-01'), log(5, 8, '15:50', '16:05')],
  12: [log(1, 11, '08:05', '08:09'), log(2, 11, '08:30', '09:20', 'CNC-02'), log(3, 11, '09:40', '11:45', 'HC-01'), log(4, 11, '12:00', '14:30', 'AR-01'), log(5, 11, '14:45', '14:52')],
}

/** JOB states that go with the defect reports below. QC1 / QC2 are steps of stages 2 / 5, so the JOB stays on that stage. */
export const JOB_PATCHES: Record<number, { status: JobStatus; stageId?: number; qcGate: QcGate | null; arCoated?: boolean }> = {
  // QC1 failed after Surface (stage 2 finished): waiting for the Lab Leader.
  14: { status: 'FAIL', stageId: 2, qcGate: 'QC1' },
  // QC2 failed on an AR-coated lens after printing (stage 5 finished): only a new blank or reject is possible.
  10: { status: 'FAIL', stageId: 5, qcGate: 'QC2', arCoated: true },
  // Printing done (stage 5 finished), waiting for QC2 (QC station demo).
  13: { status: 'WAITING_QC', stageId: 5, qcGate: 'QC2', arCoated: true },
  // Worker self-check: stopped until QC confirms.
  6: { status: 'STOPPED', qcGate: null },
}

export interface MockDecision {
  decision: DispositionCode; reworkStageId: number | null; newJobNumber: string | null; newBlankCode: string | null
  reason: string | null; decidedBy: string; decidedAt: string
}

export interface MockDefect extends DefectReportRequest {
  id: number; jobId: number; status: DefectStatus; source: DefectSource; checkpoint: 'QC1' | 'QC2' | null; failLevel: FailLevel | null; qcRecommendation: DispositionCode | null
  inspections?: QcInspectionResponse[]; photoCount: number; reportedBy: string; reportedAt: string; confirmedBy: string | null; confirmedAt: string | null
  decision: MockDecision | null
  /** JOB status before a worker stopped it; restored when QC dismisses the report. */
  resumeStatus: JobStatus | null
  dismissal: { reason: string; dismissedBy: string; dismissedAt: string } | null
}

export const DEFECT_SEED: MockDefect[] = [
  {
    id: 1, jobId: 14, status: 'AWAITING_LAB_DECISION', source: 'QC', checkpoint: 'QC1', failLevel: 'FAIL_1', qcRecommendation: 'REWORK',
    eye: 'R', defectCodeId: 2, originStageId: 2, responsibleEmployeeId: 8,
    description: 'Độ cầu mắt phải lệch 0.25D so với đơn, bề mặt còn mài lại được.', inspections: [
      { eye: 'R', result: 'FAIL', measuredSph: -4.75, measuredCyl: -0.5, measuredAxis: 90, remarks: null, checkpoint: 'QC1', inspectedBy: 'QC', inspectedAt: '2026-11-08T09:10:00' },
      { eye: 'L', result: 'PASS', measuredSph: -4.5, measuredCyl: -0.5, measuredAxis: 85, remarks: null, checkpoint: 'QC1', inspectedBy: 'QC', inspectedAt: '2026-11-08T09:10:00' },
    ], photoCount: 1, resumeStatus: null, dismissal: null,
    reportedBy: 'QC', reportedAt: '2026-11-08T09:10:00', confirmedBy: 'QC', confirmedAt: '2026-11-08T09:10:00', decision: null,
  },
  {
    id: 2, jobId: 10, status: 'AWAITING_LAB_DECISION', source: 'QC', checkpoint: 'QC2', failLevel: 'FAIL_2', qcRecommendation: 'REMAKE',
    eye: 'L', defectCodeId: 5, originStageId: 4, responsibleEmployeeId: 11,
    description: 'Lớp AR mắt trái bong đốm sau khi in tròng.', inspections: [
      { eye: 'R', result: 'PASS', measuredSph: null, measuredCyl: null, measuredAxis: null, remarks: null, checkpoint: 'QC2', inspectedBy: 'QC', inspectedAt: '2026-11-08T08:40:00' },
      { eye: 'L', result: 'FAIL', measuredSph: null, measuredCyl: null, measuredAxis: null, remarks: 'Bong AR', checkpoint: 'QC2', inspectedBy: 'QC', inspectedAt: '2026-11-08T08:40:00' },
    ], photoCount: 2, resumeStatus: null, dismissal: null,
    reportedBy: 'QC', reportedAt: '2026-11-08T08:40:00', confirmedBy: 'QC', confirmedAt: '2026-11-08T08:40:00', decision: null,
  },
  {
    id: 3, jobId: 6, status: 'WAITING_QC_CONFIRMATION', source: 'WORKER', checkpoint: null, failLevel: null, qcRecommendation: null,
    eye: 'BOTH', defectCodeId: 1, originStageId: 2, responsibleEmployeeId: 8,
    description: 'Thợ thấy vết xước nhẹ trước khi mạ cứng.', photoCount: 0, resumeStatus: 'NOT_STARTED', dismissal: null,
    reportedBy: 'Production Worker', reportedAt: '2026-11-08T10:05:00', confirmedBy: null, confirmedAt: null, decision: null,
  },
]
