import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { canProcessChargeable, chargeableDiscount } from './warrantyPolicy'

describe('Discount of the "-BH" warranty order (UC-CS-14 step 5)', () => {
  test('required; percentage 0–100, amount up to the original price', () => {
    assert.equal(chargeableDiscount('PERCENT', ' ', 1_000_000).error, 'chargeable.errors.discountRequired')
    assert.equal(chargeableDiscount('PERCENT', '101', 1_000_000).error, 'chargeable.errors.discountInvalid')
    assert.equal(chargeableDiscount('AMOUNT', '1000001', 1_000_000).error, 'chargeable.errors.discountInvalid')
    assert.equal(chargeableDiscount('AMOUNT', '-5', null).error, 'chargeable.errors.discountInvalid')
  })
  test('discount in VND for the preview; none when the original price is unknown', () => {
    assert.deepEqual(chargeableDiscount('PERCENT', '12,5', 1_000_000), { error: null, amount: 125_000 })
    assert.deepEqual(chargeableDiscount('AMOUNT', '200000', 1_000_000), { error: null, amount: 200_000 })
    assert.deepEqual(chargeableDiscount('AMOUNT', '200000', null), { error: null, amount: null })
  })
})

describe('Process Chargeable Remake (UC-CS-14 step 1.1)', () => {
  const chargeable = { requestStatus: 'ACCEPTED', processingStatus: 'CHARGEABLE', release: null } as const
  const order = (status: string | null) => ({ id: 1, orderCode: 'DLR-2612-001-BH', status })
  test('a cancelled "-BH" order counts as none: CS creates "-BH2" or records the dealer declined', () => {
    assert.equal(canProcessChargeable({ ...chargeable, warrantyOrder: null }), true)
    assert.equal(canProcessChargeable({ ...chargeable, warrantyOrder: order('CANCELLED') }), true)
  })
  test('a live "-BH" order blocks a new one', () => {
    for (const status of ['PENDING', 'RETURNED', 'RECEIVED', null]) {
      assert.equal(canProcessChargeable({ ...chargeable, warrantyOrder: order(status) }), false, String(status))
    }
  })
})
