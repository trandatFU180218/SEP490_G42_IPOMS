import type { PageResponse, TechnicalLimitResponse } from '@/types/api'
import type {
  AdditionalServiceAdminResponse, AdditionalServiceFilter, CatalogAttributes, LensProductAdminResponse, LensProductFilter, NamedRef, PriceListDetail,
  PriceListResponse, PriceUnit, SaveAdditionalServiceRequest, SaveLensProductRequest, SaveTechnicalLimitRequest, TechnicalLimitAdminResponse,
  TechnicalLimitFilter, UnavailableReason,
} from '@/types/catalog'

/**
 * DTOs of the BE catalog controllers used by the System Admin (develop 3abe8a3: LensProductController, TechnicalLimitController,
 * AdditionalServiceController, PriceListController) and their mapping to the types of the Admin screens (UC-SA-07…11).
 */

/**
 * TODO(CHECK): the BE requires a reason (≤ 500, audit) on every catalog write; the Admin screens have no field for it, so a
 * fixed text per action is sent (same as domains/account ADMIN_REASON).
 */
export const CATALOG_REASON = {
  saveLens: 'Lưu sản phẩm tròng (UC-SA-11)',
  saveLimit: 'Lưu giới hạn kỹ thuật (UC-SA-09)',
  deleteLimit: 'Ngừng giới hạn kỹ thuật (UC-SA-09)',
  saveService: 'Lưu dịch vụ thêm (UC-SA-10)',
  deleteService: 'Ngừng dịch vụ thêm (UC-SA-10)',
} as const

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

/** SaveLensProductRequest of the BE: lensDesignId, lensMaterialId, lensColorId; reason required (TODO(CHECK)). */
export const toSaveLensProductBody = (body: SaveLensProductRequest) => ({
  daisyCode: body.daisyCode, nameDaisy: body.nameDaisy, lwCode: body.lwCode || null,
  brandId: body.brandId, lensTypeId: body.lensTypeId, lensDesignId: body.designId, visionZoneId: body.visionZoneId,
  refractiveIndexId: body.refractiveIndexId, lensMaterialId: body.materialId, coatingId: body.coatingId,
  lensColorId: body.colorId, colorFeatureId: body.colorFeatureId, status: body.status,
  ...(body.version !== undefined && { version: body.version }),
  reason: CATALOG_REASON.saveLens,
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

/** GET /technical-limits returns one list: lens type, index and paging are applied here. */
export const toTechnicalLimitPage = (rows: TechnicalLimitDto[], filter: TechnicalLimitFilter) => pageOf(rows
  .filter(row => filter.lensTypeId == null || row.lensTypeId === filter.lensTypeId)
  .filter(row => filter.refractiveIndexId == null || row.refractiveIndexId === filter.refractiveIndexId)
  .map(toTechnicalLimitAdmin), filter.page, filter.size)

export const toSaveTechnicalLimitBody = (body: SaveTechnicalLimitRequest) => ({ ...body, reason: CATALOG_REASON.saveLimit })

// ---- Additional services -----------------------------------------------------------------------------------------

export interface AdditionalServiceDto {
  id: number; serviceCode: string; name: string
  serviceGroupId: number; serviceGroupName: string
  retailPrice: number; priceUnit: PriceUnit
  mirrorCoating: boolean; mandatoryOverLimit: boolean
  note: string | null
  status: 'ACTIVE' | 'INACTIVE'
  version: number
}

/** BE THIẾU FIELD rules (service_rule: lens type + minimum index); the Admin form shows none. */
export const toServiceAdmin = (dto: AdditionalServiceDto): AdditionalServiceAdminResponse => ({
  id: dto.id, serviceCode: dto.serviceCode, serviceName: dto.name,
  serviceGroupId: dto.serviceGroupId, groupName: dto.serviceGroupName,
  retailPrice: dto.retailPrice, priceUnit: dto.priceUnit, note: dto.note, status: dto.status,
  isMandatoryOverLimit: dto.mandatoryOverLimit, rules: [], version: dto.version,
})

export const toServicePage = (rows: AdditionalServiceDto[], filter: AdditionalServiceFilter) => {
  const keyword = filter.keyword?.trim().toLowerCase() ?? ''
  return pageOf(rows
    .filter(row => !keyword || row.serviceCode.toLowerCase().includes(keyword) || row.name.toLowerCase().includes(keyword))
    .filter(row => filter.serviceGroupId == null || row.serviceGroupId === filter.serviceGroupId)
    .filter(row => !filter.status || row.status === filter.status)
    .map(toServiceAdmin), filter.page, filter.size)
}

/** SaveAdditionalServiceRequest of the BE: name; mirror coating and over-limit flags kept from the stored row (no field on the screen). */
export const toSaveServiceBody = (body: SaveAdditionalServiceRequest, current: AdditionalServiceDto | null) => ({
  serviceCode: body.serviceCode ?? current?.serviceCode ?? '',
  name: body.serviceName,
  serviceGroupId: body.serviceGroupId,
  retailPrice: body.retailPrice,
  priceUnit: body.priceUnit,
  mandatoryOverLimit: current?.mandatoryOverLimit ?? false,
  mirrorCoating: current?.mirrorCoating ?? false,
  note: body.note || null,
  ...(body.version !== undefined && { version: body.version }),
  reason: CATALOG_REASON.saveService,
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

// ---- Attributes --------------------------------------------------------------------------------------------------

const unique = <T extends { id: number }>(rows: (T | null)[]) =>
  [...new Map(rows.filter((row): row is T => row != null && row.id != null).map(row => [row.id, row])).values()]
    .sort((a, b) => String((a as unknown as NamedRef).name).localeCompare(String((b as unknown as NamedRef).name)))
const ref = (id: number | null, name: string | null): NamedRef | null => id == null ? null : { id, name: name ?? '' }

/**
 * TODO(BE): no lookup endpoint (GET /catalog/attributes is BE-MISSING). The lists are built from the values the stored lens
 * products, technical limits and services already use, so a value no row uses yet cannot be picked. Coating hasArCoat is
 * unknown (false) until the BE sends it.
 */
export function toAttributes(lenses: LensProductDto[], limits: TechnicalLimitDto[], services: AdditionalServiceDto[]): CatalogAttributes {
  const codeByType = new Map(limits.map(row => [row.lensTypeId, row.lensTypeCode]))
  return {
    brands: unique(lenses.map(row => ref(row.brandId, row.brandName))),
    lensTypes: unique([...lenses.map(row => ref(row.lensTypeId, row.lensTypeName)), ...limits.map(row => ref(row.lensTypeId, row.lensTypeName))])
      .map(row => ({ ...row, code: codeByType.get(row.id) ?? '' })),
    designs: unique([...lenses.map(row => ref(row.lensDesignId, row.lensDesignName)), ...limits.map(row => ref(row.lensDesignId, row.lensDesignName))]),
    visionZones: unique(lenses.map(row => ref(row.visionZoneId, row.visionZoneName))),
    materials: unique(lenses.map(row => ref(row.lensMaterialId, row.lensMaterialName))),
    colors: unique(lenses.map(row => ref(row.lensColorId, row.lensColorName))),
    colorFeatures: unique(lenses.map(row => ref(row.colorFeatureId, row.colorFeatureName))),
    refractiveIndexes: unique([...lenses.map(row => ref(row.refractiveIndexId, row.refractiveIndexName)), ...limits.map(row => ref(row.refractiveIndexId, row.refractiveIndexName))])
      .map(row => ({ ...row, value: indexValue(row.name) })),
    coatings: unique(lenses.map(row => ref(row.coatingId, row.coatingName))).map(row => ({ ...row, hasArCoat: false })),
    serviceGroups: unique(services.map(row => ref(row.serviceGroupId, row.serviceGroupName))),
  }
}
