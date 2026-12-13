import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import en from '@/locales/en/finance.json'
import vi from '@/locales/vi/finance.json'
import { APPROVAL_TYPES, creditAmount, creditDecisionErrors } from './approvalRules'

const base = { min: 5_000_000, max: 500_000_000 }

describe('Review Credit Request (GBR-AC-04, GBR-AC-08)', () => {
  test('reject needs a reason ≤ 500; approve note is optional', () => {
    assert.equal(creditDecisionErrors({ ...base, decision: 'REJECT', type: 'RELEASE_HELD_ORDER', text: '  ', approvedLimit: '' }).text, 'approvals.validation.reasonRequired')
    assert.equal(creditDecisionErrors({ ...base, decision: 'REJECT', type: 'RAISE_LIMIT', text: 'x'.repeat(501), approvedLimit: '' }).text, 'approvals.validation.reasonTooLong')
    assert.deepEqual(creditDecisionErrors({ ...base, decision: 'APPROVE', type: 'RELEASE_HELD_ORDER', text: '', approvedLimit: '' }), {})
  })
  test('approving a raise needs a whole approved limit within MIN…MAX_CREDIT_LIMIT', () => {
    const limit = (approvedLimit: string) => creditDecisionErrors({ ...base, decision: 'APPROVE', type: 'RAISE_LIMIT', text: '', approvedLimit }).approvedLimit
    assert.equal(limit(''), 'credit.validation.limitRequired')
    assert.equal(limit('40000000.5'), 'credit.validation.limitWhole')
    assert.equal(limit('4999999'), 'credit.validation.limitRange')
    assert.equal(limit('500000001'), 'credit.validation.limitRange')
    assert.equal(limit('40000000'), undefined)
    // Rejecting a raise does not check the limit.
    assert.equal(creditDecisionErrors({ ...base, decision: 'REJECT', type: 'RAISE_LIMIT', text: 'Chưa đủ lịch sử thanh toán', approvedLimit: '' }).approvedLimit, undefined)
  })
  test('amount column: order total of a release, proposed limit of a raise', () => {
    assert.equal(creditAmount({ type: 'RELEASE_HELD_ORDER', heldOrder: { total: 2_070_000 }, proposedLimit: null }), 2_070_000)
    assert.equal(creditAmount({ type: 'RAISE_LIMIT', heldOrder: null, proposedLimit: 40_000_000 }), 40_000_000)
  })
})

test('the warranty remake price is not a filter choice; old rows are labelled Other', () => {
  assert.deepEqual([...APPROVAL_TYPES], ['NEW_DEALER_TERMS', 'DEALER_DISCOUNT', 'ORDER_DISCOUNT'])
  assert.equal(en.requestType.WARRANTY_PRICE, 'Other')
  assert.equal(vi.requestType.WARRANTY_PRICE, 'Khác')
})
