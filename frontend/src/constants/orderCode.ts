/**
 * Order code helpers shared by screens (via domains/order) and the dev mock. The server generates every code; the FE only
 * reads it.
 */

/**
 * Warranty order of a claim: "<original code>-BH", then "-BH2", "-BH3"… for later claims on the same order (file 00 §5,
 * update 03/12/2026: every Free and Chargeable warranty runs on its own "-BH" order).
 */
export const WARRANTY_ORDER_SUFFIX = '-BH'
const WARRANTY_SUFFIX_PATTERN = /-BH\d*$/

export function isWarrantyOrderCode(code: string): boolean {
  return WARRANTY_SUFFIX_PATTERN.test(code)
}

/**
 * Free warranty order ("-BH" at 0 VND, file 00 §5, 03/12/2026): the dealer cannot recall it and CS cannot return or reject
 * it; only the Lab Leader cancels it before production. Mirrors BE RxOrderServiceImpl.isFreeWarrantyOrder.
 * A null total (not shown to this reader) is not treated as free; the BE still refuses.
 */
export function isFreeWarrantyOrder(order: { orderCode: string | null; total: number | null }): boolean {
  return !!order.orderCode && isWarrantyOrderCode(order.orderCode) && order.total === 0
}

export interface OrderCodeParts {
  dealer: string
  /** Branch code and / or source code (Sales code when Sales placed the order); empty for a head-office order placed by the dealer. */
  middle: string[]
  /** YYMM */
  period: string
  /** Shared by the whole factory in the month, back to 1 on the first day (A4). */
  seq: number
  warranty: boolean
}

/**
 * Reads "{Dealer}-{Branch?}-{Source?}-{YYMM}-{Seq}" with an optional "-BH" / "-BH2"… (A4, cô My 10/11). "_" written by the older
 * backend code (b3bd6b3) is read as a separator too. null when the code does not follow the rule.
 */
export function parseOrderCode(code: string): OrderCodeParts | null {
  const warranty = isWarrantyOrderCode(code)
  const parts = code.replace(WARRANTY_SUFFIX_PATTERN, '').split(/[-_]/)
  if (parts.length < 3) return null
  const seq = parts[parts.length - 1]
  const period = parts[parts.length - 2]
  if (!/^\d{3,}$/.test(seq) || !/^\d{4}$/.test(period)) return null
  return { dealer: parts[0], middle: parts.slice(1, -2), period, seq: Number(seq), warranty }
}

/** The 3 last digits the workers read to match an order (A4). */
export function orderSeq(code: string): string | null {
  const parts = parseOrderCode(code)
  return parts ? String(parts.seq).padStart(3, '0') : null
}
