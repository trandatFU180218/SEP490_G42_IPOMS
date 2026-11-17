import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { allPassed, failedEye, readingErrors } from './qcPolicy'

const reading = (measuredSph: number | null, measuredCyl: number | null, measuredAxis: number | null) => ({ measuredSph, measuredCyl, measuredAxis })

describe('QC per eye (qc_inspection per job_lens)', () => {
  test('the defect eye comes from the FAIL eyes', () => {
    assert.equal(failedEye([{ eye: 'R', result: 'FAIL' }, { eye: 'L', result: 'PASS' }]), 'R')
    assert.equal(failedEye([{ eye: 'R', result: 'FAIL' }, { eye: 'L', result: 'FAIL' }]), 'BOTH')
    assert.equal(failedEye([{ eye: 'L', result: 'PASS' }]), null)
    assert.equal(allPassed([{ result: 'PASS' }, { result: 'PASS' }]), true)
    assert.equal(allPassed([]), false)
  })
  test('readings are optional; SPH / CYL ≤ 2 decimals within ±30, AXIS 0–180 whole', () => {
    assert.deepEqual(readingErrors(reading(null, null, null)), {})
    assert.deepEqual(readingErrors(reading(-4.75, -0.5, 90)), {})
    assert.deepEqual(Object.keys(readingErrors(reading(-4.755, 31, 181))), ['measuredSph', 'measuredCyl', 'measuredAxis'])
    assert.deepEqual(Object.keys(readingErrors(reading(0, 0, 12.5))), ['measuredAxis'])
  })
})
