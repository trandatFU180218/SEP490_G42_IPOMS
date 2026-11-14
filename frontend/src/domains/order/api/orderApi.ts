import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { CreateRecallRequest, RecallRequestResponse, OrderFilter, RxOrderResponse, RxOrderSummaryResponse, SaveRxOrderRequest, SubmitRxOrderRequest } from '@/types/order'

const BASE = '/rx-orders'

/** RX orders (docs/api-catalog.md § order). The server sets every status; the FE only calls the action endpoints. */
export const orderApi = {
  // GET /api/v1/rx-orders | BE-MISSING | file 00 §2, UC-LL-10, file 00 §6
  getOrders: (filter: OrderFilter) => http.get<PageResponse<RxOrderSummaryResponse>>(BASE, { params: filter }),
  // GET /api/v1/rx-orders/{id} | BE-MISSING | UC-DE-02, GBR-CM-08, UC-DE-13
  getOrder: (id: number) => http.get<RxOrderResponse>(`${BASE}/${id}`),
  // POST /api/v1/rx-orders | BE-MISSING | UC-DE-01, GBR-CM-15, GBR-CM-16
  /** Save a new draft (no order code yet, GBR-CM-18). */
  createDraft: (body: SaveRxOrderRequest) => http.post<RxOrderResponse>(BASE, body),
  // PUT /api/v1/rx-orders/{id} | BE-MISSING | UC-DE-13, GBR-DE-12
  /** Replace the whole content of a draft; only its creator. */
  updateDraft: (id: number, body: SaveRxOrderRequest) => http.put<RxOrderResponse>(`${BASE}/${id}`, body),
  // POST /api/v1/rx-orders/{id}/submit | BE-MISSING | file 00 §6, GBR-CM-20
  /** Submit: full validation, price snapshot, credit check, order code; always PENDING (with hold flags if needed). */
  submit: (id: number, body: SubmitRxOrderRequest) => http.post<RxOrderResponse>(`${BASE}/${id}/submit`, body),
  // POST /api/v1/rx-orders/{id}/resubmit | BE-MISSING | UC-DE-13, GBR-CM-23, GBR-DE-12, GBR-CM-13
  /** UC-DE-13: save the corrected returned order and resubmit it (same code, new price snapshot, PENDING or held). */
  resubmit: (id: number, body: SaveRxOrderRequest & SubmitRxOrderRequest) => http.post<RxOrderResponse>(`${BASE}/${id}/resubmit`, body),
  // POST /api/v1/rx-orders/{id}/recall-requests | BE-MISSING | UC-DE-03, GBR-DE-01, GBR-DE-02, UC-CS-02
  /** Request Order Change (file 00 §2): the proposal and the reason; the order itself is unchanged until CS decides. */
  requestRecall: (id: number, body: CreateRecallRequest) => http.post<RecallRequestResponse, CreateRecallRequest>(`${BASE}/${id}/recall-requests`, body),
}
