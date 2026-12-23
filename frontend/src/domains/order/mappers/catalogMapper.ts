import type { AdditionalServiceResponse as ServiceDto, LensProductResponse, TechnicalLimitResponse } from '@/types/api'
import type { AdditionalServiceResponse, BranchOption, DealerContextResponse, LensCatalogItem } from '@/types/order'
import type { BranchOptionResponse, DealerResponse } from '@/types/api'
import type { DealerDetailResponse } from '@/types/dealer'

/**
 * API DTO (types/api) → view models of the RX form. A backend DTO change is fixed here and in types/api only
 * (docs/api-wiring-guide.md). Fields the backend does not send yet (BE THIẾU FIELD) fall back to '' / null.
 */
/**
 * Numeric index from its display name ("1.60", "1.67 MR-7"): BE LensProductResponse has no numeric value (5a81511).
 * TODO(CHECK): ask BE for refractive_index.index_value if a name ever starts without the number; NaN then shows as 0.
 */
const indexValue = (name: string) => { const value = Number.parseFloat(name); return Number.isFinite(value) ? value : 0 }

export const toLensCatalogItem = (lens: LensProductResponse): LensCatalogItem => ({
  id: lens.id,
  lensTypeId: lens.lensTypeId,
  refractiveIndexId: lens.refractiveIndexId,
  lensDesignId: lens.lensDesignId,
  daisyCode: lens.daisyCode,
  ...(lens.sourceRow != null ? { sourceRow: lens.sourceRow } : {}),
  nameDaisy: lens.nameDaisy,
  nameLw: lens.lwCode ?? '',
  brand: lens.brandName,
  materialName: lens.lensMaterialName ?? '',
  refractiveIndex: indexValue(lens.refractiveIndexName),
  refractiveIndexLabel: lens.refractiveIndexName,
  lensTypeName: lens.lensTypeName,
  designName: lens.lensDesignName ?? '',
  visualPriorityName: lens.visionZoneName ?? null,
  coatingName: lens.coatingName ?? '',
  colorName: lens.lensColorName ?? null,
  polarxName: lens.colorFeatureName,
  unitPricePair: lens.retailPricePair,
  unitPriceSingle: lens.retailPricePiece,
  notAvailable: (lens.unavailableReasons ?? []).includes('NO_BLANK'),
})

export const toFormService = (service: ServiceDto): AdditionalServiceResponse => ({
  id: service.id,
  serviceCode: service.serviceCode ?? '',
  serviceName: service.name,
  retailPrice: service.retailPrice,
  groupName: service.serviceGroupName,
  ...(service.referenceName ? { referenceName: service.referenceName } : {}),
  chargeBasis: service.chargeBasis ?? (service.priceUnit === 'PIECE' ? 'eye' : 'order'),
  priceUnit: service.priceUnit,
  tinting: service.tintType != null,
  mirrorCoating: !!service.mirrorCoating,
  mandatoryOverLimit: !!service.mandatoryOverLimit,
  note: service.note ?? null,
})

/** Limit of a lens (GBR-CM-02): same type, index and design; otherwise the row for every design (lensDesignId null). */
export function findTechnicalLimit(limits: readonly TechnicalLimitResponse[], lens: Pick<LensCatalogItem, 'lensTypeId' | 'refractiveIndexId' | 'lensDesignId'>) {
  const same = limits.filter(limit => limit.lensTypeId === lens.lensTypeId && limit.refractiveIndexId === lens.refractiveIndexId)
  return same.find(limit => limit.lensDesignId != null && limit.lensDesignId === lens.lensDesignId) ?? same.find(limit => limit.lensDesignId == null) ?? null
}

const toBranchOption = (branch: BranchOptionResponse): BranchOption =>
  ({ id: branch.id, nameBranch: branch.name, branchCode: branch.branchCode ?? '', address: branch.address ?? '' })

/**
 * Order header (GBR-CM-11) from GET /dealers/me (dealer account) or the dealer detail (Sales), plus GET /dealers/{id}/branches.
 * branchId: the Branch account's own branch (from the sign-in), null for Head Office and the Sales.
 */
export function toDealerContext(dealer: DealerResponse | DealerDetailResponse, branches: BranchOptionResponse[], branchId: number | null): DealerContextResponse {
  const name = 'name' in dealer ? dealer.name : dealer.dealerName
  return {
    dealerId: dealer.id, dealerCode: dealer.dealerCode, dealerName: name, taxCode: dealer.taxCode ?? null, salesName: dealer.salesName ?? null,
    salesEmployeeCode: 'salesEmployeeCode' in dealer ? dealer.salesEmployeeCode ?? null : null,
    branchId, branches: branches.map(toBranchOption),
    ...(dealer.address != null ? { address: dealer.address } : {}), ...(dealer.phone ? { phone: dealer.phone } : {}),
    // Only the dealer detail a Sales reads carries the discount; a dealer account never receives it (GBR-CM-08).
    defaultDiscountPercent: 'discountPercent' in dealer ? dealer.discountPercent : null,
  }
}
