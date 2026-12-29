/**
 * Catalog DTOs written to the backend (develop 5a81511: LensProductController, AdditionalServiceController,
 * vn.ipoms.dto.response.catalog). Fields marked "FE keeps" are columns of DB V11 the backend DTO does not send yet:
 * optional, the screens work without them. Admin variants (paging, inactive rows, admin fields) are BE-MISSING:
 * types/catalog.ts (*AdminResponse). BigDecimal prices arrive as JSON numbers (integer VND).
 */
import type { PriceUnit } from '../catalog'
import type { TintType } from '../order'

/** GET /api/v1/lens-products: ACTIVE lenses of the order form, whole list (LensProductResponse.java). */
export interface LensProductResponse {
  id: number
  daisyCode: string
  nameDaisy: string
  brandId: number
  brandName: string
  lensTypeId: number
  lensTypeName: string
  lensDesignId: number | null
  lensDesignName: string | null
  visionZoneId: number | null
  visionZoneName: string | null
  refractiveIndexId: number
  /** Display name of the index, e.g. "1.60" (BE sends no numeric value; the mapper parses it). */
  refractiveIndexName: string
  lensMaterialId: number | null
  lensMaterialName: string | null
  coatingId: number | null
  coatingName: string | null
  /** Null when the lens has no color. */
  lensColorId: number | null
  lensColorName: string | null
  /** Null when the lens has no color feature (photochromic, polarized...). */
  colorFeatureId: number | null
  colorFeatureName: string | null
  /** VAT included, integer VND; the server sets the real price when the order is saved. */
  /** Null khi tròng chưa có giá cặp (BigDecimal của BE). */
  retailPricePair: number | null
  /** Null khi tròng chưa có giá chiếc; NO_PRICE chỉ khi thiếu cả hai giá. */
  retailPricePiece: number | null
  /** NOT_ACTIVE / NO_PRICE / NO_BLANK (LensProductServiceImpl#toResponse); NO_BLANK = no blank in the current conversion table. */
  unavailableReasons?: string[] | null
  // ---- FE keeps (BE THIẾU FIELD)
  /** lens_product.lw_code VARCHAR(20) (DB V11 16/11, e.g. PV5UWW). */
  lwCode?: string | null
  /** TODO(CHECK): row of the Zenoptic import file; no source in DB V11 or Report 3. */
  sourceRow?: number | null
}

/** GET /api/v1/catalog/technical-limits: active limits (BE-MISSING: removed in 5a81511, question to trenpt). Look up by id, names are for display. */
export interface TechnicalLimitResponse {
  lensTypeId: number
  refractiveIndexId: number
  /** Null = applies to every design. */
  lensDesignId: number | null
  sphMin: number
  sphMax: number
  cylMin: number
  cylMax: number
  /** |SPH| + |CYL| must not exceed this value (GBR-CM-02). */
  mcomp: number
  /** FE keeps, TODO(CHECK): the Zenoptic reference compares signed SPH + CYL to -mcomp; no source in DB V11. */
  mcompMode?: 'SIGNED_MIN'
}

/**
 * GET /api/v1/additional-services[?lensProductId=]: ACTIVE services, already filtered for the lens when lensProductId is
 * sent (AdditionalServiceResponse.java). The service rules and the over-limit flag stay on the server (5a81511).
 */
export interface AdditionalServiceResponse {
  id: number
  name: string
  serviceGroupId: number
  serviceGroupName: string
  /** VAT included, integer VND. */
  retailPrice: number
  /** How the price is counted for a line. */
  priceUnit: PriceUnit
  /** Mirror coating service (BE 7e13e69): the order form asks for the mirror colour. */
  mirrorCoating?: boolean
  /** Mandatory over-limit service (additional_service.is_mandatory_over_limit): added by the server (GBR-CM-02). */
  mandatoryOverLimit?: boolean
  /** Admin note of the service (UC-SA-10), shown as the hint under it on the order form. */
  note?: string | null
  /** additional_service.service_code: the Daisy code (e.g. 100001) on the BE, an older text code (TINT_SOLID…) in the mock. */
  serviceCode?: string
  /** Tint service (develop 415d61e9, additional_service.tint_type): the tint it does; null for any other service. */
  tintType?: TintType | null
  // ---- FE keeps (BE THIẾU FIELD)
  /** TODO(CHECK): service name of the Zenoptic reference form; no source in DB V11. */
  referenceName?: string
  /** TODO(CHECK): 'eye' | 'order' of the Zenoptic reference; DB V11 has price_unit only. */
  chargeBasis?: string
}
