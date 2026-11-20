import { http } from '@/services/apiClient'
import { isMockedDomain } from '@/constants/config'
import type { AdditionalServiceResponse, LensProductResponse, PageResponse, TechnicalLimitResponse } from '@/types/api'
import type {
  AdditionalServiceAdminResponse, AdditionalServiceFilter, BlankImportDetail, CatalogAttributes, CatalogImportResult, CatalogImportType, CatalogImportVersion,
  LensProductAdminResponse, LensProductFilter, PriceListDetail, PriceListFilter, PriceListResponse, SaveAdditionalServiceRequest, SaveLensProductRequest,
  SavePriceListRequest, SaveTechnicalLimitRequest, TechnicalLimitAdminResponse, TechnicalLimitFilter,
} from '@/types/catalog'

/**
 * Catalog (docs/api-catalog.md § catalog). One function per endpoint: called without a filter it is the list of the order
 * form; with a filter it is the System Admin variant (paging, inactive rows, admin fields: BE-MISSING, UC-SA-09…11).
 * develop 5a81511 (15/11): the order form lists are /lens-products and /additional-services (LensProductController,
 * AdditionalServiceController, wired 16/11); the Admin variants keep the /catalog/... paths (BE-MISSING); BE removed
 * /catalog/technical-limits (the FE keeps it, BE-MISSING, question to trenpt). The order form (domains/order) calls these too.
 */
const multipart = { headers: { 'Content-Type': 'multipart/form-data' } }
function importForm(file: File) {
  const form = new FormData()
  form.append('files', file)
  return form
}
const IMPORT_PATH: Record<CatalogImportType, string> = { LENS: '/catalog/lens-imports', BLANK: '/catalog/blank-imports' }
type LensImportHistoryDto = Omit<CatalogImportVersion, 'isCurrent' | 'importedBy' | 'importType'> & {
  current: boolean
  importedByUsername: string
}
type LensImportValidationDto = {
  rowCount: number
  createCount: number
  updateCount: number
  hiddenCount: number
  valid: boolean
  errors: { row: number; column: string; value: string; message: string }[]
}
/** BE LensProductController / AdditionalServiceController (develop 5a81511). */
const LENS_PRODUCTS = '/lens-products'
const ADDITIONAL_SERVICES = '/additional-services'
/** Admin variants: FE paths kept, BE-MISSING (decision 16/11). */
const LENS_PRODUCTS_ADMIN = '/catalog/lens-products'
const ADDITIONAL_SERVICES_ADMIN = '/catalog/additional-services'
const TECHNICAL_LIMITS = '/catalog/technical-limits'

/** Order form list (backend) without a filter, Admin page with one. */
interface ListOrAdminPage<Row, Filter, AdminRow> { (): Promise<Row[]>; (filter: Filter): Promise<PageResponse<AdminRow>> }
function listOrAdminPage<Row, Filter extends object, AdminRow>(path: string, adminFlag: Record<string, true>): ListOrAdminPage<Row, Filter, AdminRow> {
  return ((filter?: Filter) => filter ? http.get<PageResponse<AdminRow>>(path, { params: { ...filter, ...adminFlag } }) : http.get<Row[]>(path)) as ListOrAdminPage<Row, Filter, AdminRow>
}

export const catalogApi = {
  // GET /api/v1/catalog/attributes | BE-MISSING | bảng lookup DB V11 (brand, lens_type, lens_design, refractive_index, coating…), UC-DR-09
  getAttributes: () => http.get<CatalogAttributes>('/catalog/attributes'),

  // GET /api/v1/lens-products | BE THIẾU FIELD: lwCode | UC-DE-01, GBR-CM-14
  /** ACTIVE lenses of the order form, whole list, cached and filtered on the client (LensProductController#getLensProducts). */
  getLensProducts: () => http.get<LensProductResponse[]>(LENS_PRODUCTS),
  // GET /api/v1/catalog/lens-products | BE-MISSING | UC-SA-11, UC-DR-09
  /**
   * Paged variant with filters. System Admin (UC-SA-11) sends includeUnavailable=true: hidden / inactive rows and admin fields.
   * Lookup (UC-DR-09, internal roles) sends the lookup filters without it: ACTIVE lenses, including "Not for sale" (no blank)
   * and "No price" ones, with availability / unavailableReasons for the tags.
   */
  getLensProductsAdmin: (filter: LensProductFilter) => http.get<PageResponse<LensProductAdminResponse>>(LENS_PRODUCTS_ADMIN, { params: filter }),
  // POST /api/v1/catalog/lens-products | BE-MISSING | UC-SA-11
  createLensProduct: (body: SaveLensProductRequest) => http.post<LensProductAdminResponse, SaveLensProductRequest>(LENS_PRODUCTS_ADMIN, body),
  // PUT /api/v1/catalog/lens-products/{id} | BE-MISSING | UC-SA-11
  updateLensProduct: (id: number, body: SaveLensProductRequest) => http.put<LensProductAdminResponse, SaveLensProductRequest>(`${LENS_PRODUCTS_ADMIN}/${id}`, body),

  // GET /api/v1/lens-products/imports, /api/v1/catalog/blank-imports | KHỚP BE | UC-SA-12, UC-SA-14
  getImports: async (type: CatalogImportType): Promise<CatalogImportVersion[]> => {
    if (type === 'BLANK' || isMockedDomain('catalog')) return http.get<CatalogImportVersion[]>(IMPORT_PATH[type])
    const rows = await http.get<LensImportHistoryDto[]>('/lens-products/imports')
    return rows.map(row => ({ ...row, isCurrent: row.current, importedBy: row.importedByUsername, importType: 'LENS' }))
  },
  // GET /api/v1/catalog/blank-imports/{id} | KHỚP BE | UC-SA-14
  getBlankImport: (id: number) => http.get<BlankImportDetail>(`/catalog/blank-imports/${id}`),
  // POST /api/v1/lens-products/import[/validate], /api/v1/catalog/blank-imports | KHỚP BE | UC-SA-12, UC-SA-14
  importFile: async (type: CatalogImportType, file: File, dryRun: boolean, reason?: string): Promise<CatalogImportResult> => {
    if (type === 'BLANK' || isMockedDomain('catalog')) {
      return http.post<CatalogImportResult, FormData>(IMPORT_PATH[type], importForm(file), { ...multipart, params: { dryRun } })
    }
    const form = new FormData()
    form.append('file', file)
    const base = { dryRun, fileName: file.name, lensesWithoutBlank: [] }
    if (dryRun) {
      const result = await http.post<LensImportValidationDto, FormData>('/lens-products/import/validate', form, multipart)
      return { ...base, added: result.createCount, changed: result.updateCount, removed: result.hiddenCount,
        rejected: new Set(result.errors.map(error => error.row)).size, version: null,
        rows: result.errors.map(error => ({ sheet: 'Products', row: error.row, code: error.value,
          name: error.column, action: 'UNCHANGED', errors: [error.message] })) }
    }
    form.append('reason', reason?.trim() ?? '')
    const result = await http.post<{ importId: number; fileName: string; rowCount: number; rowsChanged: number },
      FormData>('/lens-products/import', form, multipart)
    const version = (await catalogApi.getImports('LENS')).find(row => row.id === result.importId) ?? null
    return { ...base, fileName: result.fileName, rows: [], added: 0, changed: result.rowsChanged,
      removed: 0, rejected: 0, version }
  },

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

  // GET /api/v1/additional-services | BE THIẾU FIELD: serviceCode | UC-DE-01, GBR-CM-08
  /**
   * ACTIVE services (AdditionalServiceController#getAdditionalServices). With lensProductId (one lens line): only the services
   * that fit that lens (service_rule lens type + minimum index), without the mandatory over-limit service; 404 when the lens is
   * not ACTIVE. Without it: every ACTIVE service.
   */
  getServices: (lensProductId?: number) =>
    http.get<AdditionalServiceResponse[]>(ADDITIONAL_SERVICES, lensProductId != null ? { params: { lensProductId } } : undefined),
  // GET /api/v1/catalog/additional-services | BE-MISSING | UC-SA-10
  getServicesAdmin: (filter: AdditionalServiceFilter) =>
    http.get<PageResponse<AdditionalServiceAdminResponse>>(ADDITIONAL_SERVICES_ADMIN, { params: { includeInactive: true, ...filter } }),
  // POST /api/v1/catalog/additional-services | BE-MISSING | UC-SA-10
  createService: (body: SaveAdditionalServiceRequest) => http.post<AdditionalServiceAdminResponse, SaveAdditionalServiceRequest>(ADDITIONAL_SERVICES_ADMIN, body),
  // PUT /api/v1/catalog/additional-services/{id} | BE-MISSING | GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource)
  updateService: (id: number, body: SaveAdditionalServiceRequest) => http.put<AdditionalServiceAdminResponse, SaveAdditionalServiceRequest>(`${ADDITIONAL_SERVICES_ADMIN}/${id}`, body),
  // DELETE /api/v1/catalog/additional-services/{id} | BE-MISSING | GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource)
  /** Soft delete (UC-SA-10 flow 6.3). */
  deleteService: (id: number) => http.delete<null>(`${ADDITIONAL_SERVICES_ADMIN}/${id}`),
}
