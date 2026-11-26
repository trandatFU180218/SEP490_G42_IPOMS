import assert from 'node:assert/strict'
import { beforeEach, describe, test } from 'node:test'
import type { JobResponse, LabOrderSummaryResponse, ProductionSetupResponse } from '@/types/production'
import type { DefectReportResponse } from '@/types/quality'

/**
 * End-to-end flow of the production mock on the 5 stages of DB V11 and the QC gates G1–G5 (phương án C, 16/11):
 * Lab release → worker 1 → 2 → QC1 → 3 → 4 → 5 (printing) → QC2 → packing (Ready to delivery), and QC1 FAIL → Lab Rework
 * to stage 2 → QC1 again. Runs the mock directly with an in-memory localStorage.
 */
const store = new Map<string, string>()
globalThis.localStorage = {
  getItem: key => store.get(key) ?? null, setItem: (key, value) => { store.set(key, String(value)) }, removeItem: key => { store.delete(key) },
  clear: () => store.clear(), key: index => [...store.keys()][index] ?? null, get length() { return store.size },
} as Storage

const { mockProduction } = await import('./mockProduction')
const { jobDisplayStatus } = await import('@/constants/productionRules')
const LAB = { name: 'Lab Leader', employeeId: 6, roles: ['LAB_LEADER'] }
const WORKER = { name: 'Production Worker', employeeId: 8, roles: ['WORKER'] }
const QC = { name: 'QC', employeeId: 7, roles: ['QC'] }
const WORKER_2 = { name: 'Worker 2', employeeId: 11, roles: ['WORKER'] }
type Actor = typeof LAB

const call = <T>(actor: Actor, method: string, path: string, body?: unknown, query = '') =>
  mockProduction(method, path, new URLSearchParams(query), body, actor) as T

function release(orderId: number, jobNumber: string): JobResponse {
  const setup = call<ProductionSetupResponse>(LAB, 'GET', `/rx-orders/${orderId}/production-setup`)
  const items = setup.items.map(item => ({
    itemId: item.itemId, jobNumber, blankId: (call<{ id: number }[]>(LAB, 'GET', '/blanks', undefined, `lensId=${item.lensId}`))[0].id,
    base: null, baseChangeReason: '', dia: null, diaSpecial: false, diaReason: '',
  }))
  call(LAB, 'POST', `/rx-orders/${orderId}/release`, { stageIds: [1, 2, 3, 4, 5], items })
  return call<{ content: JobResponse[] }>(WORKER, 'GET', '/jobs', undefined, `code=${jobNumber}`).content[0]
}
const job = (id: number) => call<JobResponse>(WORKER, 'GET', `/jobs/${id}`)
const runStage = (id: number) => {
  call(WORKER, 'POST', `/jobs/${id}/start`)
  return call<JobResponse>(WORKER, 'POST', `/jobs/${id}/complete`, {})
}
/** Per-eye QC result (qc_inspection per job_lens); readings optional. */
const eyes = (gate: 'QC1' | 'QC2', fail: ('R' | 'L')[] = []) => ({ checkpoint: gate, eyes: (['R', 'L'] as const).map(eye => ({
  eye, result: fail.includes(eye) ? 'FAIL' : 'PASS', measuredSph: null, measuredCyl: null, measuredAxis: null })) })
const qcPass = (id: number, gate: 'QC1' | 'QC2') => call<JobResponse>(QC, 'POST', `/jobs/${id}/qc-pass`, eyes(gate))
const lensStatuses = (value: JobResponse) => (value.lenses ?? []).map(lens => lens.lensStatus)

describe('production mock: 5 stages and QC gates', () => {
  beforeEach(() => store.clear())

  test('one order runs through every stage, QC1, QC2 and packing', () => {
    const { id } = release(101, 'FLOW-101')
    assert.equal(runStage(id).stage.stageCode, 'SURFACE') // stage 1 done → stage 2 (G1)
    const atQc1 = runStage(id)
    assert.equal(atQc1.qcGate, 'QC1') // G2
    assert.deepEqual(lensStatuses(atQc1), ['WAITING_QC1', 'WAITING_QC1'])
    // G3: Hard Coat cannot start before QC1.
    assert.throws(() => call(WORKER, 'POST', `/jobs/${id}/start`), /locked|QC1/)
    const afterQc1 = qcPass(id, 'QC1')
    assert.equal(afterQc1.stage.stageCode, 'HARD_COAT')
    assert.deepEqual(lensStatuses(afterQc1), ['PASS_1', 'PASS_1'])
    assert.equal(runStage(id).stage.stageCode, 'AR_COAT') // 3 → 4 (AR ticked for an AR coating)
    const atQc2 = runStage(id) // 4 AR done → QC2
    assert.equal(atQc2.qcGate, 'QC2') // G4
    assert.equal(atQc2.stage.stageCode, 'AR_COAT')
    // G5: stage 5 cannot start before QC2.
    assert.throws(() => call(WORKER, 'POST', `/jobs/${id}/start`))
    const passed = qcPass(id, 'QC2')
    assert.deepEqual(lensStatuses(passed), ['PASS_2', 'PASS_2'])
    assert.equal(passed.stage.stageCode, 'PRINTING_PACKING')
    assert.equal(jobDisplayStatus(passed), 'NOT_STARTED')
    // G5: passing QC2 is not enough, stage 5 must be finished too.
    assert.throws(() => call(WORKER, 'POST', '/rx-orders/101/ready-to-delivery'), /ORDER_NOT_READY|QC2/)
    assert.equal(runStage(id).jobStatus, 'COMPLETED')
    const packed = call<{ status: string }>(WORKER, 'POST', '/rx-orders/101/ready-to-delivery')
    assert.equal(packed.status, 'READY_TO_DELIVERY')
    assert.deepEqual(lensStatuses(job(id)), ['READY_TO_DELIVERY', 'READY_TO_DELIVERY'])
  })

  test('QC1 FAIL → Lab Rework back to Surface → QC1 again', () => {
    const { id } = release(108, 'FLOW-108')
    runStage(id)
    runStage(id)
    const report = call<DefectReportResponse>(QC, 'POST', `/jobs/${id}/defect-reports`, {
      eye: 'R', defectCodeId: 2, originStageId: 2, responsibleEmployeeId: 8, description: 'Lệch độ cầu mắt phải.', qcRecommendation: 'REWORK',
      inspection: { ...eyes('QC1', ['R']), eyes: eyes('QC1', ['R']).eyes.map(row => row.eye === 'R' ? { ...row, measuredSph: -4.75, measuredAxis: 90 } : row) },
    })
    const failed = job(id)
    assert.equal(failed.lenses?.find(lens => lens.eye === 'R')?.lensStatus, 'FAIL_1')
    assert.equal(failed.lenses?.find(lens => lens.eye === 'L')?.lensStatus, 'PASS_1')
    call(LAB, 'POST', `/defect-reports/${report.id}/disposition`, { decision: 'REWORK', reworkStageId: 2 })
    const reworked = job(id)
    assert.equal(reworked.stage.stageCode, 'SURFACE')
    assert.deepEqual(lensStatuses(reworked), ['REWORK', 'REWORK'])
    const again = runStage(id)
    assert.equal(again.qcGate, 'QC1')
    assert.equal(qcPass(id, 'QC1').stage.stageCode, 'HARD_COAT')
    // stage_execution.is_rework: only the Surface run after the decision is a rework row.
    const logs = call<{ content: { stage: { stageCode: string }; isRework?: boolean }[] }>(LAB, 'GET', '/process-logs', undefined, `jobId=${id}`).content
    assert.deepEqual(logs.map(log => `${log.stage.stageCode}:${log.isRework}`).sort(), ['PREPARATION:false', 'SURFACE:false', 'SURFACE:true'])
  })

  test('Lab decisions: an AR-coated lens cannot be reworked (GBR-CM-26); rejecting needs a reason', () => {
    // Seed defect 2: JOB 10 failed QC2 after AR Coat (recommendation REMAKE).
    const path = '/defect-reports/2/disposition'
    assert.throws(() => call(LAB, 'POST', path, { decision: 'REWORK', reworkStageId: 3, blankId: null, jobNumber: null, reason: null }), /AR-coated/)
    assert.throws(() => call(LAB, 'POST', path, { decision: 'CANCELLED', reworkStageId: null, blankId: null, jobNumber: null, reason: null }), /at least 20/)
    const rejected = call<{ decision: { decision: string } | null }>(LAB, 'POST', path, { decision: 'CANCELLED', reworkStageId: null, blankId: null, jobNumber: null, reason: 'Bong lớp AR mắt trái, không làm lại được.' })
    assert.equal(rejected.decision?.decision, 'CANCELLED')
    assert.deepEqual(lensStatuses(job(10)), ['CANCELLED', 'CANCELLED'])
  })

  test('Branch 2B: force-majeure cancel can be restored while UC-LL-08 defect cancel cannot', () => {
    const cancelled = call<LabOrderSummaryResponse>(LAB, 'POST', '/rx-orders/101/cancel', { reasonCategory: 'MACHINE_BREAKDOWN', reason: 'Máy mài bảo trì khẩn cấp trong ca.' })
    assert.equal(cancelled.status, 'CANCELLED')
    assert.equal(cancelled.cancellation?.restorable, true)
    const restored = call<LabOrderSummaryResponse>(LAB, 'POST', '/rx-orders/101/restore')
    assert.equal(restored.status, 'RECEIVED')

    const { id } = release(108, 'DFC-108')
    runStage(id); runStage(id)
    const report = call<DefectReportResponse>(QC, 'POST', `/jobs/${id}/defect-reports`, {
      eye: 'BOTH', defectCodeId: 5, originStageId: 1, responsibleEmployeeId: null, description: '', qcRecommendation: 'REMAKE', inspection: eyes('QC1', ['R', 'L']),
    })
    call(LAB, 'POST', `/defect-reports/${report.id}/disposition`, { decision: 'CANCELLED', reason: 'Phôi không còn tương thích sau kiểm tra lại thông số.' })
    const cancelledOrder = call<{ content: LabOrderSummaryResponse[] }>(LAB, 'GET', '/lab-orders', undefined, 'statusCodes=CANCELLED').content.find(o => o.id === 108)
    assert.equal(cancelledOrder?.cancellation?.restorable, false)
    assert.throws(() => call(LAB, 'POST', '/rx-orders/108/restore'), /force-majeure/)
  })

  test('a Rework back to Surface is refused for a stage outside 2 / 3', () => {
    const { id } = release(108, 'RW-108')
    runStage(id); runStage(id)
    const report = call<DefectReportResponse>(QC, 'POST', `/jobs/${id}/defect-reports`, {
      eye: 'L', defectCodeId: 5, originStageId: 2, responsibleEmployeeId: null, description: '', qcRecommendation: 'REWORK', inspection: eyes('QC1', ['L']),
    })
    assert.throws(() => call(LAB, 'POST', `/defect-reports/${report.id}/disposition`, { decision: 'REWORK', reworkStageId: 1 }), /Surface or Hard Coat/)
  })

  test('stages 3 / 4 run as a batch: one worker starts and completes the whole batch (GBR-WK-01)', () => {
    const toHardCoat = (orderId: number, jobNumber: string) => {
      const { id } = release(orderId, jobNumber)
      runStage(id); runStage(id)
      qcPass(id, 'QC1')
      return id
    }
    const first = toHardCoat(101, 'BATCH-1'), second = toHardCoat(108, 'BATCH-2')
    const started = call<JobResponse[]>(WORKER, 'POST', '/jobs/batch-start', { jobIds: [first, second] })
    assert.match(started[0].batchCode ?? '', /^HC-\d{6}-\d{2,}$/)
    assert.equal(started[0].batchCode, started[1].batchCode)
    assert.throws(() => call(WORKER_2, 'POST', '/jobs/batch-complete', { items: [{ jobId: first }, { jobId: second }] }), /can complete batch/)
    assert.throws(() => call(WORKER, 'POST', '/jobs/batch-complete', { items: [{ jobId: first }] }), /whole batch/)
    const done = call<JobResponse[]>(WORKER, 'POST', '/jobs/batch-complete', { items: [{ jobId: first }, { jobId: second }] })
    assert.deepEqual(done.map(job => job.stage.stageCode), ['AR_COAT', 'AR_COAT'])
  })

  test('a worker report needs JOB + eye, defect code, origin stage and recommendation; goes straight to Lab Leader', () => {
    const { id } = release(101, 'REPORT-101')
    call(WORKER, 'POST', `/jobs/${id}/start`)
    assert.throws(() => call(WORKER, 'POST', `/jobs/${id}/defect-reports`, { eye: 'R', defectCodeId: 2, responsibleEmployeeId: null, description: '' }), /stage that caused/)
    const report = call<DefectReportResponse>(WORKER, 'POST', `/jobs/${id}/defect-reports`, { eye: 'BOTH', defectCodeId: 2, originStageId: 1, responsibleEmployeeId: null, description: '', qcRecommendation: 'REWORK' })
    assert.equal(report.status, 'AWAITING_LAB_DECISION')
    assert.equal(jobDisplayStatus(job(id)), 'FAIL')
    assert.deepEqual(lensStatuses(job(id)), ['FAIL_1', 'FAIL_1'])
    // NG at report time: the running execution is STOPPED with ng_qty = reported eyes (BOTH = 2) and a stop reason.
    type Log = { status?: string; ngQty: number; okQty: number; stopReason?: string | null; finishedAt: string }
    const [log] = call<{ content: Log[] }>(LAB, 'GET', '/process-logs', undefined, `jobId=${id}`).content
    assert.deepEqual([log.status, log.okQty, log.ngQty, log.stopReason], ['STOPPED', 0, 2, 'Defect reported'])
    // KPI: output counts FINISHED executions only, NG every execution.
    const day = log.finishedAt.slice(0, 10)
    const stats = call<{ totalOutput: number; totalNg: number; workers: { employeeId: number; output: number; ngQty: number }[] }>(LAB, 'GET', '/reports/worker-statistics', undefined, `from=${day}&to=${day}`)
    const me = stats.workers.find(worker => worker.employeeId === 8)
    assert.deepEqual([me?.output, me?.ngQty], [0, 2])
    // Lab Leader can decide immediately without QC confirmation.
    call(LAB, 'POST', `/defect-reports/${report.id}/disposition`, { decision: 'REWORK', reworkStageId: 2 })
    assert.deepEqual(lensStatuses(job(id)), ['REWORK', 'REWORK'])
  })

  test('Complete records OK = every lens, NG 0 (NG is recorded when a defect is reported)', () => {
    const { id } = release(101, 'NG-101')
    runStage(id)
    const log = call<{ content: { okQty: number; ngQty: number }[] }>(LAB, 'GET', '/process-logs', undefined, `jobId=${id}`).content[0]
    assert.deepEqual([log.okQty, log.ngQty], [2, 0])
  })

  test('QC records PASS / FAIL per eye: every waiting lens once, the defect eye = the FAIL eyes', () => {
    const { id } = release(101, 'EYE-101')
    runStage(id); runStage(id)
    const passPath = `/jobs/${id}/qc-pass`, reportPath = `/jobs/${id}/defect-reports`
    assert.throws(() => call(QC, 'POST', passPath, { checkpoint: 'QC1', eyes: eyes('QC1').eyes.slice(0, 1) }), /one QC1 result for each lens/)
    assert.throws(() => call(QC, 'POST', passPath, eyes('QC2')), /result for each lens/)
    assert.throws(() => call(QC, 'POST', passPath, { checkpoint: 'QC1', eyes: eyes('QC1').eyes.map(row => ({ ...row, measuredAxis: 200 })) }), /AXIS/)
    const fail = { eye: 'BOTH', defectCodeId: 5, originStageId: 2, responsibleEmployeeId: null, description: '', qcRecommendation: 'REMAKE', inspection: eyes('QC1', ['L']) }
    assert.throws(() => call(QC, 'POST', reportPath, fail), /FAIL/)
    call(QC, 'POST', reportPath, { ...fail, eye: 'L' })
    assert.deepEqual(lensStatuses(job(id)), ['PASS_1', 'FAIL_1'])
  })
})
