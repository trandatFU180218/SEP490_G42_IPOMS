import { http } from '@/services/apiClient'
import type { AdditionalServiceResponse, LensProductResponse, PageResponse, TechnicalLimitResponse } from '@/types/api'
import type {
  AdditionalServiceAdminResponse, AdditionalServiceFilter, BlankImportDetail, CatalogAttributes, CatalogImportResult, CatalogImportType, CatalogImportVersion,
  LensProductAdminResponse, LensProductFilter, PriceListDetail, PriceListFilter, PriceListResponse, SaveAdditionalServiceRequest, SaveLensProductRequest,
  SavePriceListRequest, SaveTechnicalLimitRequest, TechnicalLimitAdminResponse, TechnicalLimitFilter,
} from '@/types/catalog'

/**
 * Catalog (docs/api-catalog.md § catalog). One function per endpoint: called without a filter it is the list of the order
 * form; with a filter it is the System Admin variant (paging, inactive rows, admin fields: BE-MISSING, UC-SA-09…11).
 * develop 5a81511 (15/11): BE moved the lists to /lens-products and /additional-services (LensProductController,
 * AdditionalServiceController) and removed /catalog/technical-limits; the FE still calls the old paths until the wire-api
 * table is approved. The order form (domains/order) calls these functions too.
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
  // GET /api/v1/catalog/attributes | BE-MISSING | bảng lookup DB V11 (brand, lens_type, lens_design, refractive_index, coating…)
  getAttributes: () => http.get<CatalogAttributes>('/catalog/attributes'),

  // GET /api/v1/catalog/lens-products | LỆCH BE: BE path GET /api/v1/lens-products (5a81511); tên field lensMaterialName,lensColorName (FE materialName,colorName); BE bỏ refractiveIndexValue; BE THIẾU FIELD: lwCode; bản Admin (filter: phân trang, includeUnavailable, trường quản trị) BE-MISSING | UC-DE-01, GBR-CM-14, UC-SA-11
  getLensProducts: listOrAdminPage<LensProductResponse, LensProductFilter, LensProductAdminResponse>(LENS_PRODUCTS, { includeUnavailable: true }),
  // POST /api/v1/catalog/lens-products | BE-MISSING | UC-SA-11
  createLensProduct: (body: SaveLensProductRequest) => http.post<LensProductAdminResponse, SaveLensProductRequest>(LENS_PRODUCTS, body),
  // PUT /api/v1/catalog/lens-products/{id} | BE-MISSING | UC-SA-11
  updateLensProduct: (id: number, body: SaveLensProductRequest) => http.put<LensProductAdminResponse, SaveLensProductRequest>(`${LENS_PRODUCTS}/${id}`, body),

  // GET /api/v1/catalog/{lens|blank}-imports | BE-MISSING | UC-SA-12, UC-SA-14, catalog_import
  getImports: (type: CatalogImportType) => http.get<CatalogImportVersion[]>(IMPORT_PATH[type]),
  // GET /api/v1/catalog/blank-imports/{id} | BE-MISSING | UC-SA-14
  getBlankImport: (id: number) => http.get<BlankImportDetail>(`/catalog/blank-imports/${id}`),
  // POST /api/v1/catalog/{lens|blank}-imports | BE-MISSING | UC-SA-12, UC-SA-14, catalog_import
  /** dryRun = validate and preview only (UC-SA-12 step 4, UC-SA-14 step 3); otherwise save a new version. */
  importFile: (type: CatalogImportType, file: File, dryRun: boolean) =>
    http.post<CatalogImportResult, FormData>(IMPORT_PATH[type], importForm(file), { ...multipart, params: { dryRun } }),

  // GET /api/v1/price-lists | BE-MISSING | UC-SA-07
  getPriceLists: (filter: PriceListFilter) => http.get<PageResponse<PriceListResponse>>('/price-lists', { params: filter }),
  // GET /api/v1/price-lists/{id} | BE-MISSING | UC-SA-08 (theo resource)
  getPriceList: (id: number) => http.get<PriceListDetail>(`/price-lists/${id}`),
  // POST /api/v1/price-lists | BE-MISSING | UC-SA-07, UC-SA-08 (theo resource)
  createPriceList: (body: SavePriceListRequest) => http.post<PriceListDetail, SavePriceListRequest>('/price-lists', body),
  // PUT /api/v1/price-lists/{id} | BE-MISSING | UC-SA-08 (theo resource)
  updatePriceList: (id: number, body: SavePriceListRequest) => http.put<PriceListDetail, SavePriceListRequest>(`/price-lists/${id}`, body),
  // POST /api/v1/price-lists/{id}/publish | BE-MISSING | UC-SA-08
  /** UC-SA-08: Draft only; the server checks the date, completeness and conflicts. */
  publishPriceList: (id: number, version: number) => http.post<PriceListDetail>(`/price-lists/${id}/publish`, { version }),

  // GET /api/v1/catalog/technical-limits | BE-MISSING (đã bỏ ở 5a81511, đang hỏi trenpt); bản Admin (filter: admin=true, phân trang, id, isActive, version) BE-MISSING | GBR-CM-02, UC-SA-09
  getTechnicalLimits: listOrAdminPage<TechnicalLimitResponse, TechnicalLimitFilter, TechnicalLimitAdminResponse>(TECHNICAL_LIMITS, { admin: true }),
  // POST /api/v1/catalog/technical-limits | BE-MISSING | UC-SA-09
  createTechnicalLimit: (body: SaveTechnicalLimitRequest) => http.post<TechnicalLimitAdminResponse, SaveTechnicalLimitRequest>('/catalog/technical-limits', body),
  // PUT /api/v1/catalog/technical-limits/{id} | BE-MISSING | GBR-CM-02, UC-SA-09 (theo resource)
  updateTechnicalLimit: (id: number, body: SaveTechnicalLimitRequest) => http.put<TechnicalLimitAdminResponse, SaveTechnicalLimitRequest>(`/catalog/technical-limits/${id}`, body),
  // DELETE /api/v1/catalog/technical-limits/{id} | BE-MISSING | GBR-CM-02, UC-SA-09 (theo resource)
  /** Soft delete (UC-SA-09 flow 6.3). */
  deleteTechnicalLimit: (id: number) => http.delete<null>(`/catalog/technical-limits/${id}`),

  // GET /api/v1/catalog/additional-services | LỆCH BE: BE path GET /api/v1/additional-services?lensProductId= (5a81511); BE bỏ mandatoryOverLimit,rules; BE THIẾU FIELD: serviceCode; bản Admin (filter: includeInactive, phân trang, trường quản trị) BE-MISSING | UC-DE-01, UC-SA-10
  getServices: listOrAdminPage<AdditionalServiceResponse, AdditionalServiceFilter, AdditionalServiceAdminResponse>(ADDITIONAL_SERVICES, { includeInactive: true }),
  // POST /api/v1/catalog/additional-services | BE-MISSING | UC-SA-10
  createService: (body: SaveAdditionalServiceRequest) => http.post<AdditionalServiceAdminResponse, SaveAdditionalServiceRequest>('/catalog/additional-services', body),
  // PUT /api/v1/catalog/additional-services/{id} | BE-MISSING | GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource)
  updateService: (id: number, body: SaveAdditionalServiceRequest) => http.put<AdditionalServiceAdminResponse, SaveAdditionalServiceRequest>(`/catalog/additional-services/${id}`, body),
  // DELETE /api/v1/catalog/additional-services/{id} | BE-MISSING | GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource)
  /** Soft delete (UC-SA-10 flow 6.3). */
  deleteService: (id: number) => http.delete<null>(`/catalog/additional-services/${id}`),
}
