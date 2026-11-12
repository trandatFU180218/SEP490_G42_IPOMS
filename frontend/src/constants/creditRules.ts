import type { CreditStatus } from '@/types/dealer'
import type { OrderStatus } from '@/types/order'

/**
 * Dealer debt per order (file 00 §6, Report 3 bản 15, cô Thu 10/11). Pure functions so the backend can check its results
 * against the same rules; the mock (services/mock) and the screens (domains/finance) both import them from here.
 * Parameters are system settings; values not decided by the business are marked PENDING.
 */

/** Payment term when the dealer has none (days). */
export const DEFAULT_PAYMENT_TERM_DAYS = 30
export const PAYMENT_TERM_MIN = 1
export const PAYMENT_TERM_MAX = 365
/** "Near limit" from this share of the credit limit (system parameter, default 80%). */
export const NEAR_LIMIT_RATIO = 0.8
// PENDING: min / max credit limit are system parameters not given by the business yet.
export const CREDIT_LIMIT_MIN = 0
export const CREDIT_LIMIT_MAX = 100_000_000_000
// PENDING: credit limit of a new dealer is not decided (Accountant sets it); 0 until then.
export const NEW_DEALER_CREDIT_LIMIT = 0
/** Reasons of credit terms, Sales reassignment, credit / approval / payment decisions. */
export const FINANCE_REASON_MAX = 500
/** Statuses that never count as open orders, whatever their flags. */
export const NOT_OPEN_STATUSES: readonly OrderStatus[] = ['DRAFT', 'RETURN', 'REJECT', 'CANCELLED']
/** A held order whose status becomes one of these closes its pending credit / discount request. */
export const CLOSES_ORDER_REQUESTS: readonly OrderStatus[] = ['RETURN', 'REJECT', 'CANCELLED']
/** Statuses written when the order leaves the factory: the first one sets deliveredAt. */
export const DELIVERED_STATUSES: readonly OrderStatus[] = ['ON_DELIVERING', 'SUCCESS_DELIVERY', 'FAIL_DELIVERY', 'WARRANTY_IN_PROGRESS']

/** What the debt rules need of an order. `total` is frozen at submission (VAT included, after discount). */
export interface DebtOrder {
  orderId: number
  orderCode: string | null
  branchName: string | null
  status: OrderStatus
  total: number
  holdCredit: boolean
  /** First time the order was recorded On Delivering; null = not delivered yet. */
  deliveredAt: string | null
  /** Payment term of the dealer when the order was delivered (null = default). */
  paymentTermDays?: number | null
}

/** A Confirmed payment: only these reduce the debt. */
export interface DebtPayment {
  paymentId: number
  requestCode: string
  /** yyyy-MM-dd */
  receivedDate: string
  amount: number
}

export interface PaymentAllocation { paymentId: number; orderId: number; amount: number }

export interface DebtOrderFigure {
  orderId: number
  orderCode: string | null
  branchName: string | null
  deliveredAt: string
  /** yyyy-MM-dd */
  dueDate: string
  total: number
  allocated: number
  remaining: number
  /** Days past the due date while something is still owed; 0 otherwise. */
  overdueDays: number
}

export interface CreditFigures {
  creditLimit: number
  paymentTermDays: number
  currentDebt: number
  openOrders: number
  creditUsed: number
  /** creditLimit − creditUsed; can be negative. */
  availableCredit: number
  /** Confirmed money not allocated to any order yet. */
  prepayment: number
  overdueCount: number
  overdueAmount: number
  status: CreditStatus
  /** Delivered orders with something still owed, delivered first. */
  debtOrders: DebtOrderFigure[]
  allocations: PaymentAllocation[]
}

const day = (iso: string) => iso.slice(0, 10)
const addDays = (date: string, days: number) => {
  const value = new Date(`${day(date)}T00:00:00Z`)
  value.setUTCDate(value.getUTCDate() + days)
  return value.toISOString().slice(0, 10)
}
const daysBetween = (from: string, to: string) => Math.round((Date.parse(`${day(to)}T00:00:00Z`) - Date.parse(`${day(from)}T00:00:00Z`)) / 86_400_000)

export const effectiveTerm = (days: number | null | undefined) => days ?? DEFAULT_PAYMENT_TERM_DAYS
export const dueDateOf = (deliveredAt: string, termDays: number | null | undefined) => addDays(deliveredAt, effectiveTerm(termDays))

/** Submitted, not delivered, not held for credit and not in a closed status. */
export function isOpenOrder(order: DebtOrder): boolean {
  return order.deliveredAt === null && !order.holdCredit && !NOT_OPEN_STATUSES.includes(order.status)
}
export const isDebtOrder = (order: DebtOrder) => order.deliveredAt !== null && order.status !== 'CANCELLED'

/**
 * FIFO: confirmed payments in receipt order pay the delivered orders, delivered first. Money left over is a prepayment that
 * pays the orders delivered later, so computing it again from all payments gives the same result as allocating one by one.
 */
export function allocatePayments(orders: DebtOrder[], payments: DebtPayment[]): { allocations: PaymentAllocation[]; prepayment: number } {
  const owed = orders.filter(isDebtOrder).sort((a, b) => a.deliveredAt!.localeCompare(b.deliveredAt!) || a.orderId - b.orderId)
    .map(order => ({ orderId: order.orderId, left: order.total }))
  const allocations: PaymentAllocation[] = []
  let prepayment = 0
  for (const payment of [...payments].sort((a, b) => a.receivedDate.localeCompare(b.receivedDate) || a.paymentId - b.paymentId)) {
    let money = payment.amount
    for (const order of owed) {
      if (money <= 0) break
      if (order.left <= 0) continue
      const amount = Math.min(money, order.left)
      order.left -= amount; money -= amount
      allocations.push({ paymentId: payment.paymentId, orderId: order.orderId, amount })
    }
    prepayment += money
  }
  return { allocations, prepayment }
}

/** Overdue → Over limit → Near limit → Normal. */
export function creditStatusOf(creditUsed: number, creditLimit: number, overdueCount: number, nearRatio = NEAR_LIMIT_RATIO): CreditStatus {
  if (overdueCount > 0) return 'OVERDUE'
  if (creditUsed >= creditLimit) return 'OVER_LIMIT'
  if (creditUsed >= creditLimit * nearRatio) return 'NEAR_LIMIT'
  return 'NORMAL'
}

/** Every debt figure of one dealer. `today` is yyyy-MM-dd in factory time. */
export function creditFigures(input: { creditLimit: number; paymentTermDays: number | null; orders: DebtOrder[]; payments: DebtPayment[]; today: string }): CreditFigures {
  const { allocations, prepayment } = allocatePayments(input.orders, input.payments)
  const paid = (orderId: number) => allocations.filter(row => row.orderId === orderId).reduce((sum, row) => sum + row.amount, 0)
  const debtOrders = input.orders.filter(isDebtOrder).sort((a, b) => a.deliveredAt!.localeCompare(b.deliveredAt!) || a.orderId - b.orderId)
    .map(order => {
      const allocated = paid(order.orderId), remaining = order.total - allocated
      const dueDate = dueDateOf(order.deliveredAt!, order.paymentTermDays ?? input.paymentTermDays)
      const late = daysBetween(dueDate, input.today)
      return { orderId: order.orderId, orderCode: order.orderCode, branchName: order.branchName, deliveredAt: order.deliveredAt!, dueDate,
        total: order.total, allocated, remaining, overdueDays: remaining > 0 && late > 0 ? late : 0 }
    })
  const owed = debtOrders.filter(row => row.remaining > 0)
  const overdue = owed.filter(row => row.overdueDays > 0)
  const currentDebt = owed.reduce((sum, row) => sum + row.remaining, 0) - prepayment
  const openOrders = input.orders.filter(isOpenOrder).reduce((sum, order) => sum + order.total, 0)
  const creditUsed = currentDebt + openOrders
  return {
    creditLimit: input.creditLimit, paymentTermDays: effectiveTerm(input.paymentTermDays), currentDebt, openOrders, creditUsed,
    availableCredit: input.creditLimit - creditUsed, prepayment, overdueCount: overdue.length, overdueAmount: overdue.reduce((sum, row) => sum + row.remaining, 0),
    status: creditStatusOf(creditUsed, input.creditLimit, overdue.length), debtOrders: owed, allocations,
  }
}

/** On submission: the order is held for credit when the credit used including this order reaches the limit. */
export const holdsForCredit = (figures: Pick<CreditFigures, 'creditUsed' | 'creditLimit'>, orderTotal: number) =>
  figures.creditUsed + orderTotal >= figures.creditLimit

/** deliveredAt is set once, the first time the order gets a delivery status, and never moves after that. */
export const nextDeliveredAt = (status: OrderStatus, current: string | null | undefined, at: string) =>
  current ?? (DELIVERED_STATUSES.includes(status) ? at : null)
