import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  AdditionalServiceAdminResponse, AdditionalServiceFilter, BlankImportDetail, CatalogAttributes, CatalogImportResult, CatalogImportType, CatalogImportVersion,
  LensProductFilter, LensProductResponse, PriceListDetail, PriceListFilter, PriceListResponse, SaveAdditionalServiceRequest, SaveLensProductRequest,
  SavePriceListRequest, SaveTechnicalLimitRequest, TechnicalLimitAdminResponse, TechnicalLimitFilter,
} from '@/types/catalog'

/**
 * System Admin master data (UC-SA-07…12, 14; docs/api-catalog.md § catalog). The read endpoints are the ones of the order
 * form (orderFormApi in domains/order) with an admin flag that adds unavailable / inactive rows, the admin fields and
 * paging; the order form keeps its own calls (a domain cannot import another domain).
 */
const multipart = { headers: { 'Content-Type': 'multipart/form-data' } }
function importForm(file: File) {
  const form = new FormData()
  form.append('files', file)
  return form
}
const IMPORT_PATH: Record<CatalogImportType, string> = { LENS: '/catalog/lens-imports', BLANK: '/catalog/blank-imports' }

export const catalogApi = {
  getAttributes: () => http.get<CatalogAttributes>('/catalog/attributes'),

  getLensProducts: (filter: LensProductFilter) => http.get<PageResponse<LensProductResponse>>('/catalog/lenses', { params: { ...filter, includeUnavailable: true } }),
  createLensProduct: (body: SaveLensProductRequest) => http.post<LensProductResponse, SaveLensProductRequest>('/catalog/lenses', body),
  updateLensProduct: (id: number, body: SaveLensProductRequest) => http.put<LensProductResponse, SaveLensProductRequest>(`/catalog/lenses/${id}`, body),

  getImports: (type: CatalogImportType) => http.get<CatalogImportVersion[]>(IMPORT_PATH[type]),
  getBlankImport: (id: number) => http.get<BlankImportDetail>(`/catalog/blank-imports/${id}`),
  /** dryRun = validate and preview only (UC-SA-12 step 4, UC-SA-14 step 3); otherwise save a new version. */
  importFile: (type: CatalogImportType, file: File, dryRun: boolean) =>
    http.post<CatalogImportResult, FormData>(IMPORT_PATH[type], importForm(file), { ...multipart, params: { dryRun } }),

  getPriceLists: (filter: PriceListFilter) => http.get<PageResponse<PriceListResponse>>('/price-lists', { params: filter }),
  getPriceList: (id: number) => http.get<PriceListDetail>(`/price-lists/${id}`),
  createPriceList: (body: SavePriceListRequest) => http.post<PriceListDetail, SavePriceListRequest>('/price-lists', body),
  updatePriceList: (id: number, body: SavePriceListRequest) => http.put<PriceListDetail, SavePriceListRequest>(`/price-lists/${id}`, body),
  /** UC-SA-08: Draft only; the server checks the date, completeness and conflicts. */
  publishPriceList: (id: number, version: number) => http.post<PriceListDetail>(`/price-lists/${id}/publish`, { version }),

  getTechnicalLimits: (filter: TechnicalLimitFilter) => http.get<PageResponse<TechnicalLimitAdminResponse>>('/catalog/technical-limits', { params: { ...filter, admin: true } }),
  createTechnicalLimit: (body: SaveTechnicalLimitRequest) => http.post<TechnicalLimitAdminResponse, SaveTechnicalLimitRequest>('/catalog/technical-limits', body),
  updateTechnicalLimit: (id: number, body: SaveTechnicalLimitRequest) => http.put<TechnicalLimitAdminResponse, SaveTechnicalLimitRequest>(`/catalog/technical-limits/${id}`, body),
  /** Soft delete (UC-SA-09 flow 6.3). */
  deleteTechnicalLimit: (id: number) => http.delete<null>(`/catalog/technical-limits/${id}`),

  getServices: (filter: AdditionalServiceFilter) => http.get<PageResponse<AdditionalServiceAdminResponse>>('/catalog/additional-services', { params: { ...filter, includeInactive: true } }),
  createService: (body: SaveAdditionalServiceRequest) => http.post<AdditionalServiceAdminResponse, SaveAdditionalServiceRequest>('/catalog/additional-services', body),
  updateService: (id: number, body: SaveAdditionalServiceRequest) => http.put<AdditionalServiceAdminResponse, SaveAdditionalServiceRequest>(`/catalog/additional-services/${id}`, body),
  /** Soft delete (UC-SA-10 flow 6.3). */
  deleteService: (id: number) => http.delete<null>(`/catalog/additional-services/${id}`),
}
