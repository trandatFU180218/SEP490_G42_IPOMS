import type { TintType } from './order'
import type { PageParams } from './api/common'

/**
 * System Admin master data (UC-SA-07…12, 14; DB V11 lens_product, price_list, technical_limit, additional_service, blank,
 * lens_blank_conversion, catalog_import). docs/api-catalog.md § catalog.
 */

export interface NamedRef { id: number; name: string }

/** Lookup lists of GET /catalog/attributes, used by the admin forms. */
export interface CatalogAttributes {
  brands: NamedRef[]
  lensTypes: (NamedRef & { code: string })[]
  designs: NamedRef[]
  visionZones: NamedRef[]
  materials: NamedRef[]
  colors: NamedRef[]
  colorFeatures: NamedRef[]
  refractiveIndexes: (NamedRef & { value: number })[]
  /** coating.has_ar_coat (DB V11, read only): false = Coat One, stage 4 AR Coat not suggested. */
  coatings: (NamedRef & { hasArCoat: boolean })[]
  serviceGroups: NamedRef[]
}

/** lens_product.status: HIDDEN = kept but not shown to dealers; INACTIVE = no longer sold. */
export type LensProductStatus = 'ACTIVE' | 'HIDDEN' | 'INACTIVE'
export type Availability = 'AVAILABLE' | 'UNAVAILABLE'
/** Why a product is Unavailable (UC-SA-11 step 3; GBR-SA-01 for the blank). */
export type UnavailableReason = 'NOT_ACTIVE' | 'NO_PRICE' | 'NO_BLANK'

export interface LensProductResponse {
  id: number
  daisyCode: string
  nameDaisy: string
  lwCode: string | null
  brandId: number; brandName: string
  lensTypeId: number; lensTypeName: string
  designId: number; designName: string
  visionZoneId: number | null; visionZoneName: string | null
  refractiveIndexId: number; refractiveIndex: number; refractiveIndexName: string
  materialId: number; materialName: string
  coatingId: number | null; coatingName: string | null
  colorId: number | null; colorName: string | null
  colorFeatureId: number | null; colorFeatureName: string | null
  /** Price of the published price list in effect (VAT included); null = no price, never 0. */
  retailPricePair: number | null
  retailPricePiece: number | null
  status: LensProductStatus
  /** Computed by the server, read-only (UC-SA-11 flow 6.2). */
  availability: Availability
  unavailableReasons: UnavailableReason[]
  /** Price list version the price comes from. */
  priceListVersion: string | null
  /** Blanks of the current conversion table. */
  blankCount: number
  version: number
}

/** Name of the Admin variant in the API contract (types/api): the form variant of the backend is types/api/catalog LensProductResponse. */
export type LensProductAdminResponse = LensProductResponse

export interface LensProductFilter extends PageParams {
  /** Daisy code, LensWare code or name (≤ 100). */
  keyword?: string
  lensTypeId?: number
  refractiveIndexId?: number
  coatingId?: number
  availability?: Availability
  /** ADMIN only: also the Unavailable / hidden products, with the admin fields. */
  includeUnavailable?: boolean
  // ---- Lookup (UC-DR-09, GBR-DR-12, new 16/11): finished-lens filter design, shared filters material / colour / feature.
  designId?: number
  materialId?: number
  colorId?: number
  colorFeatureId?: number
}

/** blank.blank_type (DB V11 CHECK, enum Java BlankType): the blank design of the lookup (UC-DR-09). */
export type BlankType = 'SV' | 'FT' | 'RT' | 'PAL'

/**
 * GET /blanks with paging (lookup UC-DR-09, GBR-DR-12): blanks of the current import version, only those with a code.
 * Shared filters index / material; blank filters dia, base, ADD, brand, blank design. Colour / feature: the blank table
 * has no such column (PENDING, question to BE), so they filter the finished lenses only.
 */
export interface BlankFilter extends PageParams {
  /** Blank code (≤ 30). */
  keyword?: string
  refractiveIndexId?: number
  materialId?: number
  brandId?: number
  dia?: number
  base?: number
  addPower?: number
  blankType?: BlankType
}

export interface SaveLensProductRequest {
  daisyCode: string
  nameDaisy: string
  lwCode: string
  brandId: number
  lensTypeId: number
  designId: number
  visionZoneId: number | null
  refractiveIndexId: number
  materialId: number
  coatingId: number | null
  colorId: number | null
  colorFeatureId: number | null
  status: LensProductStatus
  /**
   * Retail prices of the product, read-only on the form (they come from the published price list, UC-SA-08). An update sends
   * the stored values back: the BE writes both fields as sent, so leaving them out would clear the prices (found 03/12).
   */
  retailPricePair?: number | null
  retailPricePiece?: number | null
  version?: number
}

/** catalog_import.import_type: LENS = product catalog (FILE-01), BLANK = blank list + conversion table (FILE-05). */
export type CatalogImportType = 'LENS' | 'BLANK'
export type ImportRowAction = 'ADD' | 'CHANGE' | 'REMOVE' | 'UNCHANGED'

export interface ImportRowResult {
  /** Sheet of the row: "Products", "Blanks" or "Conversion". */
  sheet: string
  row: number
  code: string
  name: string
  action: ImportRowAction
  errors: string[]
  /** Lens import: the availability the product will have (UC-SA-12 step 5). */
  availability?: Availability
  unavailableReasons?: UnavailableReason[]
}

export interface CatalogImportVersion {
  id: number
  importType: CatalogImportType
  versionNo: number
  fileName: string
  rowCount: number
  rowsChanged: number
  isCurrent: boolean
  importedBy: string
  importedAt: string
  /** BLANK only. */
  blankCount?: number
  conversionCount?: number
}

/** POST /catalog/lens-imports and /catalog/blank-imports. dryRun = validate only (step 4), nothing is saved. */
export interface CatalogImportResult {
  dryRun: boolean
  fileName: string
  rows: ImportRowResult[]
  added: number
  changed: number
  removed: number
  rejected: number
  /** Saved version; null for a dry run or when nothing was saved. */
  version: CatalogImportVersion | null
  /** BLANK: priced finished lenses without a blank in the new version (GBR-SA-01, MSG-CM-20). */
  lensesWithoutBlank: { id: number; daisyCode: string; nameDaisy: string }[]
}

export interface BlankRow {
  id: number
  blankCode: string
  brandName: string
  refractiveIndex: number
  materialName: string
  base: number | null
  dia: number | null
  addPower: number | null
  /** blank.blank_type */
  blankType: 'SV' | 'FT' | 'RT' | 'PAL'
}

export interface ConversionRow { daisyCode: string; nameDaisy: string; blankCode: string }

export interface BlankImportDetail extends CatalogImportVersion { blanks: BlankRow[]; conversions: ConversionRow[] }

export type PriceListStatus = 'DRAFT' | 'PUBLISHED' | 'ARCHIVED'
/** CURRENT = the published version in effect; FUTURE = published, effective later; PAST = replaced. */
export type PriceListApplicability = 'CURRENT' | 'FUTURE' | 'PAST'

export interface PriceListResponse {
  id: number
  versionCode: string
  effectiveFrom: string | null
  status: PriceListStatus
  applicability: PriceListApplicability | null
  itemCount: number
  /** Items of the version without any price (allowed in a draft, blocks publishing). */
  missingPriceCount: number
  createdBy: string
  createdAt: string
  publishedBy: string | null
  publishedAt: string | null
  version: number
}

export interface PriceListItem {
  lensProductId: number | null
  additionalServiceId: number | null
  code: string
  name: string
  retailPricePair: number | null
  retailPricePiece: number | null
}

export interface PriceListDetail extends PriceListResponse { items: PriceListItem[] }

export interface PriceListFilter extends PageParams {
  keyword?: string
  status?: PriceListStatus
}

export interface SavePriceListRequest {
  versionCode: string
  effectiveFrom: string | null
  /** Create only: copy the prices of this version. */
  copyFromId?: number | null
  items: Omit<PriceListItem, 'code' | 'name'>[]
  version?: number
}

export interface TechnicalLimitAdminResponse {
  id: number
  lensTypeId: number; lensTypeName: string
  refractiveIndexId: number; refractiveIndex: number; refractiveIndexName: string
  /** null = every design (technical_limit.lens_design_id). */
  lensDesignId: number | null; lensDesignName: string | null
  sphMin: number; sphMax: number; cylMin: number; cylMax: number; mcomp: number
  isActive: boolean
  version: number
}

export interface TechnicalLimitFilter extends PageParams {
  lensTypeId?: number
  refractiveIndexId?: number
  /** ADMIN only: the admin fields above instead of the order-form shape. */
  admin?: boolean
}

export interface SaveTechnicalLimitRequest {
  lensTypeId: number
  refractiveIndexId: number
  lensDesignId: number | null
  sphMin: number; sphMax: number; cylMin: number; cylMax: number; mcomp: number
  version?: number
}

/** ORDER: one price for the whole order (develop aebf89f, rush fee); not offered on the Admin form for now (be-missing 57). */
export type PriceUnit = 'PAIR' | 'PIECE' | 'ORDER'

/**
 * One service_rule: lens type (null = every type) and minimum index (null = none); photochromic lenses: allowed / only them
 * (develop 415d61e). The BE stores the flags per rule; the Admin form sets the same flags on every rule of the service.
 */
export interface ServiceRule { lensTypeId: number | null; minIndexValue: number | null; photochromicAllowed?: boolean; photochromicRequired?: boolean }

export interface AdditionalServiceAdminResponse {
  id: number
  serviceCode: string
  serviceName: string
  serviceGroupId: number; groupName: string
  retailPrice: number
  priceUnit: PriceUnit
  note: string | null
  status: 'ACTIVE' | 'INACTIVE'
  /** The over-limit processing service required by GBR-CM-02: protected from deletion. */
  isMandatoryOverLimit: boolean
  /** Compatibility (service_rule); empty = every lens. */
  rules: ServiceRule[]
  /** Tint type the order line must have when this service is picked (additional_service.tint_type); null = none. */
  tintType?: TintType | null
  version: number
}

export interface AdditionalServiceFilter extends PageParams {
  keyword?: string
  serviceGroupId?: number
  status?: 'ACTIVE' | 'INACTIVE'
  /** ADMIN only: inactive services too, with the admin fields. */
  includeInactive?: boolean
}

export interface SaveAdditionalServiceRequest {
  /** Create only. */
  serviceCode?: string
  serviceName: string
  serviceGroupId: number
  retailPrice: number
  priceUnit: PriceUnit
  note: string
  status: 'ACTIVE' | 'INACTIVE'
  rules: ServiceRule[]
  tintType?: TintType | null
  version?: number
}
