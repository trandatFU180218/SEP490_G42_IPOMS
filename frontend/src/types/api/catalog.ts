/**
 * Catalog DTOs written to the backend (develop CatalogController, vn.ipoms.dto.response.catalog). Fields marked
 * "FE keeps" are columns of DB V11 the backend DTO does not send yet: optional, the screens work without them.
 * Admin variants (paging, inactive rows, admin fields) are BE-MISSING: types/catalog.ts (*AdminResponse).
 */
import type { PriceUnit } from '../catalog'

/** GET /api/v1/catalog/lens-products: ACTIVE lenses of the order form, whole list (LensProductResponse.java). */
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
  refractiveIndexId: number
  refractiveIndexName: string
  /** Compared with the minimum index of the additional service rules. */
  refractiveIndexValue: number
  coatingId: number | null
  coatingName: string | null
  /** Null when the lens has no color feature (photochromic, polarized...). */
  colorFeatureId: number | null
  colorFeatureName: string | null
  /** VAT included, integer VND; the server sets the real price when the order is saved. */
  retailPricePair: number
  retailPricePiece: number
  // ---- FE keeps (BE THIẾU FIELD): lens_product columns of DB V11 used by the RX form cascade (UC-DE-01 step 2).
  /** lens_product.lw_code VARCHAR(20) (DB V11 16/11, e.g. PV5UWW). */
  lwCode?: string | null
  /** lens_material.name. */
  materialName?: string | null
  /** vision zone / corridor of progressive lenses. */
  visionZoneName?: string | null
  /** lens_color.name. */
  colorName?: string | null
  /** TODO(CHECK): row of the Zenoptic import file; no source in DB V11 or Report 3. */
  sourceRow?: number | null
}

/** GET /api/v1/catalog/technical-limits: active limits (TechnicalLimitResponse.java). Look up by id, names are for display. */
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

/** Condition under which an additional service may be picked for a lens (ServiceRuleResponse.java). */
export interface ServiceRuleResponse {
  /** Null = every lens type. */
  lensTypeId: number | null
  /** Null = no minimum; compared with LensProductResponse.refractiveIndexValue. */
  minIndexValue: number | null
  photochromicAllowed: boolean
  tintAllowed: boolean
}

/** GET /api/v1/catalog/additional-services: ACTIVE services with their rules (AdditionalServiceResponse.java). */
export interface AdditionalServiceResponse {
  id: number
  name: string
  serviceGroupId: number
  serviceGroupName: string
  /** VAT included, integer VND. */
  retailPrice: number
  /** How the price is counted for a line. */
  priceUnit: PriceUnit
  /** Picked automatically when an eye exceeds the technical limit. */
  mandatoryOverLimit: boolean
  /** Empty = no restriction. */
  rules: ServiceRuleResponse[]
  // ---- FE keeps (BE THIẾU FIELD)
  /** additional_service.service_code (DB V11): shown with the name, keys the service translations. */
  serviceCode?: string
  /** TODO(CHECK): service name of the Zenoptic reference form; no source in DB V11. */
  referenceName?: string
  /** TODO(CHECK): 'eye' | 'order' of the Zenoptic reference; DB V11 has price_unit only. */
  chargeBasis?: string
  /** TODO(CHECK): tinting service flag of the Zenoptic reference; DB V11 has the rules' tint_allowed only. */
  tinting?: boolean
}
