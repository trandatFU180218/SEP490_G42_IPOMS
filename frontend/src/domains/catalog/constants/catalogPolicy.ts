import type { StatusTone } from '@/components/common/StatusBadge'
import type { Availability, BlankType, LensProductResponse, LensProductStatus, PriceListApplicability, PriceListStatus } from '@/types/catalog'

/** Field rules of the System Admin catalog screens (DB V11 columns); the server checks them again. */
export const DAISY_CODE_MAX = 30
export const LENS_NAME_MAX = 150
/** lens_product.lw_code VARCHAR(20) (DB V11 16/11, catalog column "Ten ghep LW", e.g. PV5UWW). */
export const LW_CODE_MAX = 20
export const SERVICE_CODE_PATTERN = /^[0-9]{6}$/
export const SERVICE_NAME_MAX = 150
export const NOTE_MAX = 255
export const VERSION_CODE_PATTERN = /^[A-Za-z0-9._-]{1,20}$/
/** DECIMAL(5,2) of technical_limit. */
export const LIMIT_VALUE_PATTERN = /^-?\d{1,3}(\.\d{1,2})?$/
/** VND amount of a price (DECIMAL(15,0) > 0). */
export const PRICE_MAX = 999_999_999_999
/** attachment.file_size ceiling (DB V11). */
export const IMPORT_FILE_MAX_BYTES = 10 * 1024 * 1024

export const AVAILABILITY_TONE: Record<Availability, StatusTone> = { AVAILABLE: 'success', UNAVAILABLE: 'danger' }
export const LENS_STATUS_TONE: Record<LensProductStatus, StatusTone> = { ACTIVE: 'success', HIDDEN: 'warning', INACTIVE: 'neutral' }
export const PRICE_LIST_STATUS_TONE: Record<PriceListStatus, StatusTone> = { DRAFT: 'warning', PUBLISHED: 'success', ARCHIVED: 'neutral' }
export const APPLICABILITY_TONE: Record<PriceListApplicability, StatusTone> = { CURRENT: 'success', FUTURE: 'info', PAST: 'neutral' }

/** Parses a VND amount typed with or without thousands separators; null for empty / invalid / not above 0. */
export function parsePrice(value: string): number | null {
  const digits = value.replace(/[.,\s]/g, '')
  if (!/^\d+$/.test(digits)) return null
  const number = Number(digits)
  return number > 0 && number <= PRICE_MAX ? number : null
}

/**
 * UC-SA-07 / 08: a price list item still lacks a price. A lens product needs the pair and the piece price, a service only
 * the pair price; publishing needs every item priced.
 */
export function isPriceMissing(item: { lensProductId?: number | null; pair: string; piece: string }): boolean {
  return !parsePrice(item.pair) || (!!item.lensProductId && !parsePrice(item.piece))
}

// ---- Lookup of finished lenses and blanks (UC-DR-09, GBR-DR-12) ---------------------------------------------------

/** Keyword of the lookup lists (finished-lens code / name, blank code). */
export const LOOKUP_KEYWORD_MAX = 100
/** blank.blank_type values (DB V11 CHECK chk_blank_type). */
export const BLANK_TYPES: readonly BlankType[] = ['SV', 'FT', 'RT', 'PAL']
/** Blank diameters of the business (file 00 §3: Dia 60 / 65 / 70; no hard maximum). */
export const LOOKUP_DIAS: readonly number[] = [60, 65, 70]
/** Base and ADD are typed: DECIMAL(4,2) of blank.base / blank.add_power. */
export const BLANK_DECIMAL_PATTERN = /^\d{1,2}(\.\d{1,2})?$/

export type LookupTag = 'NOT_FOR_SALE' | 'NO_PRICE'
/**
 * Tag of a finished lens on the lookup (GBR-DR-12): price "x" / no price → "No price" (cannot be ordered, B16); a price but
 * no blank in the current mapping → "Not for sale". From the server's unavailableReasons, so it also works when the price is
 * hidden from the role (Lab Leader, file 00 §2).
 */
export function lookupTag(lens: Pick<LensProductResponse, 'unavailableReasons'>): LookupTag | null {
  if (lens.unavailableReasons.includes('NO_PRICE')) return 'NO_PRICE'
  if (lens.unavailableReasons.includes('NO_BLANK')) return 'NOT_FOR_SALE'
  return null
}
/** Base / ADD typed in a lookup filter; undefined when empty or not a DECIMAL(4,2). */
export function parseBlankDecimal(value: string): number | undefined {
  const text = value.trim().replace(',', '.')
  return BLANK_DECIMAL_PATTERN.test(text) ? Number(text) : undefined
}
