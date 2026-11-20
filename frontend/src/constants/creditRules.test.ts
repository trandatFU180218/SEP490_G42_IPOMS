import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import { allocatePayments, creditFigures, creditStatusOf, previewAllocation, type DebtOrder } from './creditRules'

const order = (orderId: number, deliveredDate: string | null, total: number, paymentTermDays: number | null = 30): DebtOrder =>
  ({ orderId, orderCode: `ORD-${orderId}`, branchName: null, status: deliveredDate ? 'ON_DELIVERING' : 'PENDING', total, holdCredit: false, deliveredDate, paymentTermDays })

describe('FIFO allocation (GBR-AC-09, updated 19/11/2026)', () => {
  test('delivered earliest first (by delivery time), then smaller order code / id', () => {
    // Order 1 delivered earlier (2026-10-01 08:00:00). Order 2 delivered later (2026-11-05 09:00:00).
    const orders = [order(1, '2026-10-01 08:00:00', 1_000_000, 60), order(2, '2026-11-05 09:00:00', 1_000_000, 10)]
    const { allocations, prepayment } = allocatePayments(orders, [{ paymentId: 9, requestCode: 'PR-2611-001', receivedDate: '2026-11-10', amount: 1_500_000 }])
    assert.deepEqual(allocations, [{ paymentRequestId: 9, rxOrderId: 1, amount: 1_000_000 }, { paymentRequestId: 9, rxOrderId: 2, amount: 500_000 }])
    assert.equal(prepayment, 0)
  })
  test('same delivery time: smaller order code / id first; the rest is a prepayment', () => {
    const orders = [order(2, '2026-10-01 10:00:00', 300_000, 29), order(1, '2026-10-01 10:00:00', 200_000, 30)]
    const { allocations, prepayment } = allocatePayments(orders, [{ paymentId: 1, requestCode: 'PR-2611-001', receivedDate: '2026-11-01', amount: 600_000 }])
    assert.deepEqual(allocations.map(row => row.rxOrderId), [1, 2])
    assert.equal(prepayment, 100_000)
  })
})

describe('Credit figures (GBR-AC-03, GBR-AC-07)', () => {
  test('debt, open orders, used, available and status', () => {
    const figures = creditFigures({ creditLimit: 3_000_000, paymentTermDays: null, today: '2026-11-16',
      orders: [order(1, '2026-10-01', 1_000_000), order(2, null, 800_000)], payments: [] })
    assert.equal(figures.currentDebt, 1_000_000)
    assert.equal(figures.openOrders, 800_000)
    assert.equal(figures.creditUsed, 1_800_000)
    assert.equal(figures.availableCredit, 1_200_000)
    // Due 2026-10-31 and still owed on 16/11. Overdue and credit status are independent.
    assert.equal(figures.overdueCount, 1)
    assert.equal(figures.status, 'NORMAL')
    assert.equal(creditStatusOf(2_400_000, 3_000_000, 0.8), 'NEAR_LIMIT')
    assert.equal(creditStatusOf(3_000_000, 3_000_000, 0.8), 'OVER_LIMIT')
  })
  test('preview of a payment: FIFO over what is owed, rest = prepayment, figures after', () => {
    const figures = creditFigures({ creditLimit: 3_000_000, paymentTermDays: null, today: '2026-11-16',
      orders: [order(1, '2026-10-01', 1_000_000), order(3, '2026-11-10', 500_000)], payments: [] })
    const preview = previewAllocation(figures, 1_200_000)
    assert.deepEqual(preview.rows.map(row => [row.orderId, row.amount, row.owedAfter]), [[1, 1_000_000, 0], [3, 200_000, 300_000]])
    assert.equal(preview.prepayment, 0)
    assert.equal(preview.after.currentDebt, 300_000)
    assert.equal(preview.after.overdueCount, 0)
    assert.equal(preview.after.status, 'NORMAL')
    assert.equal(previewAllocation(figures, 2_000_000).prepayment, 500_000)
  })

  test('payment due soon includes today through the fifth day without affecting credit status', () => {
    const figures = creditFigures({ creditLimit: 3_000_000, paymentTermDays: null, today: '2026-11-16',
      orders: [order(1, '2026-10-17', 100_000), order(2, '2026-10-22', 200_000),
        order(3, '2026-10-23', 300_000), order(4, '2026-10-16', 400_000)], payments: [] })
    assert.equal(figures.dueSoonCount, 2)
    assert.equal(figures.dueSoonAmount, 300_000)
    assert.equal(figures.overdueCount, 1)
    assert.equal(figures.status, 'NORMAL')
  })
})
