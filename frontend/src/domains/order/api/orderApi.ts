import { apiClient, http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  CreateRecallRequest, OrderFilter, RecallDecisionRequest, RecallRequestResponse, RejectOrderRequest, RxOrderResponse, RxOrderSummaryResponse,
  SaveRxOrderRequest, SubmitRxOrderRequest,
} from '@/types/order'

const BASE = '/rx-orders'

/** File name of a download from Content-Disposition; the fallback when the header is missing. */
function fileNameOf(disposition: unknown, fallback: string) {
  const match = /filename\*?="?([^";]+)"?/i.exec(String(disposition ?? ''))
  return match ? decodeURIComponent(match[1]) : fallback
}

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

  // ---- CS actions (UC-CS-01, 02, 12, 13): 409 ORDER_STATE_CHANGED when the order moved meanwhile (MSG-CS-04).
  // POST /api/v1/rx-orders/{id}/receive | BE-MISSING | UC-CS-01, GBR-CM-20
  /** UC-CS-01 Received: Pending, no hold flag, no recall waiting (409 RECALL_PENDING, MSG-CS-05). */
  receive: (id: number) => http.post<RxOrderResponse>(`${BASE}/${id}/receive`),
  // POST /api/v1/rx-orders/{id}/return | BE-MISSING | UC-CS-01 5.1, UC-DE-13
  /** UC-CS-01 Return for Clarification: reason required (≤ 255). */
  returnOrder: (id: number, reason: string) => http.post<RxOrderResponse>(`${BASE}/${id}/return`, { reason }),
  // POST /api/v1/rx-orders/{id}/reject | BE-MISSING | UC-CS-12
  /** UC-CS-12: Received + Cannot produce (note only) or Waiting blank (reason required). */
  reject: (id: number, body: RejectOrderRequest) => http.post<RxOrderResponse>(`${BASE}/${id}/reject`, body),
  // POST /api/v1/rx-orders/{id}/recall-requests/{requestId}/approve | BE-MISSING | UC-CS-02, GBR-DE-03
  /** UC-CS-02 Approve recall: the order becomes Returned for Clarification (RECALL_ACCEPTED); only before production (GBR-DE-01). */
  approveRecall: (id: number, requestId: number) => http.post<RecallRequestResponse>(`${BASE}/${id}/recall-requests/${requestId}/approve`),
  // POST /api/v1/rx-orders/{id}/recall-requests/{requestId}/decline | BE-MISSING | UC-CS-02 5.1
  /** UC-CS-02 Decline recall: reason required (≤ 255, decision_note); the order continues from its status. */
  declineRecall: (id: number, requestId: number, body: RecallDecisionRequest) =>
    http.post<RecallRequestResponse, RecallDecisionRequest>(`${BASE}/${id}/recall-requests/${requestId}/decline`, body),
  // GET /api/v1/rx-orders/export | BE-MISSING | UC-CS-13, GBR-CS-04
  /** UC-CS-13: every order matching the filter (≤ 10,000 rows); a file, not the JSON envelope. */
  exportOrders: async (filter: Omit<OrderFilter, 'page' | 'size'>) => {
    const response = await apiClient.get<Blob>(`${BASE}/export`, { params: filter, responseType: 'blob' })
    return { blob: response.data, fileName: fileNameOf(response.headers['content-disposition'], 'IPOMS_Orders.xlsx') }
  },
}
