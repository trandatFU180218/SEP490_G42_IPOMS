import { http } from '@/services/apiClient'
import { isMockedDomain } from '@/constants/config'
import type { AdditionalServiceResponse, LensProductResponse, PageResponse, TechnicalLimitResponse } from '@/types/api'
import type {
  AdditionalServiceAdminResponse, AdditionalServiceFilter, BlankImportDetail, CatalogAttributes, CatalogImportResult, CatalogImportType, CatalogImportVersion,
  LensProductAdminResponse, LensProductFilter, PriceListDetail, PriceListFilter, PriceListResponse, SaveAdditionalServiceRequest, SaveLensProductRequest,
  SavePriceListRequest, SaveTechnicalLimitRequest, TechnicalLimitAdminResponse, TechnicalLimitFilter,
} from '@/types/catalog'
import {
  CATALOG_REASON, toAttributes, toLensProductAdmin, toLensProductQuery, toOrderFormLimits, toPriceList, toPriceListDetail, toSaveLensProductBody,
  toSaveServiceBody, toSaveTechnicalLimitBody, toServiceAdmin, toServicePage, toTechnicalLimitAdmin, toTechnicalLimitPage,
  type AdditionalServiceDto, type LensProductDto, type PriceListDto, type TechnicalLimitDto,
} from '../mappers/catalogAdminMapper'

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
/** Admin variants (develop 3abe8a3): same BE controllers; the mock keeps the /catalog/... paths. */
const LENS_PRODUCTS_ADMIN = '/catalog/lens-products'
const ADDITIONAL_SERVICES_ADMIN = '/catalog/additional-services'
const TECHNICAL_LIMITS = '/catalog/technical-limits'
const mocked = () => isMockedDomain('catalog')
/** Every service, inactive ones too (Admin list, attributes, flags the Admin form does not show). */
const allServices = () => http.get<AdditionalServiceDto[]>(ADDITIONAL_SERVICES_ADMIN, { params: { includeInactive: true } })
const allLimits = () => http.get<TechnicalLimitDto[]>(TECHNICAL_LIMITS)

/** Order form list (backend) without a filter, Admin page with one. */
interface ListOrAdminPage<Row, Filter, AdminRow> { (): Promise<Row[]>; (filter: Filter): Promise<PageResponse<AdminRow>> }
/** Technical limits: the order form reads the active ones; the Admin page filters / pages the whole list here. */
const getTechnicalLimits = ((filter?: TechnicalLimitFilter) => {
  if (mocked()) {
    return filter ? http.get<PageResponse<TechnicalLimitAdminResponse>>(TECHNICAL_LIMITS, { params: { ...filter, admin: true } }) : http.get<TechnicalLimitResponse[]>(TECHNICAL_LIMITS)
  }
  return allLimits().then(rows => filter ? toTechnicalLimitPage(rows, filter) : toOrderFormLimits(rows))
}) as ListOrAdminPage<TechnicalLimitResponse, TechnicalLimitFilter, TechnicalLimitAdminResponse>

/** Same answer shape in the mock and the BE mapper. */
const priceListDetail = (dto: PriceListDto): PriceListDetail => mocked() ? dto as unknown as PriceListDetail : toPriceListDetail(dto)

export const catalogApi = {
  // GET /api/v1/catalog/attributes | BE-MISSING (FE ghép từ GET /lens-products?page=, /technical-limits, /additional-services: chỉ có giá trị đang dùng) | bảng lookup DB V11 (brand, lens_type, lens_design, refractive_index, coating…), UC-DR-09
  getAttributes: async (): Promise<CatalogAttributes> => {
    if (mocked()) return http.get<CatalogAttributes>('/catalog/attributes')
    const [lenses, limits, services] = await Promise.all([
      http.get<PageResponse<LensProductDto>>(LENS_PRODUCTS, { params: { page: 0, size: 1000, includeUnavailable: true } }).then(page => page.content),
      allLimits().catch((): TechnicalLimitDto[] => []),
      allServices().catch((): AdditionalServiceDto[] => []),
    ])
    return toAttributes(lenses, limits, services)
  },

  // GET /api/v1/lens-products | BE THIẾU FIELD: lwCode | UC-DE-01, GBR-CM-14
  /** ACTIVE lenses of the order form, whole list, cached and filtered on the client (LensProductController#getLensProducts). */
  getLensProducts: () => http.get<LensProductResponse[]>(LENS_PRODUCTS),
  // GET /api/v1/lens-products?page= | KHỚP BE (lensDesignId / lensMaterialId / lensColorId → designId / materialId / colorId; BE THIẾU FIELD: giá trị chiết suất) | UC-SA-11, UC-DR-09
  /**
   * Paged variant with filters. System Admin (UC-SA-11) sends includeUnavailable=true: hidden / inactive rows and admin fields.
   * Lookup (UC-DR-09, internal roles) sends the lookup filters without it: ACTIVE lenses, including "Not for sale" (no blank)
   * and "No price" ones, with availability / unavailableReasons for the tags.
   */
  getLensProductsAdmin: async (filter: LensProductFilter): Promise<PageResponse<LensProductAdminResponse>> => {
    if (mocked()) return http.get<PageResponse<LensProductAdminResponse>>(LENS_PRODUCTS_ADMIN, { params: filter })
    const page = await http.get<PageResponse<LensProductDto>>(LENS_PRODUCTS, { params: toLensProductQuery(filter) })
    return { ...page, content: page.content.map(toLensProductAdmin) }
  },
  // POST /api/v1/lens-products | KHỚP BE (reason cố định, TODO(CHECK)) | UC-SA-11
  createLensProduct: async (body: SaveLensProductRequest): Promise<LensProductAdminResponse> => mocked()
    ? http.post<LensProductAdminResponse, SaveLensProductRequest>(LENS_PRODUCTS_ADMIN, body)
    : toLensProductAdmin(await http.post<LensProductDto>(LENS_PRODUCTS, toSaveLensProductBody(body))),
  // PUT /api/v1/lens-products/{id} | KHỚP BE (reason cố định, TODO(CHECK)) | UC-SA-11
  updateLensProduct: async (id: number, body: SaveLensProductRequest): Promise<LensProductAdminResponse> => mocked()
    ? http.put<LensProductAdminResponse, SaveLensProductRequest>(`${LENS_PRODUCTS_ADMIN}/${id}`, body)
    : toLensProductAdmin(await http.put<LensProductDto>(`${LENS_PRODUCTS}/${id}`, toSaveLensProductBody(body))),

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

  // GET /api/v1/price-lists | KHỚP BE (BE THIẾU FIELD: tên người tạo, createdBy chỉ là id) | UC-SA-07
  getPriceLists: async (filter: PriceListFilter): Promise<PageResponse<PriceListResponse>> => {
    const page = await http.get<PageResponse<PriceListDto>>('/price-lists', { params: filter })
    return mocked() ? page as unknown as PageResponse<PriceListResponse> : { ...page, content: page.content.map(toPriceList) }
  },
  // GET /api/v1/price-lists/{id} | KHỚP BE | UC-SA-08 (theo resource)
  getPriceList: async (id: number) => priceListDetail(await http.get<PriceListDto>(`/price-lists/${id}`)),
  // POST /api/v1/price-lists | KHỚP BE | UC-SA-07, UC-SA-08 (theo resource)
  createPriceList: async (body: SavePriceListRequest) => priceListDetail(await http.post<PriceListDto, SavePriceListRequest>('/price-lists', body)),
  // PUT /api/v1/price-lists/{id} | KHỚP BE | UC-SA-08 (theo resource)
  updatePriceList: async (id: number, body: SavePriceListRequest) => priceListDetail(await http.put<PriceListDto, SavePriceListRequest>(`/price-lists/${id}`, body)),
  // POST /api/v1/price-lists/{id}/publish | KHỚP BE | UC-SA-08
  /** UC-SA-08: Draft only; the server checks the date, completeness and conflicts. */
  publishPriceList: async (id: number, version: number) => priceListDetail(await http.post<PriceListDto>(`/price-lists/${id}/publish`, { version })),

  // GET /api/v1/catalog/technical-limits | KHỚP BE (BE trả cả dòng ngừng, không phân trang: form RX lấy dòng active, Admin lọc / chia trang ở mapper) | GBR-CM-02, UC-SA-09, UC-DE-01
  getTechnicalLimits,
  // POST /api/v1/catalog/technical-limits | KHỚP BE (reason cố định, TODO(CHECK)) | UC-SA-09
  createTechnicalLimit: async (body: SaveTechnicalLimitRequest): Promise<TechnicalLimitAdminResponse> => mocked()
    ? http.post<TechnicalLimitAdminResponse, SaveTechnicalLimitRequest>(TECHNICAL_LIMITS, body)
    : toTechnicalLimitAdmin(await http.post<TechnicalLimitDto>(TECHNICAL_LIMITS, toSaveTechnicalLimitBody(body))),
  // PUT /api/v1/catalog/technical-limits/{id} | KHỚP BE (reason cố định, TODO(CHECK)) | GBR-CM-02, UC-SA-09 (theo resource)
  updateTechnicalLimit: async (id: number, body: SaveTechnicalLimitRequest): Promise<TechnicalLimitAdminResponse> => mocked()
    ? http.put<TechnicalLimitAdminResponse, SaveTechnicalLimitRequest>(`${TECHNICAL_LIMITS}/${id}`, body)
    : toTechnicalLimitAdmin(await http.put<TechnicalLimitDto>(`${TECHNICAL_LIMITS}/${id}`, toSaveTechnicalLimitBody(body))),
  // DELETE /api/v1/catalog/technical-limits/{id}?version=&reason= | KHỚP BE (version đọc lại từ danh sách, reason cố định, TODO(CHECK)) | GBR-CM-02, UC-SA-09 (theo resource)
  /** Soft delete (UC-SA-09 flow 6.3). */
  deleteTechnicalLimit: async (id: number) => {
    if (mocked()) return http.delete<null>(`${TECHNICAL_LIMITS}/${id}`)
    const row = (await allLimits()).find(limit => limit.id === id)
    return http.delete<null>(`${TECHNICAL_LIMITS}/${id}`, { params: { version: row?.version, reason: CATALOG_REASON.deleteLimit } })
  },

  // GET /api/v1/additional-services | BE THIẾU FIELD: serviceCode | UC-DE-01, GBR-CM-08
  /**
   * ACTIVE services (AdditionalServiceController#getAdditionalServices). With lensProductId (one lens line): only the services
   * that fit that lens (service_rule lens type + minimum index), without the mandatory over-limit service; 404 when the lens is
   * not ACTIVE. Without it: every ACTIVE service.
   */
  getServices: (lensProductId?: number) =>
    http.get<AdditionalServiceResponse[]>(ADDITIONAL_SERVICES, lensProductId != null ? { params: { lensProductId } } : undefined),
  // GET /api/v1/catalog/additional-services | KHỚP BE (includeInactive=true, cả danh sách: lọc / chia trang ở mapper; BE THIẾU FIELD: rules) | UC-SA-10
  getServicesAdmin: async (filter: AdditionalServiceFilter): Promise<PageResponse<AdditionalServiceAdminResponse>> => mocked()
    ? http.get<PageResponse<AdditionalServiceAdminResponse>>(ADDITIONAL_SERVICES_ADMIN, { params: { includeInactive: true, ...filter } })
    : toServicePage(await allServices(), filter),
  // POST /api/v1/catalog/additional-services | KHỚP BE (reason cố định, TODO(CHECK); BE không lưu rules) | UC-SA-10
  createService: async (body: SaveAdditionalServiceRequest): Promise<AdditionalServiceAdminResponse> => mocked()
    ? http.post<AdditionalServiceAdminResponse, SaveAdditionalServiceRequest>(ADDITIONAL_SERVICES_ADMIN, body)
    : toServiceAdmin(await http.post<AdditionalServiceDto>(ADDITIONAL_SERVICES_ADMIN, toSaveServiceBody(body, null))),
  // PUT /api/v1/catalog/additional-services/{id} | KHỚP BE (giữ mirrorCoating / mandatoryOverLimit đang lưu; INACTIVE gọi DELETE; BE không có kích hoạt lại) | GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource)
  updateService: async (id: number, body: SaveAdditionalServiceRequest): Promise<AdditionalServiceAdminResponse> => {
    if (mocked()) return http.put<AdditionalServiceAdminResponse, SaveAdditionalServiceRequest>(`${ADDITIONAL_SERVICES_ADMIN}/${id}`, body)
    const current = (await allServices()).find(row => row.id === id) ?? null
    const saved = await http.put<AdditionalServiceDto>(`${ADDITIONAL_SERVICES_ADMIN}/${id}`, toSaveServiceBody(body, current))
    if (body.status !== 'INACTIVE' || saved.status !== 'ACTIVE') return toServiceAdmin(saved)
    await http.delete<null>(`${ADDITIONAL_SERVICES_ADMIN}/${id}`, { params: { version: saved.version, reason: CATALOG_REASON.deleteService } })
    return toServiceAdmin((await allServices()).find(row => row.id === id) ?? saved)
  },
  // DELETE /api/v1/catalog/additional-services/{id}?version=&reason= | KHỚP BE (version đọc lại từ danh sách, reason cố định, TODO(CHECK)) | GBR-CM-08, GBR-CM-02, UC-SA-10 (theo resource)
  /** Soft delete (UC-SA-10 flow 6.3). */
  deleteService: async (id: number) => {
    if (mocked()) return http.delete<null>(`${ADDITIONAL_SERVICES_ADMIN}/${id}`)
    const row = (await allServices()).find(service => service.id === id)
    return http.delete<null>(`${ADDITIONAL_SERVICES_ADMIN}/${id}`, { params: { version: row?.version, reason: CATALOG_REASON.deleteService } })
  },
}
