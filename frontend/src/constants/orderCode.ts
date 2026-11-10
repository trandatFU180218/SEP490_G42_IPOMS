/**
 * Order code helpers shared by screens (via domains/order) and the dev mock. The server generates every code; the FE only
 * reads it.
 */

/** Warranty Rework order made after the reuse window: "<original code>-BH" (file 00 §5). */
export const WARRANTY_ORDER_SUFFIX = '-BH'

export function isWarrantyOrderCode(code: string): boolean {
  return code.endsWith(WARRANTY_ORDER_SUFFIX)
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
 * Reads "{Dealer}-{Branch?}-{Source?}-{YYMM}-{Seq}" with an optional "-BH" (A4, cô My 10/11). "_" written by the older
 * backend code (b3bd6b3) is read as a separator too. null when the code does not follow the rule.
 */
export function parseOrderCode(code: string): OrderCodeParts | null {
  const warranty = isWarrantyOrderCode(code)
  const parts = (warranty ? code.slice(0, -WARRANTY_ORDER_SUFFIX.length) : code).split(/[-_]/)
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
