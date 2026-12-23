import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { canEntrantHandleReturned, canCsWithdrawReturned } from './orderRules'

describe('Returned order: who edits, resubmits or withdraws it (UC-DE-13, UC-CS-14 step 8.1)', () => {
  test('Dealer, Branch, Sales handle a returned ordinary order, never a "-BH" warranty order', () => {
    assert.equal(canEntrantHandleReturned({ status: 'RETURNED', orderCode: 'DLR-2612-001' }), true)
    assert.equal(canEntrantHandleReturned({ status: 'RETURNED', orderCode: 'DLR-2612-001-BH' }), false)
    assert.equal(canEntrantHandleReturned({ status: 'RETURNED', orderCode: 'DLR-2612-001-BH2' }), false)
    assert.equal(canEntrantHandleReturned({ status: 'PENDING', orderCode: 'DLR-2612-001' }), false)
  })
  test('CS withdraws a returned "-BH" order only', () => {
    assert.equal(canCsWithdrawReturned({ status: 'RETURNED', orderCode: 'DLR-2612-001-BH' }), true)
    assert.equal(canCsWithdrawReturned({ status: 'RETURNED', orderCode: 'DLR-2612-001' }), false)
    assert.equal(canCsWithdrawReturned({ status: 'PENDING', orderCode: 'DLR-2612-001-BH' }), false)
  })
})
