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
  type ProductionStageResponse,
  type ReasonCategoryApiGroup,
  type ReasonCategoryResponse,
  type SaveProductionSetupRequest,
  type SystemParameterResponse,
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
}
