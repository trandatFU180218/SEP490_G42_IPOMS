import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { chargeableDiscount } from './warrantyPolicy'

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
