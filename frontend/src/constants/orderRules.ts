import { systemParamNumber } from './systemParams'
import { isWarrantyOrderCode } from './orderCode'
import type { BusinessPriceMode, OrderChangedField, OrderEye, OrderStatus, SaveRxOrderRequest } from '@/types/order'

/**
 * Order rules for dealer screens, kept in one place so the FE and the dev mock agree. The server enforces them.
 */

/**
 * order_status ids: fixed seed of DB V11 = backend OrderStatusCode (DRAFT=1 … CANCELLED=14). The only place that knows the
 * ids: the FE works with codes and converts here when an endpoint filters by statusIds (old RxOrderFilter).
 */
export const ORDER_STATUS_ID = {
  DRAFT: 1, PENDING: 2, RETURNED: 3, RECEIVED: 4, WAITING_BLANK: 5, READY_FOR_PRODUCTION: 7, IN_PROCESS: 8,
  READY_TO_DELIVERY: 9, ON_DELIVERING: 10, SUCCESS_DELIVERY: 11, FAIL_DELIVERY: 12, WARRANTY_IN_PROGRESS: 13, CANCELLED: 14,
} as const satisfies Record<OrderStatus, number>
/** Comma list of ids for a comma list of status codes (unknown codes are dropped). */
export const orderStatusIds = (codes: string) => codes.split(',').map(code => ORDER_STATUS_ID[code.trim() as OrderStatus]).filter(Boolean).join(',')

/**
 * Recall (UC-DE-03, GBR-DE-01): only a submitted order whose production has not started; once "In process" it can no longer
 * be recalled.
 */
/**
 * User 16/11 (replaces decision 15/11 "at most 3 lines"): an order has one lens line; the order form has no "add pair".
 * More pairs go into a new order (MSG-CM-41). The line is one pair or one eye (order_item.pair_type), no quantity per line.
 */
export const MAX_ORDER_ITEMS = 1
/** VARCHAR lengths of DB V11 rx_order / order_item columns used by the order form. */
export const CUSTOMER_NAME_MAX = 100
export const CUSTOMER_PHONE_MAX = 15
export const STORE_STAFF_MAX = 100
export const ORDER_NOTE_MAX = 500
export const TINT_COLOR_MAX = 50
/** Product photos of an order (UC-DE-01 step 7, optional). BE: images only, 10 MB each. PENDING: number of photos (no source). */
export const ORDER_PHOTO_MAX = 5
export const ORDER_PHOTO_MAX_BYTES = 10 * 1024 * 1024
export const ORDER_PHOTO_ACCEPT = 'image/jpeg,image/png,image/webp'
/** order_item.pair_type from the ordered eyes (quantity 1 = ordered). */
export const pairTypeOf = (right: number, left: number): 'PAIR' | 'SINGLE' => (right > 0 && left > 0 ? 'PAIR' : 'SINGLE')

export const RECALL_ALLOWED_STATUSES: readonly OrderStatus[] = ['PENDING', 'RECEIVED', 'WAITING_BLANK', 'READY_FOR_PRODUCTION']

/** GBR-DE-02: recall reason required, ≤ 255 characters. */
export const RECALL_REASON_MAX = 255


// ---- CS (UC-CS-01, 03, 08, 12, 13) ----------------------------------------------------------------------------
/** Text limits of the CS forms (MSG-CM-08): reasons and notes ≤ 255; shipper name and waybill number (delivery columns). */
export const CS_REASON_MAX = 255
export const CARRIER_MAX = 100
export const TRACKING_CODE_MAX = 50
/** UC-CS-03 / DR-14: proof photos of a successful delivery (≥ 1). Count and size not decided: 5 × 10 MB like the attachments. PENDING. */
export const DELIVERY_PROOF_TYPES = ['image/jpeg', 'image/png', 'image/webp']
export const DELIVERY_PROOF_MAX_FILES = 5
export const DELIVERY_PROOF_MAX_BYTES = 10 * 1024 * 1024
/** GBR-CS-04: the order export holds every matching order up to this many rows (MSG-AC-31 above). */
export const ORDER_EXPORT_MAX_ROWS = 10_000
/**
 * Statuses in which CS records a delivery (UC-CS-08, SRS 23/11): Ready to delivery, On delivering with pairs not sent yet, or
 * Fail delivery (the failed pairs are sent again).
 */
export const DISPATCH_STATUSES: readonly OrderStatus[] = ['READY_TO_DELIVERY', 'ON_DELIVERING', 'FAIL_DELIVERY']
/** A pair can be (re)sent when it was never sent or its last delivery failed (UC-CS-08). */
export const SENDABLE_ITEM_STATES = ['NOT_SENT', 'FAILED'] as const

/** UC-DE-13 / GBR-DE-12: a returned order can be edited and resubmitted only while it is "Returned for Clarification". */
export const EDITABLE_RETURNED_STATUS: OrderStatus = 'RETURNED'

type ReturnedOrderState = { status: OrderStatus; orderCode: string | null }
const isWarrantyOrder = (order: ReturnedOrderState) => !!order.orderCode && isWarrantyOrderCode(order.orderCode)

/**
 * Dealer, Branch and Sales edit, resubmit or withdraw a returned order (UC-DE-13), except a "-BH" warranty order: CS
 * handles that one whoever returned it (UC-CS-14 step 8.1; BE answers 403).
 */
export function canEntrantHandleReturned(order: ReturnedOrderState): boolean {
  return order.status === EDITABLE_RETURNED_STATUS && !isWarrantyOrder(order)
}

/** UC-CS-14 step 8.1: CS withdraws a returned "-BH" warranty order; the request stays Chargeable for the next one. */
export function canCsWithdrawReturned(order: ReturnedOrderState): boolean {
  return order.status === EDITABLE_RETURNED_STATUS && isWarrantyOrder(order)
}
/** GBR-DE-12: reason of the entrant who withdraws a returned order, required. */
export const WITHDRAW_REASON_MAX = 255

/**
 * Business price of an order placed by a Sales (UC-DE-01 flow 1.1, GBR-CM-15/19):
 * - PERCENT: discount % on the retail total (0–100);
 * - AMOUNT: the order total after discount entered by the Sales (Report 3 GBR-CM-15: whole order, not per pair);
 * - GIFT: free of charge (Zenoptic "hàng tặng"), total 0 = discount 100%. TODO(CHECK): no DB V11 value (discount_input is
 *   PERCENT | AMOUNT) and no Report 3 source found; keep or drop to be decided (docs/be-missing-for-review.md § D).
 * A discount above the permitted maximum needs a reason and holds the order for the Director (GBR-CM-19). Type: types/order.ts.
 */
/** Gift orders are hidden for now (user 30/11): no choice on the Sales form. Set to true to show it again. */
export const GIFT_ORDER_ENABLED: boolean = false
export const BUSINESS_PRICE_MODES: readonly BusinessPriceMode[] = GIFT_ORDER_ENABLED ? ['PERCENT', 'AMOUNT', 'GIFT'] : ['PERCENT', 'AMOUNT']

/** GBR-CM-19: permitted maximum discount, system_parameter MAX_DISCOUNT_PERCENT (seed 65). Never hardcoded. */
export const salesDiscountMax = () => systemParamNumber('MAX_DISCOUNT_PERCENT')
/** Reason of a discount above the maximum: GBR-CM-19 gives no limit, same as other reasons (255). // PENDING */
export const DISCOUNT_REASON_MAX = 255
/** Upper bound of a money amount on the order (Zenoptic businessPricing: 9,999,999,999.99 VND). */
export const ORDER_AMOUNT_MAX = 9_999_999_999

/**
 * Order total and equivalent discount % (2 decimals) of a Sales order, as RxOrderServiceImpl.calculateTotal (develop 86b6907):
 * - PERCENT: the % applies to the whole retail total, order-level fees (e.g. rush fee) included;
 * - AMOUNT: the amount is the lenses + line services after discount (at most their retail total); order-level fees are
 *   added in full and the % is counted on the retail total without them.
 * `retailTotal` includes the order-level fees, `orderFee` is their sum.
 */
export function salesOrderTotal(
  mode: BusinessPriceMode,
  retailTotal: number,
  value: number | null,
  orderFee = 0,
): { total: number; discountPercent: number } {
  if (mode === 'GIFT') return { total: 0, discountPercent: 100 }
  if (mode === 'AMOUNT') {
    const base = retailTotal - orderFee
    const subtotal = value ?? base
    return { total: subtotal + orderFee, discountPercent: base > 0 ? Math.round((1 - subtotal / base) * 10000) / 100 : 0 }
  }
  const percent = value ?? 0
  return { total: Math.round(retailTotal * (1 - percent / 100)), discountPercent: percent }
}

/** GBR-CM-19: the order needs Director approval (reason + On hold – Discount). */
export const discountNeedsApproval = (discountPercent: number) => discountPercent > salesDiscountMax()

/** UC-DE-13: reason of a CS return (POST /rx-orders/{id}/return), ≤ 255 characters, required. */
export const ORDER_RETURN_REASON_MAX = 255

/** UC-DE-13: names used to show ids as text in the changed fields (the caller's catalogue). */
export interface ChangeLabels {
  lens(id: number): string
  service(id: number): string
  branch(id: number | null): string | null
  /** Text of rx_order.is_urgent (e.g. "Urgent" / "Normal"). */
  urgent(flag: boolean): string
}
const EYE_FIELDS = ['sph', 'cyl', 'axis', 'addPower', 'pdFar', 'pdNear', 'decentration', 'base', 'dia', 'prism', 'prismText', 'prismBase',
  'prismBaseIn', 'prismBaseOut', 'prismBaseUp', 'prismBaseDown', 'quantity'] as const satisfies readonly (keyof OrderEye)[]
const DIOPTERS: readonly string[] = ['sph', 'cyl', 'addPower']
const text = (value: unknown, key = ''): string | null => {
  if (value === null || value === undefined || value === '') return null
  if (typeof value === 'number') return DIOPTERS.includes(key) ? `${value > 0 ? '+' : ''}${value.toFixed(2)}` : String(value)
  // Frame / tint: an object whose values are all empty is the same as none (the form and the stored order differ there).
  if (typeof value === 'object') {
    const filled = Object.entries(value as Record<string, unknown>).filter(([, item]) => item !== null && item !== undefined && item !== '')
    return filled.length ? filled.map(([name, item]) => `${name}: ${String(item)}`).join(', ') : null
  }
  return String(value)
}
const discountText = (order: SaveRxOrderRequest) => !order.businessPriceMode ? null
  : order.businessPriceMode === 'GIFT' ? 'GIFT'
  : order.businessPriceMode === 'PERCENT' ? `${order.discountPercent ?? 0}%` : `NET ${order.netAmount ?? 0}`

/**
 * UC-DE-13 (nhóm chốt 13/11): fields changed between the content of a returned order and its corrected content, for the
 * form (live marks) and the resubmission record shown to CS / Lab. Items are compared by position. `withDiscount`: only
 * Sales see the business price (GBR-CM-25).
 */
export function returnedOrderChanges(before: SaveRxOrderRequest, after: SaveRxOrderRequest, labels: ChangeLabels, withDiscount: boolean): OrderChangedField[] {
  const rows: OrderChangedField[] = []
  const add = (field: string, oldValue: string | null, newValue: string | null) => { if (oldValue !== newValue) rows.push({ field, oldValue, newValue }) }
  add('branch', labels.branch(before.branchId), labels.branch(after.branchId))
  add('customerName', text(before.customerName?.trim()), text(after.customerName?.trim()))
  add('storeStaffName', text(before.storeStaffName?.trim()), text(after.storeStaffName?.trim()))
  add('isUrgent', labels.urgent(!!before.isUrgent), labels.urgent(!!after.isUrgent))
  add('expectedDate', text(before.expectedDate), text(after.expectedDate))
  add('note', text(before.note?.trim()), text(after.note?.trim()))
  for (const key of ['contactAddress', 'contactPhone', 'serviceCode', 'mirrorColor'] as const) add(key, text(before[key]?.trim()), text(after[key]?.trim()))
  const services = (ids: number[]) => text([...ids].sort((a, b) => a - b).map(labels.service).join(', '))
  add('services', services(before.additionalServiceIds ?? []), services(after.additionalServiceIds ?? []))
  add('photos', text((before.photoNames ?? []).join(', ')), text((after.photoNames ?? []).join(', ')))
  if (withDiscount) add('discount', discountText(before), discountText(after))
  const count = Math.max(before.items.length, after.items.length)
  for (let index = 0; index < count; index++) {
    const old = before.items[index], next = after.items[index], n = index + 1
    add(`items.${n}.lens`, old ? labels.lens(old.lensId) : null, next ? labels.lens(next.lensId) : null)
    if (!old || !next) continue
    add(`items.${n}.corridor`, text(old.corridor), text(next.corridor))
    add(`items.${n}.frame`, text(old.frame), text(next.frame))
    add(`items.${n}.tint`, text(old.tint), text(next.tint))
    for (const side of ['R', 'L'] as const) {
      const a = old.eyes.find(eye => eye.side === side), b = next.eyes.find(eye => eye.side === side)
      for (const key of EYE_FIELDS) add(`items.${n}.${side}.${key}`, text(a?.[key], key), text(b?.[key], key))
    }
  }
  return rows
}
