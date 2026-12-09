import type { PageResponse, TechnicalLimitResponse } from '@/types/api'
import type {
  AdditionalServiceAdminResponse, AdditionalServiceFilter, LensProductAdminResponse, LensProductFilter, PriceListDetail,
  PriceListResponse, PriceUnit, SaveAdditionalServiceRequest, SaveLensProductRequest, SaveTechnicalLimitRequest, TechnicalLimitAdminResponse,
  TechnicalLimitFilter, UnavailableReason,
} from '@/types/catalog'
import type { TintType } from '@/types/order'

/**
 * DTOs of the BE catalog controllers used by the System Admin (develop 3abe8a3: LensProductController, TechnicalLimitController,
 * AdditionalServiceController, PriceListController) and their mapping to the types of the Admin screens (UC-SA-07…11).
 */

/** Refractive index value: the BE sends the name only ("1.56"); BE THIẾU FIELD refractiveIndexValue. */
const indexValue = (name: string | null | undefined) => Number.parseFloat(name ?? '') || 0

const pageOf = <T,>(rows: T[], page = 0, size = 20): PageResponse<T> => {
  const totalPages = Math.ceil(rows.length / size)
  return { content: rows.slice(page * size, (page + 1) * size), page, size, totalElements: rows.length, totalPages, last: page >= totalPages - 1 }
}

// ---- Lens products -----------------------------------------------------------------------------------------------

export interface LensProductDto {
  id: number; daisyCode: string; nameDaisy: string; lwCode: string | null
  brandId: number; brandName: string
  lensTypeId: number; lensTypeName: string
  lensDesignId: number; lensDesignName: string
  visionZoneId: number | null; visionZoneName: string | null
  refractiveIndexId: number; refractiveIndexName: string
  lensMaterialId: number; lensMaterialName: string
  coatingId: number | null; coatingName: string | null
  lensColorId: number | null; lensColorName: string | null
  colorFeatureId: number | null; colorFeatureName: string | null
  retailPricePair: number | null; retailPricePiece: number | null
  status: LensProductAdminResponse['status']
  availability: LensProductAdminResponse['availability'] | null
  unavailableReasons: string[] | null
  priceListVersion: string | null
  blankCount: number | null
  version: number
}

export const toLensProductAdmin = (dto: LensProductDto): LensProductAdminResponse => ({
  id: dto.id, daisyCode: dto.daisyCode, nameDaisy: dto.nameDaisy, lwCode: dto.lwCode,
  brandId: dto.brandId, brandName: dto.brandName,
  lensTypeId: dto.lensTypeId, lensTypeName: dto.lensTypeName,
  designId: dto.lensDesignId, designName: dto.lensDesignName,
  visionZoneId: dto.visionZoneId, visionZoneName: dto.visionZoneName,
  refractiveIndexId: dto.refractiveIndexId, refractiveIndex: indexValue(dto.refractiveIndexName), refractiveIndexName: dto.refractiveIndexName,
  materialId: dto.lensMaterialId, materialName: dto.lensMaterialName,
  coatingId: dto.coatingId, coatingName: dto.coatingName,
  colorId: dto.lensColorId, colorName: dto.lensColorName,
  colorFeatureId: dto.colorFeatureId, colorFeatureName: dto.colorFeatureName,
  retailPricePair: dto.retailPricePair, retailPricePiece: dto.retailPricePiece,
  status: dto.status,
  availability: dto.availability ?? 'AVAILABLE',
  unavailableReasons: (dto.unavailableReasons ?? []) as UnavailableReason[],
  priceListVersion: dto.priceListVersion,
  blankCount: dto.blankCount ?? 0,
  version: dto.version,
})

/** GET /lens-products?page= (LensProductFilter of the BE: same names, includeUnavailable for the Admin). */
export const toLensProductQuery = (filter: LensProductFilter) => ({ ...filter, page: filter.page ?? 0, size: filter.size ?? 20 })

/** SaveLensProductRequest of the BE: lensDesignId, lensMaterialId, lensColorId. */
export const toSaveLensProductBody = (body: SaveLensProductRequest) => ({
  daisyCode: body.daisyCode, nameDaisy: body.nameDaisy, lwCode: body.lwCode || null,
  brandId: body.brandId, lensTypeId: body.lensTypeId, lensDesignId: body.designId, visionZoneId: body.visionZoneId,
  refractiveIndexId: body.refractiveIndexId, lensMaterialId: body.materialId, coatingId: body.coatingId,
  lensColorId: body.colorId, colorFeatureId: body.colorFeatureId, status: body.status,
  // The BE stores both prices as sent (LensProductServiceImpl.applyRequest): an update keeps the stored ones.
  retailPricePair: body.retailPricePair ?? null, retailPricePiece: body.retailPricePiece ?? null,
  ...(body.version !== undefined && { version: body.version }),
})

// ---- Technical limits --------------------------------------------------------------------------------------------

export interface TechnicalLimitDto {
  id: number
  lensTypeId: number; lensTypeCode: string; lensTypeName: string
  refractiveIndexId: number; refractiveIndexName: string
  lensDesignId: number | null; lensDesignName: string | null
  sphMin: number; sphMax: number; cylMin: number; cylMax: number; mcomp: number
  active: boolean
  version: number
}

/** Order form (Dealer / Branch / Sales): the BE returns every limit, inactive ones too; the form uses the active ones. */
export const toOrderFormLimits = (rows: TechnicalLimitDto[]): TechnicalLimitResponse[] => rows.filter(row => row.active).map(row => ({
  lensTypeId: row.lensTypeId, refractiveIndexId: row.refractiveIndexId, lensDesignId: row.lensDesignId,
  sphMin: row.sphMin, sphMax: row.sphMax, cylMin: row.cylMin, cylMax: row.cylMax, mcomp: row.mcomp,
}))

export const toTechnicalLimitAdmin = (row: TechnicalLimitDto): TechnicalLimitAdminResponse => ({
  id: row.id, lensTypeId: row.lensTypeId, lensTypeName: row.lensTypeName,
  refractiveIndexId: row.refractiveIndexId, refractiveIndex: indexValue(row.refractiveIndexName), refractiveIndexName: row.refractiveIndexName,
  lensDesignId: row.lensDesignId, lensDesignName: row.lensDesignName,
  sphMin: row.sphMin, sphMax: row.sphMax, cylMin: row.cylMin, cylMax: row.cylMax, mcomp: row.mcomp,
  isActive: row.active, version: row.version,
})

/**
 * GET /technical-limits returns one list: lens type, index and paging are applied here. For the Admin the BE also returns
 * the soft-deleted rows (active = false); there is no reactivation, so they are left out like deleted records.
 */
export const toTechnicalLimitPage = (rows: TechnicalLimitDto[], filter: TechnicalLimitFilter) => pageOf(rows
  .filter(row => row.active)
  .filter(row => filter.lensTypeId == null || row.lensTypeId === filter.lensTypeId)
  .filter(row => filter.refractiveIndexId == null || row.refractiveIndexId === filter.refractiveIndexId)
  .map(toTechnicalLimitAdmin), filter.page, filter.size)

export const toSaveTechnicalLimitBody = (body: SaveTechnicalLimitRequest) => ({ ...body })

// ---- Additional services -----------------------------------------------------------------------------------------

export interface AdditionalServiceDto {
  id: number; serviceCode: string; name: string
  serviceGroupId: number; serviceGroupName: string
  retailPrice: number; priceUnit: PriceUnit
  mirrorCoating: boolean; mandatoryOverLimit: boolean
  tintType?: TintType | null
  rules?: { lensTypeId: number | null; minIndexValue: number | null; photochromicAllowed: boolean; photochromicRequired: boolean }[]
  note: string | null
  status: 'ACTIVE' | 'INACTIVE'
  version: number
}

/** Rules and tint type as the BE sends them (develop 415d61e); the minimum index comes as a decimal. */
export const toServiceAdmin = (dto: AdditionalServiceDto): AdditionalServiceAdminResponse => ({
  id: dto.id, serviceCode: dto.serviceCode, serviceName: dto.name,
  serviceGroupId: dto.serviceGroupId, groupName: dto.serviceGroupName,
  retailPrice: dto.retailPrice, priceUnit: dto.priceUnit, note: dto.note, status: dto.status,
  isMandatoryOverLimit: dto.mandatoryOverLimit, version: dto.version, tintType: dto.tintType ?? null,
  rules: (dto.rules ?? []).map(rule => ({ lensTypeId: rule.lensTypeId, minIndexValue: rule.minIndexValue == null ? null : Number(rule.minIndexValue),
    photochromicAllowed: rule.photochromicAllowed, photochromicRequired: rule.photochromicRequired })),
})

export const toServicePage = (rows: AdditionalServiceDto[], filter: AdditionalServiceFilter) => {
  const keyword = filter.keyword?.trim().toLowerCase() ?? ''
  return pageOf(rows
    .filter(row => !keyword || row.serviceCode.toLowerCase().includes(keyword) || row.name.toLowerCase().includes(keyword))
    .filter(row => filter.serviceGroupId == null || row.serviceGroupId === filter.serviceGroupId)
    .filter(row => !filter.status || row.status === filter.status)
    .map(toServiceAdmin), filter.page, filter.size)
}

/**
 * SaveAdditionalServiceRequest of the BE: name; mirror coating and over-limit flags kept from the stored row (no field on the screen).
 * Rules are always sent (the whole list replaces the stored one). Each rule states both photochromic flags: a new rule without
 * them is stored as "not for photochromic lenses", which would hide the service from every photochromic lens (be-missing 59).
 */
export const toSaveServiceBody = (body: SaveAdditionalServiceRequest, current: AdditionalServiceDto | null) => ({
  serviceCode: body.serviceCode ?? current?.serviceCode ?? '',
  name: body.serviceName,
  serviceGroupId: body.serviceGroupId,
  retailPrice: body.retailPrice,
  priceUnit: body.priceUnit,
  mandatoryOverLimit: current?.mandatoryOverLimit ?? false,
  mirrorCoating: current?.mirrorCoating ?? false,
  tintType: body.tintType ?? null,
  rules: body.rules.map(rule => ({ lensTypeId: rule.lensTypeId, minIndexValue: rule.minIndexValue,
    photochromicAllowed: rule.photochromicAllowed ?? true, photochromicRequired: rule.photochromicRequired ?? false })),
  note: body.note || null,
  ...(body.version !== undefined && { version: body.version }),
})

// ---- Price lists -------------------------------------------------------------------------------------------------

export interface PriceListDto {
  id: number; versionCode: string; effectiveFrom: string | null
  status: PriceListResponse['status']; applicability: PriceListResponse['applicability']
  itemCount: number; missingPriceCount: number
  /** Account id only: BE THIẾU FIELD createdBy username. */
  createdBy: number | null
  createdAt: string
  publishedBy: { id: number; username: string } | null
  publishedAt: string | null
  items: { id: number; lensProductId: number | null; additionalServiceId: number | null; code: string; name: string; retailPricePair: number | null; retailPricePiece: number | null }[] | null
  version: number
}

export const toPriceList = (dto: PriceListDto): PriceListResponse => ({
  id: dto.id, versionCode: dto.versionCode, effectiveFrom: dto.effectiveFrom, status: dto.status, applicability: dto.applicability,
  itemCount: dto.itemCount, missingPriceCount: dto.missingPriceCount,
  createdBy: dto.createdBy == null ? '' : `#${dto.createdBy}`, createdAt: dto.createdAt,
  publishedBy: dto.publishedBy?.username ?? null, publishedAt: dto.publishedAt, version: dto.version,
})

export const toPriceListDetail = (dto: PriceListDto): PriceListDetail => ({
  ...toPriceList(dto),
  items: (dto.items ?? []).map(({ id: _id, ...item }) => item),
})
