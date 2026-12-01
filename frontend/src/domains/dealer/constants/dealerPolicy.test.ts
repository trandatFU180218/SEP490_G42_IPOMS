import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import type { DealerAccountStatus } from '@/types/dealer'
import { OFFICIAL_DEALER_CODE_PATTERN, VERIFIABLE_DEALER_STATUSES, canVerifyDealerCode } from './dealerPolicy'

describe('Verify Dealer Code (UC-AC-14, GBR-AC-14)', () => {
  test('a provisional code can be verified unless the dealer was rejected', () => {
    const expected: Record<DealerAccountStatus, boolean> = { PENDING_APPROVAL: true, ACTIVE: true, INACTIVE: true, REJECTED: false }
    for (const [status, allowed] of Object.entries(expected) as [DealerAccountStatus, boolean][]) {
      assert.equal(canVerifyDealerCode({ status, codeStatus: 'TO_VERIFY' }), allowed, status)
    }
  })
  test('an already verified code offers no Verify action, whatever the status', () => {
    for (const status of ['PENDING_APPROVAL', 'ACTIVE', 'INACTIVE', 'REJECTED'] as const) {
      assert.equal(canVerifyDealerCode({ status, codeStatus: 'VERIFIED' }), false, status)
    }
  })
  test('the New Dealers list asks for the same statuses (no REJECTED)', () => {
    assert.deepEqual([...VERIFIABLE_DEALER_STATUSES].sort(), ['ACTIVE', 'INACTIVE', 'PENDING_APPROVAL'])
  })
  test('official code: digits only, 1 to 10', () => {
    for (const code of ['1', '1001', '1234567890']) assert.ok(OFFICIAL_DEALER_CODE_PATTERN.test(code), code)
    for (const code of ['', '12345678901', '12AB', 'DLR-HN-001', '123-45', ' 123']) assert.ok(!OFFICIAL_DEALER_CODE_PATTERN.test(code), code)
  })
})
