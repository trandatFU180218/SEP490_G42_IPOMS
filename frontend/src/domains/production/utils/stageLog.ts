import type { ProcessLogResponse } from '@/types/production'

/**
 * GBR-QC-07: the responsible worker is suggested from the stage log: whoever last completed that stage.
 * QC confirms or changes it. Logs are sorted newest first by the server.
 */
export function responsibleFromLog(logs: readonly ProcessLogResponse[], stageId: number): number | null {
  return logs.find(log => log.stage.id === stageId)?.worker.employeeId ?? null
}

/** Default origin stage for a new QC FAIL: the stage completed last before the JOB reached QC. */
export function lastCompletedStageId(logs: readonly ProcessLogResponse[]): number | null {
  return logs[0]?.stage.id ?? null
}
