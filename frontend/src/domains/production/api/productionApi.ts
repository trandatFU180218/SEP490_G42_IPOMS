import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  BlankSuggestionResponse,
  LabOrderFilter,
  LabOrderSummaryResponse,
  LabReasonRequest,
  PackingOrderFilter,
  PackingOrderResponse,
  ProcessLogFilter,
  ProcessLogResponse,
  ProductionStageResponse,
  ProductionStepResponse,
  ReasonCategoryApiGroup,
  ReasonCategoryResponse,
  SaveProductionSetupRequest,
  SaveProductionStepRequest,
  SystemParameterResponse,
  UpdateSystemParameterRequest,
  WaitingBlankRequest,
} from '@/types/production'
import type { BlankFilter } from '@/types/catalog'
import { toCannotProduceRequest, toProductionSetup, type CannotProduceRequestDto, type ProductionSetupDto } from '../mappers/setupMapper'

const ORDERS = '/rx-orders'
/** One function for GET /blanks: the mapped blanks of a lens (array) or a lookup page. */
interface GetBlanks { (lensId: number): Promise<BlankSuggestionResponse[]>; (filter: BlankFilter): Promise<PageResponse<BlankSuggestionResponse>> }

/** Lab Leader endpoints (FE only, see docs/api-catalog.md). Sample data: services/mock/mockProduction.ts (npm run dev:mock). */
export const productionApi = {
  // GET /api/v1/lab-orders | KHỚP BE | UC-LL-01, UC-LL-02, UC-LL-10
  // TODO(CHECK): nối ở develop 4ace2cb (LabOrderController), chưa đối chiếu từng field của LabOrderSummaryResponse.
  getLabOrders: (filter: LabOrderFilter) =>
    http.get<PageResponse<LabOrderSummaryResponse>>('/lab-orders', {
      params: {
        keyword: filter.keyword,
        statusCodes: filter.statusCodes?.join(','),
        onHold: filter.onHold,
        page: filter.page,
        size: filter.size,
        sort: filter.sort,
      },
    }),
  // GET /api/v1/packing-orders | BE THIẾU FIELD: pendingLenses (tròng chưa PASS_2, cổng G5) | UC-WK-05
  getPackingOrders: (filter: PackingOrderFilter) =>
    http.get<PageResponse<PackingOrderResponse>>('/packing-orders', {
      params: {
        keyword: filter.keyword,
        page: filter.page,
        size: filter.size,
      },
    }),
  // GET /api/v1/rx-orders/{orderId}/production-setup | BE THIẾU FIELD: hasArCoat (BE gửi skipArCoat), recall, draft.savedAt/savedBy, contactAddress, photos | UC-LL-01, GBR-CM-02, UC-LL-02, GBR-LL-10
  getSetup: async (orderId: number) => toProductionSetup(await http.get<ProductionSetupDto>(`${ORDERS}/${orderId}/production-setup`)),
  // PUT /api/v1/rx-orders/{orderId}/production-setup | KHỚP BE | UC-LL-01, GBR-LL-10
  saveSetup: async (orderId: number, body: SaveProductionSetupRequest) =>
    toProductionSetup(await http.put<ProductionSetupDto, SaveProductionSetupRequest>(`${ORDERS}/${orderId}/production-setup`, body)),
  // POST /api/v1/rx-orders/{orderId}/release | KHỚP BE (trả RxOrderSummaryResponse; màn chỉ làm mới danh sách) | UC-LL-01, GBR-LL-10
  /** TODO(BE-BUSINESS): BE chưa lưu blankId của từng JOB và không kiểm phôi / base / dia (develop 4ace2cb). */
  release: (orderId: number, body: SaveProductionSetupRequest) =>
    http.post<LabOrderSummaryResponse, SaveProductionSetupRequest>(`${ORDERS}/${orderId}/release`, body),
  // POST /api/v1/rx-orders/{orderId}/waiting-blank | BE THIẾU FIELD: expectedDate (BE chỉ đọc note) | UC-LL-13
  recordWaitingBlank: (orderId: number, body: WaitingBlankRequest) =>
    http.post<LabOrderSummaryResponse, WaitingBlankRequest>(`${ORDERS}/${orderId}/waiting-blank`, body),
  // POST /api/v1/rx-orders/{orderId}/cannot-produce | KHỚP BE (body CannotProduceRequest: reasonCategoryId, explanation) | UC-LL-03, GBR-LL-20
  /** The screen picks a category code; the BE wants its id, read from the same catalog the dialog lists. */
  reportCannotProduce: async (orderId: number, body: LabReasonRequest) => {
    const categories = await http.get<ReasonCategoryResponse[]>('/catalog/reason-categories', { params: { group: 'CANNOT_PRODUCE' } })
    return http.post<unknown, CannotProduceRequestDto>(`${ORDERS}/${orderId}/cannot-produce`, toCannotProduceRequest(body, categories))
  },
  // POST /api/v1/rx-orders/{orderId}/cancel | BE-MISSING | UC-LL-14
  cancel: (orderId: number, body: LabReasonRequest) =>
    http.post<LabOrderSummaryResponse, LabReasonRequest>(`${ORDERS}/${orderId}/cancel`, body),
  // POST /api/v1/rx-orders/{orderId}/restore | BE-MISSING | UC-LL-14
  restore: (orderId: number) => http.post<LabOrderSummaryResponse>(`${ORDERS}/${orderId}/restore`),
  // GET /api/v1/blanks | KHỚP BE (BE THIẾU FIELD: material, brand) | GBR-SA-01, UC-LL-01, UC-DR-09
  /**
   * lensId: the blanks the current conversion table maps to that lens, coded only (Lab Leader suggestions, GBR-SA-01; also the
   * "mapped blanks" of the lookup). BlankFilter: one page of the current version's coded blanks (lookup UC-DR-09, GBR-DR-12).
   */
  getBlanks: ((query: number | BlankFilter) => typeof query === 'number'
    ? http.get<BlankSuggestionResponse[]>('/blanks', { params: { lensId: query, coded: true } })
    : http.get<PageResponse<BlankSuggestionResponse>>('/blanks', { params: { ...query, coded: true } })) as GetBlanks,
  // GET /api/v1/catalog/reason-categories | KHỚP BE (BE bỏ qua group) | GBR-LL-20
  /** Master data reason categories (GBR-LL-20). */
  getReasonCategories: (group: ReasonCategoryApiGroup) => http.get<ReasonCategoryResponse[]>('/catalog/reason-categories', { params: { group } }),
  // GET /api/v1/catalog/production-stages | KHỚP BE | UC-SA-15
  getStages: () => http.get<ProductionStageResponse[]>('/catalog/production-stages'),
  // GET /api/v1/system-parameters/{key} | KHỚP BE | UC-SA-13 (theo resource)
  getSystemParameter: (key: string) => http.get<SystemParameterResponse>(`/system-parameters/${key}`),
  // GET /api/v1/system-parameters | KHỚP BE | UC-SA-13
  /** Every parameter the UI needs (system_parameter, DB V11). TODO(BE-V11): list endpoint to confirm with BE (gap Q16). */
  getSystemParameters: () => http.get<SystemParameterResponse[]>('/system-parameters'),
  // POST /api/v1/rx-orders/{orderId}/ready-to-delivery | KHỚP BE (trả RxOrderSummaryResponse) | UC-WK-05
  /** TODO(BE-BUSINESS): BE kiểm JOB COMPLETED thay vì tròng PASS_2 (G5) và không chuyển tròng sang READY_TO_DELIVERY. */
  markReadyToDelivery: (orderId: number) => http.post<PackingOrderResponse>(`${ORDERS}/${orderId}/ready-to-delivery`),
  // GET /api/v1/process-logs | KHỚP BE (chưa đối chiếu status / stopReason / isRework) | file 00 §3, UC-LL-11, GBR-QC-07
  /** Completed stage executions; fastOnly lists those finished in under half the standard time (file 00 §3). */
  getProcessLogs: (filter: ProcessLogFilter) => http.get<PageResponse<ProcessLogResponse>>('/process-logs', { params: filter }),

  // ---- Configuration (UC-SA-15, System Admin + Lab Leader): steps of the 8 fixed stages (stages of an order: rx_order_stage, set in production-setup).
  // POST /api/v1/production-stages/{stageId}/steps | BE-MISSING | UC-SA-15
  addStep: (stageId: number, body: SaveProductionStepRequest) => http.post<ProductionStepResponse, SaveProductionStepRequest>(`/production-stages/${stageId}/steps`, body),
  // PUT /api/v1/production-steps/{id} | KHỚP BE (BE chỉ đọc name, stdMinutes) | UC-SA-15, GBR-SA-07
  /** TODO(BE-BUSINESS) (develop 634b9c8): seq and version are ignored (no reorder, no 409 OPTIMISTIC_LOCK), no role check. */
  updateStep: (id: number, body: SaveProductionStepRequest) => http.put<ProductionStepResponse, SaveProductionStepRequest>(`/production-steps/${id}`, body),
  // POST /api/v1/production-steps/{id}/{activate|deactivate} | KHỚP BE (BE bỏ qua body) | UC-SA-15, GBR-SA-07
  /** TODO(BE-BUSINESS) (develop 634b9c8): version is ignored (no 409), no role check, no rule on the last active step. */
  setStepActive: (id: number, active: boolean, version: number) => http.post<ProductionStepResponse>(`/production-steps/${id}/${active ? 'activate' : 'deactivate'}`, { version }),

  // PUT /api/v1/system-parameters/{key} | KHỚP BE (BE chỉ đọc value; THIẾU FIELD updatedBy, updatedAt) | UC-SA-13
  /** UC-SA-13 (System Admin): value + reason; 409 PARAMETER_AFFECTS_DEALERS asks to confirm the dealers warning. TODO(BE-V11): move to a settings module. */
  /**
   * TODO(BE-BUSINESS) (develop 634b9c8): no min / max / type check, reason not saved, version ignored (no 409), no
   * PARAMETER_AFFECTS_DEALERS, no role check; an unknown key is created instead of 404.
   */
  updateSystemParameter: (key: string, body: UpdateSystemParameterRequest) => http.put<SystemParameterResponse, UpdateSystemParameterRequest>(`/system-parameters/${key}`, body),
}
