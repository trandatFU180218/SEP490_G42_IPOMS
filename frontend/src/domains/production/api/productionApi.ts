import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  BlankSuggestionResponse,
  LabOrderSummaryResponse,
  LabReasonRequest,
  PackingOrderResponse,
  ProcessLogFilter,
  ProcessLogResponse,
  ProductionSetupResponse,
  ProductionRouteResponse,
  ProductionStageResponse,
  ProductionStepResponse,
  ReasonCategoryApiGroup,
  ReasonCategoryResponse,
  SaveProductionRouteRequest,
  SaveProductionSetupRequest,
  SaveProductionStepRequest,
  SystemParameterResponse,
  UpdateSystemParameterRequest,
  WaitingBlankRequest,
} from '@/types/production'

const ORDERS = '/rx-orders'

/** Lab Leader endpoints (FE only, see docs/api-catalog.md). Sample data: services/mock/mockProduction.ts (npm run dev:mock). */
export const productionApi = {
  // GET /api/v1/rx-orders/{orderId}/production-setup | BE-MISSING | UC-LL-01, GBR-CM-02, UC-LL-02
  getSetup: (orderId: number) => http.get<ProductionSetupResponse>(`${ORDERS}/${orderId}/production-setup`),
  // PUT /api/v1/rx-orders/{orderId}/production-setup | BE-MISSING | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource)
  saveSetup: (orderId: number, body: SaveProductionSetupRequest) =>
    http.put<ProductionSetupResponse, SaveProductionSetupRequest>(`${ORDERS}/${orderId}/production-setup`, body),
  // POST /api/v1/rx-orders/{orderId}/release | BE-MISSING | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource)
  release: (orderId: number, body: SaveProductionSetupRequest) =>
    http.post<LabOrderSummaryResponse, SaveProductionSetupRequest>(`${ORDERS}/${orderId}/release`, body),
  // POST /api/v1/rx-orders/{orderId}/waiting-blank | BE-MISSING | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource)
  recordWaitingBlank: (orderId: number, body: WaitingBlankRequest) =>
    http.post<LabOrderSummaryResponse, WaitingBlankRequest>(`${ORDERS}/${orderId}/waiting-blank`, body),
  // POST /api/v1/rx-orders/{orderId}/cannot-produce | BE-MISSING | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource)
  reportCannotProduce: (orderId: number, body: LabReasonRequest) =>
    http.post<LabOrderSummaryResponse, LabReasonRequest>(`${ORDERS}/${orderId}/cannot-produce`, body),
  // POST /api/v1/rx-orders/{orderId}/cancel | BE-MISSING | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource)
  cancel: (orderId: number, body: LabReasonRequest) =>
    http.post<LabOrderSummaryResponse, LabReasonRequest>(`${ORDERS}/${orderId}/cancel`, body),
  // POST /api/v1/rx-orders/{orderId}/restore | BE-MISSING | UC-DE-02, GBR-CM-08, UC-DE-13 (theo resource)
  restore: (orderId: number) => http.post<LabOrderSummaryResponse>(`${ORDERS}/${orderId}/restore`),
  // GET /api/v1/blanks | BE-MISSING | chưa tìm thấy nguồn
  getBlankSuggestions: (lensId: number) =>
    http.get<BlankSuggestionResponse[]>('/blanks', { params: { lensId, coded: true } }),
  // GET /api/v1/catalog/reason-categories | BE-MISSING | GBR-LL-20
  /** Master data reason categories (GBR-LL-20). */
  getReasonCategories: (group: ReasonCategoryApiGroup) => http.get<ReasonCategoryResponse[]>('/catalog/reason-categories', { params: { group } }),
  // GET /api/v1/catalog/production-stages | BE-MISSING | UC-SA-15
  getStages: () => http.get<ProductionStageResponse[]>('/catalog/production-stages'),
  // GET /api/v1/system-parameters/{key} | BE-MISSING | UC-SA-13 (theo resource)
  getSystemParameter: (key: string) => http.get<SystemParameterResponse>(`/system-parameters/${key}`),
  // GET /api/v1/system-parameters | BE-MISSING | UC-SA-13
  /** Every parameter the UI needs (system_parameter, DB V11). TODO(BE-V11): list endpoint to confirm with BE (gap Q16). */
  getSystemParameters: () => http.get<SystemParameterResponse[]>('/system-parameters'),
  // POST /api/v1/rx-orders/{orderId}/ready-to-delivery | BE-MISSING | UC-WK-05
  markReadyToDelivery: (orderId: number) => http.post<PackingOrderResponse>(`${ORDERS}/${orderId}/ready-to-delivery`),
  // GET /api/v1/process-logs | BE-MISSING | file 00 §3, UC-LL-11, GBR-QC-07
  /** Completed stage executions; fastOnly lists those finished in under half the standard time (file 00 §3). */
  getProcessLogs: (filter: ProcessLogFilter) => http.get<PageResponse<ProcessLogResponse>>('/process-logs', { params: filter }),

  // ---- Configuration (UC-SA-15, System Admin + Lab Leader): steps of the 5 fixed stages and route templates.
  // POST /api/v1/production-stages/{stageId}/steps | BE-MISSING | UC-SA-15
  addStep: (stageId: number, body: SaveProductionStepRequest) => http.post<ProductionStepResponse, SaveProductionStepRequest>(`/production-stages/${stageId}/steps`, body),
  // PUT /api/v1/production-steps/{id} | BE-MISSING | chưa tìm thấy nguồn
  updateStep: (id: number, body: SaveProductionStepRequest) => http.put<ProductionStepResponse, SaveProductionStepRequest>(`/production-steps/${id}`, body),
  // POST /api/v1/production-steps/{id}/{activate|deactivate} | BE-MISSING | chưa tìm thấy nguồn
  setStepActive: (id: number, active: boolean, version: number) => http.post<ProductionStepResponse>(`/production-steps/${id}/${active ? 'activate' : 'deactivate'}`, { version }),
  // GET /api/v1/production-routes | BE-MISSING | GBR-SA-07 (theo resource)
  getRoutes: () => http.get<ProductionRouteResponse[]>('/production-routes'),
  // POST /api/v1/production-routes | BE-MISSING | GBR-SA-07
  createRoute: (body: SaveProductionRouteRequest) => http.post<ProductionRouteResponse, SaveProductionRouteRequest>('/production-routes', body),
  // PUT /api/v1/production-routes/{id} | BE-MISSING | chưa tìm thấy nguồn
  updateRoute: (id: number, body: SaveProductionRouteRequest) => http.put<ProductionRouteResponse, SaveProductionRouteRequest>(`/production-routes/${id}`, body),
  // POST /api/v1/production-routes/{id}/{activate|deactivate} | BE-MISSING | chưa tìm thấy nguồn
  setRouteActive: (id: number, active: boolean, version: number) => http.post<ProductionRouteResponse>(`/production-routes/${id}/${active ? 'activate' : 'deactivate'}`, { version }),

  // PUT /api/v1/system-parameters/{key} | BE-MISSING | UC-SA-13
  /** UC-SA-13 (System Admin): value + reason; 409 PARAMETER_AFFECTS_DEALERS asks to confirm the dealers warning. TODO(BE-V11): move to a settings module. */
  updateSystemParameter: (key: string, body: UpdateSystemParameterRequest) => http.put<SystemParameterResponse, UpdateSystemParameterRequest>(`/system-parameters/${key}`, body),
}
