import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import {
  LAB_ORDER_STATUS,
  type BlankSuggestionResponse,
  type LabOrderFilter,
  type LabOrderSummaryResponse,
  type LabReasonRequest,
  type PackingOrderFilter,
  type PackingOrderResponse,
  type ProcessLogFilter,
  type ProcessLogResponse,
  type ProductionSetupResponse,
  type ProductionRouteResponse,
  type ProductionStageResponse,
  type ProductionStepResponse,
  type ReasonCategoryApiGroup,
  type ReasonCategoryResponse,
  type SaveProductionRouteRequest,
  type SaveProductionSetupRequest,
  type SaveProductionStepRequest,
  type SystemParameterResponse,
  type UpdateSystemParameterRequest,
  type WaitingBlankRequest,
} from '@/types/production'

const ORDERS = '/rx-orders'

/** Lab Leader endpoints (FE only, see docs/api-catalog.md). Sample data: services/mock/mockProduction.ts (npm run dev:mock). */
export const productionApi = {
  getLabOrders: ({ statusCodes, ...filter }: LabOrderFilter) =>
    http.get<PageResponse<LabOrderSummaryResponse>>(ORDERS, { params: { ...filter, statusCodes: statusCodes?.join(',') } }),
  getSetup: (orderId: number) => http.get<ProductionSetupResponse>(`${ORDERS}/${orderId}/production-setup`),
  saveSetup: (orderId: number, body: SaveProductionSetupRequest) =>
    http.put<ProductionSetupResponse, SaveProductionSetupRequest>(`${ORDERS}/${orderId}/production-setup`, body),
  release: (orderId: number, body: SaveProductionSetupRequest) =>
    http.post<LabOrderSummaryResponse, SaveProductionSetupRequest>(`${ORDERS}/${orderId}/release`, body),
  recordWaitingBlank: (orderId: number, body: WaitingBlankRequest) =>
    http.post<LabOrderSummaryResponse, WaitingBlankRequest>(`${ORDERS}/${orderId}/waiting-blank`, body),
  reportCannotProduce: (orderId: number, body: LabReasonRequest) =>
    http.post<LabOrderSummaryResponse, LabReasonRequest>(`${ORDERS}/${orderId}/cannot-produce`, body),
  cancel: (orderId: number, body: LabReasonRequest) =>
    http.post<LabOrderSummaryResponse, LabReasonRequest>(`${ORDERS}/${orderId}/cancel`, body),
  restore: (orderId: number) => http.post<LabOrderSummaryResponse>(`${ORDERS}/${orderId}/restore`),
  getBlankSuggestions: (lensId: number) =>
    http.get<BlankSuggestionResponse[]>('/blanks', { params: { lensId, coded: true } }),
  /** Master data reason categories (GBR-LL-20). */
  getReasonCategories: (group: ReasonCategoryApiGroup) => http.get<ReasonCategoryResponse[]>('/catalog/reason-categories', { params: { group } }),
  getStages: () => http.get<ProductionStageResponse[]>('/catalog/production-stages'),
  getSystemParameter: (key: string) => http.get<SystemParameterResponse>(`/system-parameters/${key}`),
  /** Every parameter the UI needs (system_parameter, DB V11). TODO(BE-V11): list endpoint to confirm with BE (gap Q16). */
  getSystemParameters: () => http.get<SystemParameterResponse[]>('/system-parameters'),
  /** Ready to Delivery list: In process orders with JOB progress. */
  getPackingOrders: (filter: PackingOrderFilter) =>
    http.get<PageResponse<PackingOrderResponse>>(ORDERS, { params: { ...filter, statusCodes: LAB_ORDER_STATUS.IN_PROCESS } }),
  markReadyToDelivery: (orderId: number) => http.post<PackingOrderResponse>(`${ORDERS}/${orderId}/ready-to-delivery`),
  /** Completed stage executions; fastOnly lists those finished in under half the standard time (file 00 §3). */
  getProcessLogs: (filter: ProcessLogFilter) => http.get<PageResponse<ProcessLogResponse>>('/process-logs', { params: filter }),

  // ---- Configuration (UC-SA-15, System Admin + Lab Leader): steps of the 5 fixed stages and route templates.
  addStep: (stageId: number, body: SaveProductionStepRequest) => http.post<ProductionStepResponse, SaveProductionStepRequest>(`/production-stages/${stageId}/steps`, body),
  updateStep: (id: number, body: SaveProductionStepRequest) => http.put<ProductionStepResponse, SaveProductionStepRequest>(`/production-steps/${id}`, body),
  setStepActive: (id: number, active: boolean, version: number) => http.post<ProductionStepResponse>(`/production-steps/${id}/${active ? 'activate' : 'deactivate'}`, { version }),
  getRoutes: () => http.get<ProductionRouteResponse[]>('/production-routes'),
  createRoute: (body: SaveProductionRouteRequest) => http.post<ProductionRouteResponse, SaveProductionRouteRequest>('/production-routes', body),
  updateRoute: (id: number, body: SaveProductionRouteRequest) => http.put<ProductionRouteResponse, SaveProductionRouteRequest>(`/production-routes/${id}`, body),
  setRouteActive: (id: number, active: boolean, version: number) => http.post<ProductionRouteResponse>(`/production-routes/${id}/${active ? 'activate' : 'deactivate'}`, { version }),

  /** UC-SA-13 (System Admin): value + reason; 409 PARAMETER_AFFECTS_DEALERS asks to confirm the dealers warning. TODO(BE-V11): move to a settings module. */
  updateSystemParameter: (key: string, body: UpdateSystemParameterRequest) => http.put<SystemParameterResponse, UpdateSystemParameterRequest>(`/system-parameters/${key}`, body),
}
