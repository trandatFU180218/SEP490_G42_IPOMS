import type { ProcessLogResponse } from '@/types/production'

/**
 * GBR-QC-07: the responsible worker is suggested from the stage log: whoever last completed that stage for the eye
 * reported (a run for that eye or for both). After a one-eye Rework the other eye keeps its own worker.
 * QC confirms or changes it. Logs are sorted newest first by the server.
 */
export function responsibleFromLog(logs: readonly ProcessLogResponse[], stageId: number, eye?: 'R' | 'L' | 'BOTH'): number | null {
  const coversEye = (log: ProcessLogResponse) => !eye || eye === 'BOTH' || !log.eye || log.eye === 'BOTH' || log.eye === eye
  return logs.find(log => log.stage.id === stageId && coversEye(log))?.worker.employeeId ?? null
}

/** Default origin stage for a new QC FAIL: the stage completed last before the JOB reached QC. */
export function lastCompletedStageId(logs: readonly ProcessLogResponse[]): number | null {
  return logs[0]?.stage.id ?? null
}
