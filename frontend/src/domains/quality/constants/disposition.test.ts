import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import type { JobLensResponse, LensStatus } from '@/types/production'
import { remakeNeedsNewJobNumber } from './disposition'

const pair = (right: LensStatus | 'READY_TO_DELIVERY' | 'DELIVERED', left: LensStatus | 'READY_TO_DELIVERY' | 'DELIVERED') =>
  [{ eye: 'R', lensStatus: right }, { eye: 'L', lensStatus: left }] as JobLensResponse[]

describe('JOB number of a remake (GBR-LL-26; the old JOB stays open while the other eye is made)', () => {
  test('one eye while the other is still in production: a new LensWare number is needed', () => {
    for (const other of ['IN_PRODUCTION', 'WAITING_QC1', 'PASS_1', 'FAIL_1', 'WAITING_QC2', 'FAIL_2', 'REWORK'] as const) {
      assert.equal(remakeNeedsNewJobNumber(pair('FAIL_1', other), 'R'), true, other)
      assert.equal(remakeNeedsNewJobNumber(pair(other, 'FAIL_2'), 'L'), true, other)
    }
  })

  test('the other eye is done, remade or cancelled: the old number is kept', () => {
    for (const other of ['PASS_2', 'READY_TO_DELIVERY', 'DELIVERED', 'REMADE', 'CANCELLED'] as const) {
      assert.equal(remakeNeedsNewJobNumber(pair('FAIL_2', other), 'R'), false, other)
    }
  })

  test('both eyes remade, or a JOB of one lens: the old number is kept', () => {
    assert.equal(remakeNeedsNewJobNumber(pair('FAIL_1', 'IN_PRODUCTION'), 'BOTH'), false)
    assert.equal(remakeNeedsNewJobNumber([{ eye: 'R', lensStatus: 'FAIL_1' }], 'R'), false)
  })

  test('lenses not known yet: no answer, the old number stays and the server decides', () => {
    assert.equal(remakeNeedsNewJobNumber(undefined, 'R'), null)
  })
})
