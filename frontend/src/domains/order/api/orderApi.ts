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
 * Đơn RX (docs/api-catalog.md § order). Server tự gán mọi trạng thái; FE chỉ gọi các endpoint hành động. Tạo / xem đơn
 * đều đi qua orderMapper (DTO của BE ↔ dữ liệu màn hình dùng).
 */
export const orderApi = {
  // GET /api/v1/rx-orders | KHỚP BE (a367ec6: holdDiscount, holdCredit, deliveredDate, recallPending; BE THIẾU FIELD: lastDelivery, unsentItemCount cho màn Giao hàng, be-missing 65; paymentDueDate, paymentDueSoon cho nhãn sắp đến hạn thanh toán, be-missing 68) | UC-DE-04, GBR-CM-23, GBR-CM-24, UC-CS-02
  /** Danh sách đơn cho DEALER, BRANCH, SALES, CS, ACCOUNTANT, DIRECTOR; phạm vi dữ liệu và cột giá do server lọc theo role. */
  getOrders: async (filter: OrderFilter): Promise<PageResponse<RxOrderSummaryResponse>> => {
    const page = await http.get<PageResponse<RxOrderSummaryDto>>(BASE, { params: filter })
    return { ...page, content: page.content.map(fromSummaryDto) }
  },
  // GET /api/v1/rx-orders/{id} | KHỚP BE (3cd1131; discountInput + netAmount để mở lại đơn AMOUNT đúng số tiền đã nhập; develop 090af1ce: additionalServices chỉ dịch vụ ORDER, FE gộp với items[].services; BE THIẾU FIELD: quantity / lineTotal của dịch vụ, be-missing 72; 4 số đáy prism không lưu; LAB_LEADER từ 27/11: không giá / đại lý / Sales / khách, kèm stages + tiến độ JOB; DEALER / BRANCH từ 30/11: stages chỉ tên công đoạn + trạng thái theo cặp, FE-03) | UC-DE-02, UC-LL-02, GBR-CM-08, GBR-05
  getOrder: async (id: number): Promise<RxOrderResponse> => fromDetailDto(await http.get<RxOrderDetailDto>(`${BASE}/${id}`)),
  // POST /api/v1/rx-orders/submit | KHỚP BE (develop 3abe8a3: multipart "order" + "photos"; 090af1ce: dịch vụ ORDER trong orderServiceIds, PAIR/PIECE trong items[].serviceIds) | UC-DE-01, GBR-CM-13…GBR-CM-20
  /**
   * Gửi đơn mới kèm ảnh sản phẩm trong một lần gọi: BE kiểm tra toàn bộ, chốt giá, kiểm tra chiết khấu và hạn mức, sinh mã đơn.
   * Trả 422 OVER_LIMIT_CONFIRMATION_REQUIRED / DISCOUNT_APPROVAL_REASON_REQUIRED / CREDIT_APPROVAL_CONFIRMATION_REQUIRED
   * cho đến khi người dùng trả lời; lúc đó chưa lưu gì. BE không còn nháp ("Lưu nháp" chỉ nằm trong session trình duyệt).
   */
  submit: async (body: SaveRxOrderRequest, submit: SubmitRxOrderRequest, photos: File[] = []): Promise<SubmitOrderResult> => {
    const form = new FormData()
    form.append('order', new Blob([JSON.stringify(toSubmitRequestDto(body, submit))], { type: 'application/json' }))
    photos.forEach(file => form.append('photos', file))
    return toSubmitResult(await http.post<SubmitRxOrderResponseDto, FormData>(`${BASE}/submit`, form, { headers: { 'Content-Type': 'multipart/form-data' } }))
  },
  // GET /api/v1/rx-orders/{id}/photos/{photoId} | KHỚP BE (ADMIN → 403) | UC-DE-02, UC-LL-01
  /** File của một ảnh đơn (cùng role và phạm vi dữ liệu với chi tiết đơn), đọc kèm token dưới dạng Blob. */
  getPhoto: async (id: number, photoId: number): Promise<Blob> =>
    (await apiClient.get<Blob>(`${BASE}/${id}/photos/${photoId}`, { responseType: 'blob' })).data,
  // GET /api/v1/rx-orders/{id}/deliveries/{deliveryId}/photos/{photoId} | KHỚP BE (DEALER, BRANCH, SALES, CS; ngoài phạm vi → 404) | UC-DE-02, UC-CS-03
  /** Một ảnh chứng từ giao hàng (file kèm content type), đọc qua API kèm token. */
  getDeliveryPhoto: async (id: number, deliveryId: number, photoId: number): Promise<Blob> =>
    (await apiClient.get<Blob>(`${BASE}/${id}/deliveries/${deliveryId}/photos/${photoId}`, { responseType: 'blob' })).data,
  // POST /api/v1/rx-orders/{id}/resubmit | KHỚP BE (develop 20d264d: ResubmitRxOrderRequest có version, 409 khi lệch; 090af1ce: orderServiceIds như submit) | UC-DE-13, GBR-CM-23, GBR-DE-12, GBR-CM-13
  /** UC-DE-13: gửi lại đơn bị trả lại đã sửa (giữ mã đơn, chốt giá mới, về PENDING hoặc bị giữ). */
  resubmit: async (id: number, body: SaveRxOrderRequest & SubmitRxOrderRequest): Promise<RxOrderResponse> =>
    fromDetailDto(await http.post<RxOrderDetailDto>(`${BASE}/${id}/resubmit`, { ...toSubmitRequestDto(body, body), version: body.version })),
  // POST /api/v1/rx-orders/{id}/withdraw | KHỚP BE (DEALER, BRANCH, SALES; ngoài phạm vi → 403) | UC-DE-13 3.2, GBR-DE-12
  /** UC-DE-13: bỏ đơn bị trả lại; đơn chuyển sang Đã huỷ kèm lý do (≤ 255 ký tự). */
  withdraw: async (id: number, body: { reason: string; version?: number }): Promise<RxOrderResponse> =>
    fromDetailDto(await http.post<RxOrderDetailDto, { reason: string; version?: number }>(`${BASE}/${id}/withdraw`, body)),
  // GET /api/v1/rx-orders/{id}/history | KHỚP BE (develop 20d264d; LL, WORKER, QC, CS, ADMIN; changedByName là tên đăng nhập) | UC-CS-10, UC-DE-02
  getHistory: async (id: number): Promise<OrderHistoryEntry[]> =>
    (await http.get<OrderStatusHistoryDto[]>(`${BASE}/${id}/history`)).map(fromHistoryDto),
  // POST /api/v1/rx-orders/{id}/recall-requests | KHỚP BE (develop 20d264d) | UC-DE-03, GBR-DE-01, GBR-DE-02
  /** Yêu cầu thu hồi đơn (UC-DE-03, nhóm chốt 25/11): gửi lý do (≤ 255); đơn giữ nguyên cho đến khi CS quyết định (UC-CS-02). */
  requestRecall: async (id: number, body: CreateRecallRequest): Promise<RecallRequestResponse> =>
    fromRecallDto(await http.post<RecallRequestDto, CreateRecallRequest>(`${BASE}/${id}/recall-requests`, body)),

  // ---- Thao tác của CS (UC-CS-01, 02, 12, 13): 409 ORDER_STATE_CHANGED khi đơn vừa bị đổi trạng thái (MSG-CS-04).
  // POST /api/v1/rx-orders/{id}/receive | KHỚP BE (develop 20d264d, chỉ CS) | UC-CS-01, GBR-CM-20
  /** UC-CS-01 Tiếp nhận đơn: đơn đang Pending, không bị giữ, không có yêu cầu thu hồi đang chờ (409 RECALL_PENDING, MSG-CS-05). */
  receive: async (id: number): Promise<RxOrderResponse> => fromDetailDto(await http.post<RxOrderDetailDto>(`${BASE}/${id}/receive`)),
  // POST /api/v1/rx-orders/{id}/return | KHỚP BE (develop 20d264d, chỉ CS; body ReturnRxOrderRequest {reason}) | UC-CS-01 5.1, UC-DE-13
  /** UC-CS-01 Trả lại để làm rõ: bắt buộc lý do (≤ 255). */
  returnOrder: async (id: number, reason: string): Promise<RxOrderResponse> =>
    fromDetailDto(await http.post<RxOrderDetailDto, { reason: string }>(`${BASE}/${id}/return`, { reason })),
  // POST /api/v1/rx-orders/{id}/reject | KHỚP BE (develop 3abe8a3: body closeReason, không trả về đơn) | UC-CS-12
  /** UC-CS-12: đơn đã tiếp nhận mà Lab không làm được, hoặc đơn đang chờ phôi: trả về người lên đơn ở trạng thái Bị trả lại (V15). */
  reject: (id: number, body: RejectOrderRequest) => http.post<void, RejectOrderRequest>(`${BASE}/${id}/reject`, body),
  // POST /api/v1/rx-orders/recall-requests/{requestId}/decide | KHỚP BE (develop 20d264d: {approved, note}; note bắt buộc khi từ chối; chỉ CS) | UC-CS-02, GBR-DE-03
  /** UC-CS-02 quyết định yêu cầu thu hồi: duyệt thì đơn bị trả lại để làm rõ; từ chối thì đơn giữ nguyên. */
  decideRecall: async (requestId: number, approved: boolean, note?: string): Promise<RecallRequestResponse> =>
    fromRecallDto(await http.post<RecallRequestDto, { approved: boolean; note: string | null }>(`${BASE}/recall-requests/${requestId}/decide`,
      { approved, note: note?.trim() || null })),
  // GET /api/v1/rx-orders/export | KHỚP BE (develop b384cb3: Excel theo RxOrderFilter; CS, SALES) | UC-CS-13, GBR-CS-04
  /** UC-CS-13: xuất mọi đơn khớp bộ lọc (≤ 10.000 dòng); trả về file, không phải JSON. */
  exportOrders: async (filter: Omit<OrderFilter, 'page' | 'size'>) => {
    const response = await apiClient.get<Blob>(`${BASE}/export`, { params: filter, responseType: 'blob' })
    return { blob: response.data, fileName: fileNameOf(response.headers['content-disposition'], 'IPOMS_Orders.xlsx') }
  },
}
