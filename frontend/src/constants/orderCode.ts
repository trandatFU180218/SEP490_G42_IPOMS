/**
 * Order code helpers shared by screens (via domains/order) and the dev mock. The server generates every code; the FE only
 * reads it.
 */

/** Warranty Rework order made after the reuse window: "<original code>-BH" (file 00 §5). */
export const WARRANTY_ORDER_SUFFIX = '-BH'

export function isWarrantyOrderCode(code: string): boolean {
  return code.endsWith(WARRANTY_ORDER_SUFFIX)
}
