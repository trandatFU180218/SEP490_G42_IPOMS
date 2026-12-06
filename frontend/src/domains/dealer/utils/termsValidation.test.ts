import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { creditLimitProposalIssue, discountPercentIssue, discountRequestIssue, parseDiscountPercent } from './termsValidation'

describe('Default discount (UC-SL-03, UC-SL-14, MSG-CM-04)', () => {
  test('required, at most 2 decimals, 0–100; a comma is a decimal separator', () => {
    assert.deepEqual(discountPercentIssue('  '), { key: 'required' })
    assert.deepEqual(discountPercentIssue('12.345'), { key: 'format' })
    assert.deepEqual(discountPercentIssue('-1'), { key: 'format' })
    assert.deepEqual(discountPercentIssue('100.5'), { key: 'range', values: { min: 0, max: 100 } })
    assert.equal(discountPercentIssue('65,5'), null)
    assert.equal(parseDiscountPercent(' 65,5 '), 65.5)
  })
  test('a discount request must change the current discount (MSG-SL-33)', () => {
    assert.equal(discountRequestIssue('30', 30), 'same')
    assert.equal(discountRequestIssue('30,5', 30), null)
    assert.deepEqual(discountRequestIssue('', 30), { key: 'required' })
  })
})

describe('Proposed credit limit (UC-SL-12, GBR-SL-25)', () => {
  test('whole VND, above the current limit, at most the maximum', () => {
    assert.equal(creditLimitProposalIssue('', 100, 1000), 'required')
    assert.equal(creditLimitProposalIssue('150.5', 100, 1000), 'wholeNumber')
    assert.equal(creditLimitProposalIssue('100', 100, 1000), 'range')
    assert.equal(creditLimitProposalIssue('1001', 100, 1000), 'range')
    assert.equal(creditLimitProposalIssue('1000', 100, 1000), null)
  })
})
