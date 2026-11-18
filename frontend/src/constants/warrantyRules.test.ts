import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import type { WarrantyEye } from '@/types/warranty'
import { eyesOfWarrantyEye, isDefectGroupCode, warrantyEyeOf } from './warrantyRules'

describe('warranty_request.eye ↔ eyes on screen', () => {
  test('round trip R / L / BOTH', () => {
    for (const eye of ['R', 'L', 'BOTH'] as WarrantyEye[]) assert.equal(warrantyEyeOf(eyesOfWarrantyEye(eye)), eye)
    assert.deepEqual(eyesOfWarrantyEye(warrantyEyeOf(['R'])), ['R'])
    assert.deepEqual(eyesOfWarrantyEye(warrantyEyeOf(['L'])), ['L'])
    assert.deepEqual(eyesOfWarrantyEye(warrantyEyeOf(['L', 'R'])), ['R', 'L'])
    assert.equal(warrantyEyeOf(['L', 'L']), 'L')
  })
  test('no eye is refused, never turned into R', () => {
    assert.throws(() => warrantyEyeOf([]), RangeError)
  })
  test('an unknown eye value gives no eye', () => {
    assert.deepEqual(eyesOfWarrantyEye(null), [])
    assert.deepEqual(eyesOfWarrantyEye(undefined), [])
    assert.deepEqual(eyesOfWarrantyEye('X' as WarrantyEye), [])
  })
})

describe('defect group', () => {
  test('only G1–G8 are V11 codes; old free text is not', () => {
    assert.equal(isDefectGroupCode('G1'), true)
    assert.equal(isDefectGroupCode('G8'), true)
    assert.equal(isDefectGroupCode('G9'), false)
    assert.equal(isDefectGroupCode('Lệch trục'), false)
    assert.equal(isDefectGroupCode(''), false)
    assert.equal(isDefectGroupCode(null), false)
  })
})
