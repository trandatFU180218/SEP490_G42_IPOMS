import { apiClient, http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  ChangeDecisionRequest, OrderChangeRequest, OrderChangeRequestResponse, OrderFilter, RejectOrderRequest, RxOrderResponse, RxOrderSummaryResponse,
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
  getOrders: (filter: OrderFilter) => http.get<PageResponse<RxOrderSummaryResponse>>(BASE, { params: filter }),
  getOrder: (id: number) => http.get<RxOrderResponse>(`${BASE}/${id}`),
  /** Save a new draft (no order code yet, GBR-CM-18). */
  createDraft: (body: SaveRxOrderRequest) => http.post<RxOrderResponse>(BASE, body),
  /** Replace the whole content of a draft; only its creator. */
  updateDraft: (id: number, body: SaveRxOrderRequest) => http.put<RxOrderResponse>(`${BASE}/${id}`, body),
  /** Submit: full validation, price snapshot, credit check, order code; always PENDING (with hold flags if needed). */
  submit: (id: number, body: SubmitRxOrderRequest) => http.post<RxOrderResponse>(`${BASE}/${id}/submit`, body),
  /** UC-DE-13: save the corrected returned order and resubmit it (same code, new price snapshot, PENDING or held). */
  resubmit: (id: number, body: SaveRxOrderRequest & SubmitRxOrderRequest) => http.post<RxOrderResponse>(`${BASE}/${id}/resubmit`, body),
  /** Request Order Change (file 00 §2): the proposal and the reason; the order itself is unchanged until CS decides. */
  requestChange: (id: number, body: OrderChangeRequest) => http.post<OrderChangeRequestResponse>(`${BASE}/${id}/change-requests`, body),

  // ---- CS actions (UC-CS-01, 02, 12, 13): 409 ORDER_STATE_CHANGED when the order moved meanwhile (MSG-CS-04).
  /** UC-CS-01 Received: Pending, no hold flag, no change request waiting (409 ORDER_CHANGE_PENDING, MSG-CS-05). */
  receive: (id: number) => http.post<RxOrderResponse>(`${BASE}/${id}/receive`),
  /** UC-CS-01 Return for Clarification: reason required (≤ 255). */
  returnOrder: (id: number, reason: string) => http.post<RxOrderResponse>(`${BASE}/${id}/return`, { reason }),
  /** UC-CS-12: Received + Cannot produce (note only) or Waiting blank (reason required). */
  reject: (id: number, body: RejectOrderRequest) => http.post<RxOrderResponse>(`${BASE}/${id}/reject`, body),
  /** Review Order Change Request (replaces UC-CS-02): accept applies the proposal; reject needs a reason. */
  acceptChange: (id: number, requestId: number) => http.post<OrderChangeRequestResponse>(`${BASE}/${id}/change-requests/${requestId}/accept`),
  rejectChange: (id: number, requestId: number, body: ChangeDecisionRequest) =>
    http.post<OrderChangeRequestResponse, ChangeDecisionRequest>(`${BASE}/${id}/change-requests/${requestId}/reject`, body),
  /** UC-CS-13: every order matching the filter (GBR-CS-04, ≤ 10,000 rows); a file, not the JSON envelope. */
  exportOrders: async (filter: Omit<OrderFilter, 'page' | 'size'>) => {
    const response = await apiClient.get<Blob>(`${BASE}/export`, { params: filter, responseType: 'blob' })
    return { blob: response.data, fileName: fileNameOf(response.headers['content-disposition'], 'IPOMS_Orders.xlsx') }
  },
}
