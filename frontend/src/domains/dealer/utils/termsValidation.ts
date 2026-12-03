import type { FieldIssue } from './accountValidation'

/**
 * Inline checks of the commercial terms of a dealer: default discount (create dealer UC-SL-03, discount request UC-SL-14)
 * and proposed credit limit (credit limit request UC-SL-12). The server checks them again.
 */

/** Discount as typed: a comma is accepted as the decimal separator. */
export const parseDiscountPercent = (input: string) => Number(input.trim().replace(',', '.'))

/** Default discount (GBR-SL-03, GBR-SL-32, MSG-CM-04): required, 0–100, at most 2 decimals. */
export function discountPercentIssue(input: string): FieldIssue | null {
  const raw = input.trim().replace(',', '.')
  if (!raw) return { key: 'required' }
  if (!/^\d+(\.\d{1,2})?$/.test(raw)) return { key: 'format' }
  const value = Number(raw)
  return value < 0 || value > 100 ? { key: 'range', values: { min: 0, max: 100 } } : null
}

/** Discount request (UC-SL-14): a valid discount that differs from the current one (MSG-SL-33). */
export function discountRequestIssue(input: string, current: number): FieldIssue | 'same' | null {
  return discountPercentIssue(input) ?? (parseDiscountPercent(input) === current ? 'same' : null)
}

/** Proposed credit limit (GBR-SL-25): whole VND, above the current limit, at most the system maximum. */
export function creditLimitProposalIssue(input: string, currentLimit: number, max: number): 'required' | 'wholeNumber' | 'range' | null {
  if (!input) return 'required'
  if (!/^\d+$/.test(input)) return 'wholeNumber'
  const proposed = Number(input)
  return proposed <= currentLimit || proposed > max ? 'range' : null
}
