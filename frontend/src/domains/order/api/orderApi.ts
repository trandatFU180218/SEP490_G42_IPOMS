import { apiClient, http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { OrderPhotoDto, RxOrderDetailDto, RxOrderSummaryDto, SubmitRxOrderResponseDto } from '@/types/api/order'
import type {
  CreateRecallRequest, OrderFilter, RecallDecisionRequest, RecallRequestResponse, RejectOrderRequest, RxOrderResponse, RxOrderSummaryResponse,
  SaveRxOrderRequest, SubmitOrderResult, SubmitRxOrderRequest,
} from '@/types/order'
import { fromDetailDto, fromSummaryDto, toSaveRequestDto, toSubmitRequestDto, toSubmitResult } from '../mappers/orderMapper'

const BASE = '/rx-orders'

/** File name of a download from Content-Disposition; the fallback when the header is missing. */
function fileNameOf(disposition: unknown, fallback: string) {
  const match = /filename\*?="?([^";]+)"?/i.exec(String(disposition ?? ''))
  return match ? decodeURIComponent(match[1]) : fallback
}

/**
 * RX orders (docs/api-catalog.md § order). The server sets every status; the FE only calls the action endpoints. Create /
 * view go through orderMapper (backend DTO ↔ view of the screens).
 */
export const orderApi = {
  // GET /api/v1/rx-orders | KHỚP BE (a367ec6: holdDiscount, holdCredit, deliveredDate, recallPending) | UC-DE-04, GBR-CM-23, GBR-CM-24, UC-CS-02
  /** Order list of DEALER, BRANCH, SALES, CS, ACCOUNTANT, DIRECTOR; data scope and price columns by role on the server. */
  getOrders: async (filter: OrderFilter): Promise<PageResponse<RxOrderSummaryResponse>> => {
    const page = await http.get<PageResponse<RxOrderSummaryDto>>(BASE, { params: filter })
    return { ...page, content: page.content.map(fromSummaryDto) }
  },
  // GET /api/v1/rx-orders/{id} | KHỚP BE (3cd1131; additionalServices cấp đơn gộp từ items[].services, 4 số đáy prism không lưu) | UC-DE-02, GBR-CM-08
  getOrder: async (id: number): Promise<RxOrderResponse> => fromDetailDto(await http.get<RxOrderDetailDto>(`${BASE}/${id}`)),
  // POST /api/v1/rx-orders | KHỚP BE | UC-DE-01 10.1, GBR-CM-18
  /** Save a new draft (no order code yet, MSG-CM-25). */
  createDraft: async (body: SaveRxOrderRequest): Promise<SubmitOrderResult> =>
    toSubmitResult(await http.post<SubmitRxOrderResponseDto>(BASE, toSaveRequestDto(body))),
  // PUT /api/v1/rx-orders/{id} | KHỚP BE | UC-DE-01 10.1, GBR-CM-18
  /** Replace the whole content of a draft; only its creator (saving a returned order: BE-MISSING, UC-DE-13). */
  updateDraft: async (id: number, body: SaveRxOrderRequest): Promise<SubmitOrderResult> =>
    toSubmitResult(await http.put<SubmitRxOrderResponseDto>(`${BASE}/${id}`, toSaveRequestDto(body))),
  // POST /api/v1/rx-orders/submit | KHỚP BE | UC-DE-01, GBR-CM-13…GBR-CM-20
  /**
   * Save and submit a new order in one call: full validation, price snapshot, discount and credit checks, order code. 422
   * OVER_LIMIT_CONFIRMATION_REQUIRED / DISCOUNT_APPROVAL_REASON_REQUIRED / CREDIT_APPROVAL_CONFIRMATION_REQUIRED until the
   * user answers; nothing is saved then.
   */
  submitNew: async (body: SaveRxOrderRequest, submit: SubmitRxOrderRequest): Promise<SubmitOrderResult> =>
    toSubmitResult(await http.post<SubmitRxOrderResponseDto>(`${BASE}/submit`, toSubmitRequestDto(body, submit))),
  // POST /api/v1/rx-orders/{id}/submit | KHỚP BE | UC-DE-01 10.1, GBR-CM-18
  /** Save the content into the draft and submit it (same checks as submitNew). */
  submit: async (id: number, body: SaveRxOrderRequest, submit: SubmitRxOrderRequest): Promise<SubmitOrderResult> =>
    toSubmitResult(await http.post<SubmitRxOrderResponseDto>(`${BASE}/${id}/submit`, toSubmitRequestDto(body, submit))),
  // DELETE /api/v1/rx-orders/{id} | KHỚP BE | GBR-CM-18
  /** Delete a draft; only its creator. */
  deleteDraft: (id: number) => http.delete<void>(`${BASE}/${id}`),
  // POST /api/v1/rx-orders/{id}/photos | KHỚP BE | UC-DE-01 bước 7
  /** Add product photos to a draft (multipart part "photos", images only, 10 MB each). */
  uploadPhotos: (id: number, files: File[]) => {
    const form = new FormData()
    files.forEach(file => form.append('photos', file))
    return http.post<OrderPhotoDto[], FormData>(`${BASE}/${id}/photos`, form, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
  // DELETE /api/v1/rx-orders/{id}/photos/{photoId} | KHỚP BE | UC-DE-01 bước 7
  /** Remove one photo of a draft. */
  deletePhoto: (id: number, photoId: number) => http.delete<void>(`${BASE}/${id}/photos/${photoId}`),
  // GET /api/v1/rx-orders/{id}/photos/{photoId} | KHỚP BE (BE THIẾU quyền LAB_LEADER, QC) | UC-DE-02, UC-LL-01
  /** File of one photo (same roles and data scope as the order detail), read with the token as a Blob. */
  getPhoto: async (id: number, photoId: number): Promise<Blob> =>
    (await apiClient.get<Blob>(`${BASE}/${id}/photos/${photoId}`, { responseType: 'blob' })).data,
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
