import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { OrderFilter, RxOrderResponse, RxOrderSummaryResponse, SaveRxOrderRequest, SubmitRxOrderRequest } from '@/types/order'

const BASE = '/rx-orders'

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
}
