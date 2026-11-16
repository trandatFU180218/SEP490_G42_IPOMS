import type { StatusTone } from '@/components/common/StatusBadge'
import type { Availability, LensProductStatus, PriceListApplicability, PriceListStatus } from '@/types/catalog'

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
