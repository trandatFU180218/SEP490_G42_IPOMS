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
// PENDING: tham số hệ thống (GBR-AC-04): hạn mức tối thiểu 5.000.000; tối đa chưa có số, tạm 100 tỷ.
export const CREDIT_LIMIT_MIN = 5_000_000
export const CREDIT_LIMIT_MAX = 100_000_000_000
// PENDING: tham số hệ thống (GBR-SL-11): hạn mức mặc định của đại lý mới, Kế toán chỉnh sau.
export const NEW_DEALER_CREDIT_LIMIT = 5_000_000
/** Reasons of credit terms, Sales reassignment, credit / approval / payment decisions. */
export const FINANCE_REASON_MAX = 500
/**
 * Statuses that never count as open orders, whatever their flags. RETURNED: a returned order frees its credit until it is
 * resubmitted (UC-DE-13, nhóm chốt 13/11).
 */
export const NOT_OPEN_STATUSES: readonly OrderStatus[] = ['DRAFT', 'RETURNED', 'REJECTED', 'CANCELLED']
/** A held order whose status becomes one of these closes its pending credit / discount request. */
export const CLOSES_ORDER_REQUESTS: readonly OrderStatus[] = ['RETURNED', 'REJECTED', 'CANCELLED']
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
  /**
   * Payment term of the dealer frozen when the order was delivered (effectiveTerm, always a number for new data). null /
   * missing only on old data: the dealer's current term is used then.
   */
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

/** Time zone of the factory: delivery dates, due dates and overdue days are counted in its calendar days. */
export const FACTORY_TIME_ZONE = 'Asia/Ho_Chi_Minh'
const FACTORY_DAY = new Intl.DateTimeFormat('en-CA', { timeZone: FACTORY_TIME_ZONE, year: 'numeric', month: '2-digit', day: '2-digit' })
/** yyyy-MM-dd in factory time of an ISO timestamp (a plain yyyy-MM-dd is already a factory day). Never cuts the UTC string. */
export const factoryDate = (value: string | Date) => typeof value === 'string' && /^d{4}-d{2}-d{2}$/.test(value) ? value : FACTORY_DAY.format(new Date(value))
/** Calendar arithmetic on factory days (yyyy-MM-dd), independent of the browser time zone. */
const addDays = (date: string, days: number) => {
  const value = new Date(`${factoryDate(date)}T00:00:00Z`)
  value.setUTCDate(value.getUTCDate() + days)
  return value.toISOString().slice(0, 10)
}
const daysBetween = (from: string, to: string) => Math.round((Date.parse(`${factoryDate(to)}T00:00:00Z`) - Date.parse(`${factoryDate(from)}T00:00:00Z`)) / 86_400_000)

export const effectiveTerm = (days: number | null | undefined) => days ?? DEFAULT_PAYMENT_TERM_DAYS
/** Due date = factory day of delivery + the order's term (frozen at delivery). */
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
      // The order's own term; the dealer's current term only for old data without one.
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

/** On submission, not held: credit used including this order reaches NEAR_LIMIT_RATIO of the limit → warning CREDIT_WARNING (MSG-CM-33). */
export const warnsForCredit = (figures: Pick<CreditFigures, 'creditUsed' | 'creditLimit'>, orderTotal: number, nearRatio = NEAR_LIMIT_RATIO) =>
  !holdsForCredit(figures, orderTotal) && figures.creditUsed + orderTotal >= figures.creditLimit * nearRatio

/** deliveredAt is set once, the first time the order gets a delivery status, and never moves after that. */
export const nextDeliveredAt = (status: OrderStatus, current: string | null | undefined, at: string) =>
  current ?? (DELIVERED_STATUSES.includes(status) ? at : null)
