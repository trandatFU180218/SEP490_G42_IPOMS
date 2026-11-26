import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { JOB_DISPLAY_STATUS, QC_QUEUE_LENS, jobDisplayStatus, jobStatusesOf, passedQc1, passedQc2, qcGateAfterStage, qcGateOf } from './productionRules'

describe('JOB station status ↔ backend enums (production_job.status, stage_execution.status, job_lens.lens_status)', () => {
  test('every station status round-trips through the three backend enums, at QC1 and QC2', () => {
    for (const status of Object.values(JOB_DISPLAY_STATUS)) {
      for (const gate of [null, 'QC1', 'QC2'] as const) assert.equal(jobDisplayStatus(jobStatusesOf(status, gate)), status, `${status} ${gate}`)
    }
  })
  test('lens outcome wins over the stage', () => {
    assert.equal(jobDisplayStatus({ jobStatus: 'STOPPED', stageStatus: 'STOPPED', lensStatus: 'REMADE' }), 'REPLACED')
    assert.equal(jobDisplayStatus({ jobStatus: 'STOPPED', stageStatus: 'IN_PROCESS', lensStatus: 'CANCELLED' }), 'CANCELLED')
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'FINISHED', lensStatus: 'FAIL_2' }), 'FAIL')
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'NOT_STARTED', lensStatus: 'DELIVERED' }), 'FINISHED')
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'FINISHED', lensStatus: 'PASS_2' }), 'FINISHED')
  })
  test('waiting for QC comes from the lens status (G2 / G4), not from a finished stage', () => {
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'FINISHED', lensStatus: 'WAITING_QC1' }), 'WAITING_QC')
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'FINISHED', lensStatus: 'WAITING_QC2' }), 'WAITING_QC')
    // Stage 1 finished, no QC step: the next stage of the order may start (G1).
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'FINISHED', lensStatus: 'IN_PRODUCTION' }), 'NOT_STARTED')
  })
  test('active JOB follows its current stage', () => {
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'NOT_STARTED', lensStatus: 'REWORK' }), 'NOT_STARTED')
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'IN_PROCESS', lensStatus: 'PASS_1' }), 'IN_PROGRESS')
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'STOPPED', lensStatus: 'IN_PRODUCTION' }), 'STOPPED')
  })
})

describe('QC gates G1–G5 (chốt 19/11)', () => {
  // File 00 §3: QC2 follows the last coating stage; stage 5 starts only after QC2.
  test('Surface leads to QC1 and the last coating stage leads to QC2', () => {
    const withAr = ['PREPARATION', 'SURFACE', 'HARD_COAT', 'AR_COAT', 'PRINTING_PACKING']
    const withoutAr = withAr.filter(code => code !== 'AR_COAT')
    assert.deepEqual(withAr.map(code => qcGateAfterStage(code, withAr)), [null, 'QC1', null, 'QC2', null])
    assert.deepEqual(withoutAr.map(code => qcGateAfterStage(code, withoutAr)), [null, 'QC1', 'QC2', null])
    // A JOB that passed QC2 still has stage 5 to run: it is not finished yet.
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'NOT_STARTED', lensStatus: 'PASS_2' }), 'NOT_STARTED')
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'IN_PROCESS', lensStatus: 'PASS_2' }), 'IN_PROGRESS')
    assert.equal(qcGateOf(['WAITING_QC1', 'PASS_1']), 'QC1')
    assert.equal(qcGateOf(['WAITING_QC2']), 'QC2')
    assert.equal(qcGateOf(['PASS_1', 'PASS_1']), null)
  })
  test('QC queues take the lens statuses of the spec', () => {
    assert.deepEqual(QC_QUEUE_LENS.QC1, ['IN_PRODUCTION', 'REWORK', 'WAITING_QC1'])
    assert.deepEqual(QC_QUEUE_LENS.QC2, ['PASS_1', 'WAITING_QC2'])
  })
  test('G3: stage 3 needs every lens of the JOB at PASS_1', () => {
    assert.equal(passedQc1(['PASS_1', 'PASS_1']), true)
    assert.equal(passedQc1(['PASS_1', 'WAITING_QC1']), false)
    assert.equal(passedQc1(['PASS_1', 'FAIL_1']), false)
    assert.equal(passedQc1([]), false)
  })
  test('G5: Ready to delivery needs every lens of the order at PASS_2', () => {
    assert.equal(passedQc2(['PASS_2', 'PASS_2']), true)
    assert.equal(passedQc2(['PASS_2', 'WAITING_QC2']), false)
    assert.equal(passedQc2([]), false)
  })
})
