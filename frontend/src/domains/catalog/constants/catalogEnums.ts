/**
 * Enums of the catalog domain (one file per domain, docs/api-wiring-guide.md § Enum). Values are the backend enum names
 * (vn.ipoms.entity.enums) = DB V11 CHECK values; labels come from locales/<lang>/*.json, never from these codes.
 */
import type { Availability, CatalogImportType, LensProductStatus, PriceListStatus, PriceUnit } from '@/types/catalog'

/** lens_product.status (backend LensProductStatus). */
export const LENS_PRODUCT_STATUSES = ['ACTIVE', 'HIDDEN', 'INACTIVE'] as const satisfies readonly LensProductStatus[]
/** price_list.status (backend PriceListStatus). */
export const PRICE_LIST_STATUSES = ['DRAFT', 'PUBLISHED', 'ARCHIVED'] as const satisfies readonly PriceListStatus[]
/** additional_service.price_unit (backend PriceUnit). */
export const PRICE_UNITS = ['PAIR', 'PIECE'] as const satisfies readonly PriceUnit[]
/** catalog_import.import_type (backend CatalogImportType). */
export const CATALOG_IMPORT_TYPES = ['LENS', 'BLANK'] as const satisfies readonly CatalogImportType[]
/** blank.blank_type (backend BlankType). */
export const BLANK_TYPES = ['SV', 'FT', 'RT', 'PAL'] as const
/** Computed by the server (UC-SA-11), not a DB column. */
export const AVAILABILITIES = ['AVAILABLE', 'UNAVAILABLE'] as const satisfies readonly Availability[]
