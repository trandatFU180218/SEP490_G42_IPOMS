import type { CreditStatus } from '@/types/dealer'
import type { OrderStatus } from '@/types/order'
import { addFactoryDays, factoryDaysBetween } from './dateRules'
import { systemParamNumber } from './systemParams'

/**
 * Dealer debt per order (file 00 §6, Report 3 bản 15, cô Thu 10/11). Pure functions so the backend can check its results
 * against the same rules; the mock (services/mock) and the screens (domains/finance) both import them from here.
 * Parameters are system settings; values not decided by the business are marked PENDING.
 */

/** Payment term when the dealer has none (days): system_parameter DEFAULT_PAYMENT_TERM_DAYS. */
export const defaultPaymentTermDays = () => systemParamNumber('DEFAULT_PAYMENT_TERM_DAYS')
export const PAYMENT_TERM_MIN = 1
export const PAYMENT_TERM_MAX = 365
/** "Near limit" from this share of the credit limit: system_parameter CREDIT_WARNING_PERCENT (seed 80). */
export const nearLimitRatio = () => systemParamNumber('CREDIT_WARNING_PERCENT') / 100
/** Credit limit range: MIN_CREDIT_LIMIT / MAX_CREDIT_LIMIT (GBR-AC-04, seed 5.000.000 / 500.000.000). */
export const creditLimitMin = () => systemParamNumber('MIN_CREDIT_LIMIT')
export const creditLimitMax = () => systemParamNumber('MAX_CREDIT_LIMIT')
/** A new dealer starts at the minimum credit limit (DB V11 MIN_CREDIT_LIMIT, GBR-SL-11). */
export const newDealerCreditLimit = () => creditLimitMin()
/** Reasons of credit terms, Sales reassignment, credit / approval / payment decisions. */
export const FINANCE_REASON_MAX = 500
/**
 * Statuses that never count as open orders, whatever their flags. RETURNED: a returned order frees its credit until it is
 * resubmitted (UC-DE-13, nhóm chốt 13/11).
 */
export const NOT_OPEN_STATUSES: readonly OrderStatus[] = ['DRAFT', 'RETURNED', 'CANCELLED']
/** A held order whose status becomes one of these closes its pending credit / discount request. */
export const CLOSES_ORDER_REQUESTS: readonly OrderStatus[] = ['RETURNED', 'CANCELLED']
/** Statuses written when the order leaves the factory: the first one sets delivered_date. */
export const DELIVERED_STATUSES: readonly OrderStatus[] = ['ON_DELIVERING', 'SUCCESS_DELIVERY', 'FAIL_DELIVERY', 'WARRANTY_IN_PROGRESS']

/** What the debt rules need of an order. `total` is frozen at submission (VAT included, after discount). */
export interface DebtOrder {
  orderId: number
  orderCode: string | null
  branchName: string | null
  status: OrderStatus
  total: number
  holdCredit: boolean
  /** rx_order.delivered_date (yyyy-MM-dd): first On Delivering day; null = not delivered yet. */
  deliveredDate: string | null
  /** Due date from the backend, when it sends one (orderDueDate). */
  dueDate?: string | null
  /**
   * Payment term frozen on the order at its first delivery (rx_order.payment_term_days, DB V11). Missing = default
   * term (system parameter); the dealer's current term is never used for a delivered order.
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

/** payment_allocation (DB V11). The backend stores it at confirmation; the mock computes it (FIFO) with the same shape. */
export interface PaymentAllocation { paymentRequestId: number; rxOrderId: number; amount: number }

export interface DebtOrderFigure {
  orderId: number
  orderCode: string | null
  branchName: string | null
  /** yyyy-MM-dd */
  deliveredDate: string
  /** yyyy-MM-dd */
  dueDate: string
  total: number
  allocated: number
  remaining: number
  /** Days past the due date while something is still owed; 0 otherwise. */
  overdueDays: number
  dueSoon: boolean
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
  dueSoonCount: number
  dueSoonAmount: number
  status: CreditStatus
  /** Delivered orders with something still owed, delivered first. */
  debtOrders: DebtOrderFigure[]
  allocations: PaymentAllocation[]
}

export { FACTORY_TIME_ZONE, factoryDate } from './dateRules'

export const effectiveTerm = (days: number | null | undefined) => days ?? defaultPaymentTermDays()
/**
 * Due date of a delivered order (gap B19, nhóm chốt 14/11): the backend's dueDate when it sends one, otherwise
 * delivered_date + the payment term frozen on the order at its first delivery, counted on the Vietnam calendar.
 * Never the dealer's current term. TODO(BE-V11): ask whether the order / debt DTO returns dueDate.
 */
export function orderDueDate(order: { dueDate?: string | null; deliveredDate: string; paymentTermDays?: number | null }): string {
  return order.dueDate ?? addFactoryDays(order.deliveredDate, effectiveTerm(order.paymentTermDays))
}

/** Submitted, not delivered, not held for credit and not in a closed status. */
export function isOpenOrder(order: DebtOrder): boolean {
  return order.deliveredDate === null && !order.holdCredit && !NOT_OPEN_STATUSES.includes(order.status)
}
export const isDebtOrder = (order: DebtOrder) => order.deliveredDate !== null && order.status !== 'CANCELLED'

/** FIFO order of the delivered orders (19/11/2026): delivered earliest first (by delivery time), then smaller order code / order id. */
export const fifoOrder = (a: DebtOrder, b: DebtOrder) =>
  a.deliveredDate!.localeCompare(b.deliveredDate!) || (a.orderCode ?? '').localeCompare(b.orderCode ?? '') || a.orderId - b.orderId

/**
 * FIFO: confirmed payments in receipt order pay the delivered orders, delivered earliest first (by delivery time),
 * then smaller order code / id. Money left over is a prepayment that pays the orders delivered later.
 */
export function allocatePayments(orders: DebtOrder[], payments: DebtPayment[]): { allocations: PaymentAllocation[]; prepayment: number } {
  const owed = orders.filter(isDebtOrder).sort(fifoOrder).map(order => ({ orderId: order.orderId, left: order.total }))
  const allocations: PaymentAllocation[] = []
  let prepayment = 0
  for (const payment of [...payments].sort((a, b) => a.receivedDate.localeCompare(b.receivedDate) || a.paymentId - b.paymentId)) {
    let money = payment.amount
    for (const order of owed) {
      if (money <= 0) break
      if (order.left <= 0) continue
      const amount = Math.min(money, order.left)
      order.left -= amount; money -= amount
      allocations.push({ paymentRequestId: payment.paymentId, rxOrderId: order.orderId, amount })
    }
    prepayment += money
  }
  return { allocations, prepayment }
}

/** Overdue orders are reported independently of credit status. */
export function creditStatusOf(creditUsed: number, creditLimit: number, nearRatio = nearLimitRatio()): CreditStatus {
  if (creditUsed >= creditLimit) return 'OVER_LIMIT'
  if (creditUsed >= creditLimit * nearRatio) return 'NEAR_LIMIT'
  return 'NORMAL'
}

/** Every debt figure of one dealer. `today` is yyyy-MM-dd in factory time. */
export function creditFigures(input: { creditLimit: number; paymentTermDays: number | null; orders: DebtOrder[]; payments: DebtPayment[]; today: string }): CreditFigures {
  const { allocations, prepayment } = allocatePayments(input.orders, input.payments)
  const dueSoonEnd = addFactoryDays(input.today, systemParamNumber('DUE_SOON_PAYMENT_DAYS'))
  const paid = (orderId: number) => allocations.filter(row => row.rxOrderId === orderId).reduce((sum, row) => sum + row.amount, 0)
  const debtOrders = input.orders.filter(isDebtOrder).sort(fifoOrder)
    .map(order => {
      const allocated = paid(order.orderId), remaining = order.total - allocated
      const dueDate = orderDueDate({ dueDate: order.dueDate, deliveredDate: order.deliveredDate!, paymentTermDays: order.paymentTermDays })
      const late = factoryDaysBetween(dueDate, input.today)
      return { orderId: order.orderId, orderCode: order.orderCode, branchName: order.branchName, deliveredDate: order.deliveredDate!, dueDate,
        total: order.total, allocated, remaining, overdueDays: remaining > 0 && late > 0 ? late : 0,
        dueSoon: remaining > 0 && late <= 0 && dueDate <= dueSoonEnd }
    })
  const owed = debtOrders.filter(row => row.remaining > 0)
  const overdue = owed.filter(row => row.overdueDays > 0)
  const dueSoon = owed.filter(row => row.dueSoon)
  const currentDebt = owed.reduce((sum, row) => sum + row.remaining, 0)
  const openOrders = input.orders.filter(isOpenOrder).reduce((sum, order) => sum + order.total, 0)
  const creditUsed = Math.max(0, currentDebt + openOrders - prepayment)
  return {
    creditLimit: input.creditLimit, paymentTermDays: effectiveTerm(input.paymentTermDays), currentDebt, openOrders, creditUsed,
    availableCredit: input.creditLimit - creditUsed, prepayment, overdueCount: overdue.length, overdueAmount: overdue.reduce((sum, row) => sum + row.remaining, 0),
    dueSoonCount: dueSoon.length, dueSoonAmount: dueSoon.reduce((sum, row) => sum + row.remaining, 0),
    status: creditStatusOf(creditUsed, input.creditLimit), debtOrders: owed, allocations,
  }
}

/** On submission: the order is held for credit when the credit used including this order reaches the limit. */
type OrderCreditFigures = Pick<CreditFigures, 'currentDebt' | 'openOrders' | 'prepayment' | 'creditLimit'>
const creditUsedWithOrder = (figures: OrderCreditFigures, orderTotal: number) =>
  Math.max(0, figures.currentDebt + figures.openOrders + orderTotal - figures.prepayment)

export const holdsForCredit = (figures: OrderCreditFigures, orderTotal: number) =>
  creditUsedWithOrder(figures, orderTotal) >= figures.creditLimit

/** On submission, not held: credit used including this order reaches CREDIT_WARNING_PERCENT of the limit → warning CREDIT_WARNING (MSG-CM-33). */
export const warnsForCredit = (figures: OrderCreditFigures, orderTotal: number, nearRatio = nearLimitRatio()) =>
  !holdsForCredit(figures, orderTotal) && creditUsedWithOrder(figures, orderTotal) >= figures.creditLimit * nearRatio

/** delivered_date (DATE) is set once, the factory day of the first delivery status, and never moves after that. */
export const nextDeliveredDate = (status: OrderStatus, current: string | null | undefined, today: string) =>
  current ?? (DELIVERED_STATUSES.includes(status) ? today : null)

/** One line of the allocation preview of a payment being confirmed (Reconcile Payment Request, GBR-AC-09). */
export interface AllocationPreviewRow { orderId: number; orderCode: string | null; deliveredDate: string; dueDate: string; owedBefore: number; amount: number; owedAfter: number; overdueDays: number }

/**
 * What confirming `amount` would do to a dealer: FIFO over the orders still owed (earliest delivery first), the rest becomes a
 * prepayment; the figures after it (debt, available, status). Same rule as allocatePayments, applied to the current balance.
 */
export function previewAllocation(figures: CreditFigures, amount: number): { rows: AllocationPreviewRow[]; prepayment: number; after: Pick<CreditFigures, 'currentDebt' | 'creditUsed' | 'availableCredit' | 'overdueCount' | 'status'> } {
  let money = amount
  const owed = figures.debtOrders.filter(row => row.remaining > 0)
  const rows = owed.map(row => {
    const paid = Math.max(0, Math.min(money, row.remaining)); money -= paid
    return { orderId: row.orderId, orderCode: row.orderCode, deliveredDate: row.deliveredDate, dueDate: row.dueDate, owedBefore: row.remaining, amount: paid, owedAfter: row.remaining - paid, overdueDays: row.overdueDays }
  })
  const currentDebt = Math.max(0, figures.currentDebt - (amount - money))
  const creditUsed = Math.max(0, currentDebt + figures.openOrders - figures.prepayment - money)
  const overdueCount = rows.filter(row => row.overdueDays > 0 && row.owedAfter > 0).length
  return { rows: rows.filter(row => row.amount > 0), prepayment: money,
    after: { currentDebt, creditUsed, availableCredit: figures.creditLimit - creditUsed, overdueCount, status: creditStatusOf(creditUsed, figures.creditLimit) } }
}
