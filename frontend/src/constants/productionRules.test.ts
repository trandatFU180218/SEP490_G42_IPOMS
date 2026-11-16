import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { JOB_DISPLAY_STATUS, jobDisplayStatus, jobStatusesOf } from './productionRules'

describe('JOB station status ↔ backend enums (production_job.status, stage_execution.status, job_lens.lens_status)', () => {
  test('every station status round-trips through the three backend enums, at QC1 and QC2', () => {
    for (const status of Object.values(JOB_DISPLAY_STATUS)) {
      for (const gate of [null, 'QC1', 'QC2'] as const) assert.equal(jobDisplayStatus(jobStatusesOf(status, gate)), status, `${status} ${gate}`)
    }
  })
  test('lens outcome wins over the stage', () => {
    assert.equal(jobDisplayStatus({ jobStatus: 'STOPPED', stageStatus: 'STOPPED', lensStatus: 'REMADE' }), 'REPLACED')
    assert.equal(jobDisplayStatus({ jobStatus: 'STOPPED', stageStatus: 'IN_PROCESS', lensStatus: 'REJECTED' }), 'REJECTED')
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'FINISHED', lensStatus: 'FAIL_2' }), 'FAIL')
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'NOT_STARTED', lensStatus: 'DELIVERED' }), 'FINISHED')
  })
  test('active JOB follows its current stage', () => {
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'NOT_STARTED', lensStatus: 'REWORK' }), 'NOT_STARTED')
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'IN_PROCESS', lensStatus: 'PASS_1' }), 'IN_PROGRESS')
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'FINISHED', lensStatus: 'IN_PRODUCTION' }), 'WAITING_QC')
    assert.equal(jobDisplayStatus({ jobStatus: 'ACTIVE', stageStatus: 'STOPPED', lensStatus: 'IN_PRODUCTION' }), 'STOPPED')
  })
})
