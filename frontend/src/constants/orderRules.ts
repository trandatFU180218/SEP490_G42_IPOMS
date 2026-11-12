import type { BusinessPriceMode, OrderStatus } from '@/types/order'

/**
 * Order rules for dealer screens, kept in one place so the FE and the dev mock agree. The server enforces them.
 */

/**
 * Request Order Change (file 00 §2, replaces Recall): statuses in which the dealer may send a change request.
 * PENDING (CHƯA BIẾT): up to which status a change is allowed is not decided. Until then: submitted and production not
 * started yet, as GBR-DE-01 said for the recall ("once In process, it can no longer be recalled").
 */
export const ORDER_CHANGE_ALLOWED_STATUSES: readonly OrderStatus[] = ['PENDING', 'RECEIVED', 'WAITING_BLANK', 'WAITING_FOR_PROCESS']

/** GBR-DE-02 (kept for the change request): reason required, ≤ 255 characters. */
export const ORDER_CHANGE_REASON_MAX = 255

/** UC-DE-13 / GBR-DE-12: a returned order can be edited and resubmitted only while it is "Returned for Clarification". */
export const EDITABLE_RETURNED_STATUS: OrderStatus = 'RETURN'

/**
 * Business price of an order placed by a Sales (UC-DE-01 flow 1.1, GBR-CM-15/19):
 * - PERCENT: discount % on the retail total (0–100);
 * - NET_AMOUNT: the order total after discount entered by the Sales (Report 3 GBR-CM-15: whole order, not per pair);
 * - GIFT: free of charge (Zenoptic "hàng tặng"), total 0 = discount 100%.
 * A discount above the permitted maximum needs a reason and holds the order for the Director (GBR-CM-19). Type: types/order.ts.
 */
export const BUSINESS_PRICE_MODES: readonly BusinessPriceMode[] = ['PERCENT', 'NET_AMOUNT', 'GIFT']

/** GBR-CM-19: permitted maximum Sales discount, system parameter (default 65%). */
export const SALES_DISCOUNT_MAX = 65
/** Reason of a discount above the maximum: GBR-CM-19 gives no limit, same as other reasons (255). // PENDING */
export const DISCOUNT_REASON_MAX = 255
/** Upper bound of a money amount on the order (Zenoptic businessPricing: 9,999,999,999.99 VND). */
export const ORDER_AMOUNT_MAX = 9_999_999_999

/** Order total and equivalent discount % (2 decimals) of a Sales order from its retail total (GBR-CM-15). */
export function salesOrderTotal(mode: BusinessPriceMode, retailTotal: number, value: number | null): { total: number; discountPercent: number } {
  if (mode === 'GIFT') return { total: 0, discountPercent: 100 }
  if (mode === 'NET_AMOUNT') {
    const total = value ?? retailTotal
    return { total, discountPercent: retailTotal > 0 ? Math.round((1 - total / retailTotal) * 10000) / 100 : 0 }
  }
  const percent = value ?? 0
  return { total: Math.round(retailTotal * (1 - percent / 100)), discountPercent: percent }
}

/** GBR-CM-19: the order needs Director approval (reason + On hold – Discount). */
export const discountNeedsApproval = (discountPercent: number) => discountPercent > SALES_DISCOUNT_MAX
