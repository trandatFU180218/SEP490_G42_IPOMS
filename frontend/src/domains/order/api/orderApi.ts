import { apiClient, http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { OrderStatusHistoryDto, RecallRequestDto, RxOrderDetailDto, RxOrderSummaryDto, SubmitRxOrderResponseDto } from '@/types/api/order'
import type {
  CreateRecallRequest, OrderFilter, OrderHistoryEntry, RecallRequestResponse, RejectOrderRequest, RxOrderResponse, RxOrderSummaryResponse,
  SaveRxOrderRequest, SubmitOrderResult, SubmitRxOrderRequest,
} from '@/types/order'
import { fileNameOf } from '@/utils/download'
import { fromDetailDto, fromHistoryDto, fromRecallDto, fromSummaryDto, toSubmitRequestDto, toSubmitResult } from '../mappers/orderMapper'

const BASE = '/rx-orders'

/**
 * RX orders (docs/api-catalog.md § order). The server sets every status; the FE only calls the action endpoints. Create /
 * view go through orderMapper (backend DTO ↔ view of the screens).
 */
export const orderApi = {
  // GET /api/v1/rx-orders | KHỚP BE (a367ec6: holdDiscount, holdCredit, deliveredDate, recallPending; BE THIẾU FIELD: lastDelivery, unsentItemCount cho màn Giao hàng, be-missing 65; paymentDueDate, paymentDueSoon cho nhãn sắp đến hạn thanh toán, be-missing 68) | UC-DE-04, GBR-CM-23, GBR-CM-24, UC-CS-02
  /** Order list of DEALER, BRANCH, SALES, CS, ACCOUNTANT, DIRECTOR; data scope and price columns by role on the server. */
  getOrders: async (filter: OrderFilter): Promise<PageResponse<RxOrderSummaryResponse>> => {
    const page = await http.get<PageResponse<RxOrderSummaryDto>>(BASE, { params: filter })
    return { ...page, content: page.content.map(fromSummaryDto) }
  },
  // GET /api/v1/rx-orders/{id} | KHỚP BE (3cd1131; develop 090af1ce: additionalServices chỉ dịch vụ ORDER, FE gộp với items[].services; BE THIẾU FIELD: quantity / lineTotal của dịch vụ, be-missing 72; 4 số đáy prism không lưu; LAB_LEADER từ 27/11: không giá / đại lý / Sales / khách, kèm stages + tiến độ JOB; DEALER / BRANCH từ 30/11: stages chỉ tên công đoạn + trạng thái theo cặp, FE-03) | UC-DE-02, UC-LL-02, GBR-CM-08, GBR-05
  getOrder: async (id: number): Promise<RxOrderResponse> => fromDetailDto(await http.get<RxOrderDetailDto>(`${BASE}/${id}`)),
  // POST /api/v1/rx-orders/submit | KHỚP BE (develop 3abe8a3: multipart "order" + "photos"; 090af1ce: dịch vụ ORDER trong orderServiceIds, PAIR/PIECE trong items[].serviceIds) | UC-DE-01, GBR-CM-13…GBR-CM-20
  /**
   * Submit a new order with its product photos in one call: full validation, price snapshot, discount and credit checks,
   * order code. 422 OVER_LIMIT_CONFIRMATION_REQUIRED / DISCOUNT_APPROVAL_REASON_REQUIRED / CREDIT_APPROVAL_CONFIRMATION_REQUIRED
   * until the user answers; nothing is saved then. The BE has no draft any more ("Lưu nháp" stays in the browser session).
   */
  submit: async (body: SaveRxOrderRequest, submit: SubmitRxOrderRequest, photos: File[] = []): Promise<SubmitOrderResult> => {
    const form = new FormData()
    form.append('order', new Blob([JSON.stringify(toSubmitRequestDto(body, submit))], { type: 'application/json' }))
    photos.forEach(file => form.append('photos', file))
    return toSubmitResult(await http.post<SubmitRxOrderResponseDto, FormData>(`${BASE}/submit`, form, { headers: { 'Content-Type': 'multipart/form-data' } }))
  },
  // GET /api/v1/rx-orders/{id}/photos/{photoId} | KHỚP BE (ADMIN → 403) | UC-DE-02, UC-LL-01
  /** File of one photo (same roles and data scope as the order detail), read with the token as a Blob. */
  getPhoto: async (id: number, photoId: number): Promise<Blob> =>
    (await apiClient.get<Blob>(`${BASE}/${id}/photos/${photoId}`, { responseType: 'blob' })).data,
  // GET /api/v1/rx-orders/{id}/deliveries/{deliveryId}/photos/{photoId} | KHỚP BE (DEALER, BRANCH, SALES, CS; ngoài phạm vi → 404) | UC-DE-02, UC-CS-03
  /** One proof photo of a delivery (file with its content type), read through the API with the token. */
  getDeliveryPhoto: async (id: number, deliveryId: number, photoId: number): Promise<Blob> =>
    (await apiClient.get<Blob>(`${BASE}/${id}/deliveries/${deliveryId}/photos/${photoId}`, { responseType: 'blob' })).data,
  // POST /api/v1/rx-orders/{id}/resubmit | KHỚP BE (develop 20d264d: ResubmitRxOrderRequest có version, 409 khi lệch; 090af1ce: orderServiceIds như submit) | UC-DE-13, GBR-CM-23, GBR-DE-12, GBR-CM-13
  /** UC-DE-13: send the corrected returned order again (same code, new price snapshot, PENDING or held). */
  resubmit: async (id: number, body: SaveRxOrderRequest & SubmitRxOrderRequest): Promise<RxOrderResponse> =>
    fromDetailDto(await http.post<RxOrderDetailDto>(`${BASE}/${id}/resubmit`, { ...toSubmitRequestDto(body, body), version: body.version })),
  // POST /api/v1/rx-orders/{id}/withdraw | KHỚP BE (DEALER, BRANCH, SALES; ngoài phạm vi → 403) | UC-DE-13 3.2, GBR-DE-12
  /** UC-DE-13: give up a returned order; it becomes Cancelled with the reason (≤ 255). */
  withdraw: async (id: number, body: { reason: string; version?: number }): Promise<RxOrderResponse> =>
    fromDetailDto(await http.post<RxOrderDetailDto, { reason: string; version?: number }>(`${BASE}/${id}/withdraw`, body)),
  // GET /api/v1/rx-orders/{id}/history | KHỚP BE (develop 20d264d; LL, WORKER, QC, CS, ADMIN; changedByName là tên đăng nhập) | UC-CS-10, UC-DE-02
  getHistory: async (id: number): Promise<OrderHistoryEntry[]> =>
    (await http.get<OrderStatusHistoryDto[]>(`${BASE}/${id}/history`)).map(fromHistoryDto),
  // POST /api/v1/rx-orders/{id}/recall-requests | KHỚP BE (develop 20d264d) | UC-DE-03, GBR-DE-01, GBR-DE-02
  /** Recall Order (UC-DE-03, nhóm chốt 25/11): the reason (≤ 255); the order itself is unchanged until CS decides (UC-CS-02). */
  requestRecall: async (id: number, body: CreateRecallRequest): Promise<RecallRequestResponse> =>
    fromRecallDto(await http.post<RecallRequestDto, CreateRecallRequest>(`${BASE}/${id}/recall-requests`, body)),

  // ---- CS actions (UC-CS-01, 02, 12, 13): 409 ORDER_STATE_CHANGED when the order moved meanwhile (MSG-CS-04).
  // POST /api/v1/rx-orders/{id}/receive | KHỚP BE (develop 20d264d, chỉ CS) | UC-CS-01, GBR-CM-20
  /** UC-CS-01 Received: Pending, no hold flag, no recall waiting (409 RECALL_PENDING, MSG-CS-05). */
  receive: async (id: number): Promise<RxOrderResponse> => fromDetailDto(await http.post<RxOrderDetailDto>(`${BASE}/${id}/receive`)),
  // POST /api/v1/rx-orders/{id}/return | KHỚP BE (develop 20d264d, chỉ CS; body ReturnRxOrderRequest {reason}) | UC-CS-01 5.1, UC-DE-13
  /** UC-CS-01 Return for Clarification: reason required (≤ 255). */
  returnOrder: async (id: number, reason: string): Promise<RxOrderResponse> =>
    fromDetailDto(await http.post<RxOrderDetailDto, { reason: string }>(`${BASE}/${id}/return`, { reason })),
  // POST /api/v1/rx-orders/{id}/reject | KHỚP BE (develop 3abe8a3: body closeReason, không trả về đơn) | UC-CS-12
  /** UC-CS-12: a Received order the Lab cannot produce, or a Waiting blank order: back to its entrant as Returned (V15). */
  reject: (id: number, body: RejectOrderRequest) => http.post<void, RejectOrderRequest>(`${BASE}/${id}/reject`, body),
  // POST /api/v1/rx-orders/recall-requests/{requestId}/decide | KHỚP BE (develop 20d264d: {approved, note}; note bắt buộc khi từ chối; chỉ CS) | UC-CS-02, GBR-DE-03
  /** UC-CS-02 decision on a recall request: approved returns the order for clarification; declined keeps it where it is. */
  decideRecall: async (requestId: number, approved: boolean, note?: string): Promise<RecallRequestResponse> =>
    fromRecallDto(await http.post<RecallRequestDto, { approved: boolean; note: string | null }>(`${BASE}/recall-requests/${requestId}/decide`,
      { approved, note: note?.trim() || null })),
  // GET /api/v1/rx-orders/export | KHỚP BE (develop b384cb3: Excel theo RxOrderFilter; CS, SALES) | UC-CS-13, GBR-CS-04
  /** UC-CS-13: every order matching the filter (≤ 10,000 rows); a file, not the JSON envelope. */
  exportOrders: async (filter: Omit<OrderFilter, 'page' | 'size'>) => {
    const response = await apiClient.get<Blob>(`${BASE}/export`, { params: filter, responseType: 'blob' })
    return { blob: response.data, fileName: fileNameOf(response.headers['content-disposition'], 'IPOMS_Orders.xlsx') }
  },
}
