import { http } from '@/services/apiClient'
import type { AdditionalServiceResponse, LensProductResponse, PageResponse, TechnicalLimitResponse } from '@/types/api'
import type {
  AdditionalServiceAdminResponse, AdditionalServiceFilter, BlankImportDetail, CatalogAttributes, CatalogImportResult, CatalogImportType, CatalogImportVersion,
  LensProductAdminResponse, LensProductFilter, PriceListDetail, PriceListFilter, PriceListResponse, SaveAdditionalServiceRequest, SaveLensProductRequest,
  SavePriceListRequest, SaveTechnicalLimitRequest, TechnicalLimitAdminResponse, TechnicalLimitFilter,
} from '@/types/catalog'

/**
 * Catalog (docs/api-catalog.md § catalog). One function per endpoint: called without a filter it is the backend list of
 * the order form (develop CatalogController); with a filter it is the System Admin variant (paging, inactive rows, admin
 * fields: BE-MISSING, UC-SA-09…11). The order form (domains/order) calls these functions too.
 */
const multipart = { headers: { 'Content-Type': 'multipart/form-data' } }
function importForm(file: File) {
  const form = new FormData()
  form.append('files', file)
  return form
}
const IMPORT_PATH: Record<CatalogImportType, string> = { LENS: '/catalog/lens-imports', BLANK: '/catalog/blank-imports' }
const LENS_PRODUCTS = '/catalog/lens-products'
const TECHNICAL_LIMITS = '/catalog/technical-limits'
const ADDITIONAL_SERVICES = '/catalog/additional-services'

/** Order form list (backend) without a filter, Admin page with one. */
interface ListOrAdminPage<Row, Filter, AdminRow> { (): Promise<Row[]>; (filter: Filter): Promise<PageResponse<AdminRow>> }
function listOrAdminPage<Row, Filter extends object, AdminRow>(path: string, adminFlag: Record<string, true>): ListOrAdminPage<Row, Filter, AdminRow> {
  return ((filter?: Filter) => filter ? http.get<PageResponse<AdminRow>>(path, { params: { ...filter, ...adminFlag } }) : http.get<Row[]>(path)) as ListOrAdminPage<Row, Filter, AdminRow>
}

export const catalogApi = {
  getAttributes: () => http.get<CatalogAttributes>('/catalog/attributes'),

  getLensProducts: listOrAdminPage<LensProductResponse, LensProductFilter, LensProductAdminResponse>(LENS_PRODUCTS, { includeUnavailable: true }),
  createLensProduct: (body: SaveLensProductRequest) => http.post<LensProductAdminResponse, SaveLensProductRequest>(LENS_PRODUCTS, body),
  updateLensProduct: (id: number, body: SaveLensProductRequest) => http.put<LensProductAdminResponse, SaveLensProductRequest>(`${LENS_PRODUCTS}/${id}`, body),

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

  getTechnicalLimits: listOrAdminPage<TechnicalLimitResponse, TechnicalLimitFilter, TechnicalLimitAdminResponse>(TECHNICAL_LIMITS, { admin: true }),
  createTechnicalLimit: (body: SaveTechnicalLimitRequest) => http.post<TechnicalLimitAdminResponse, SaveTechnicalLimitRequest>('/catalog/technical-limits', body),
  updateTechnicalLimit: (id: number, body: SaveTechnicalLimitRequest) => http.put<TechnicalLimitAdminResponse, SaveTechnicalLimitRequest>(`/catalog/technical-limits/${id}`, body),
  /** Soft delete (UC-SA-09 flow 6.3). */
  deleteTechnicalLimit: (id: number) => http.delete<null>(`/catalog/technical-limits/${id}`),

  getServices: listOrAdminPage<AdditionalServiceResponse, AdditionalServiceFilter, AdditionalServiceAdminResponse>(ADDITIONAL_SERVICES, { includeInactive: true }),
  createService: (body: SaveAdditionalServiceRequest) => http.post<AdditionalServiceAdminResponse, SaveAdditionalServiceRequest>('/catalog/additional-services', body),
  updateService: (id: number, body: SaveAdditionalServiceRequest) => http.put<AdditionalServiceAdminResponse, SaveAdditionalServiceRequest>(`/catalog/additional-services/${id}`, body),
  /** Soft delete (UC-SA-10 flow 6.3). */
  deleteService: (id: number) => http.delete<null>(`/catalog/additional-services/${id}`),
}
