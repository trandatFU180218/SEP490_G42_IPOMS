import { apiClient, http } from '@/services/apiClient'
import { API_BASE_URL } from '@/constants/config'
import type { PageResponse } from '@/types/api'
import { warrantyEyeOf } from '@/constants/warrantyRules'
import { isMockedDomain } from '@/constants/config'
import { toWarrantyDetail, toWarrantyRow, toWarrantyTicketDetail, type WarrantyTicketDetailBeDto } from '../mappers/warrantyMapper'
import type {
  CreateWarrantyRequest,
  CreateWarrantyRequestDto,
  UpdateWarrantyRequestDto,
  WarrantyRequestDetailDto,
  WarrantyRequestRowDto,
  WarrantyTicketDetailDto,
  CreateWarrantyOrderRequest,
  DeclineChargeableRequest,
  WarrantyOrderCreated,
  QcVerificationRequest,
  ReleaseWarrantyRequest,
  UpdateWarrantyRequest,
  WarrantyRequestDetail,
  WarrantyRequestFilter,
  WarrantyRequestRow,
  WarrantyTicketDetail,
  WarrantyTicketFilter,
  WarrantyTicketRow,
} from '@/types/warranty'

const REQUESTS = '/warranty-requests'

/** DB V11 warranty_request.eye (R / L / BOTH) ↔ the defectEyes array the screens use. */
const fromRow = (row: WarrantyRequestRowDto): WarrantyRequestRow => toWarrantyRow(row)
const fromDetail = (row: WarrantyRequestDetailDto): WarrantyRequestDetail => toWarrantyDetail(row)
/**
 * Photos / videos of a request (develop 3831717): the BE answers with its own download path
 * (/api/v1/warranty-requests/{id}/media/{attachmentId}), which needs the bearer token an <img> cannot send. Each one is read
 * with the token (like orderApi.getPhoto) and shown from a local object URL; a file that fails keeps its path.
 */
// GET /api/v1/warranty-requests/{requestId}/media/{attachmentId} | KHỚP BE | UC-QC-05, UC-LL-12, UC-CS-06
const withMediaFiles = async (request: WarrantyRequestDetail): Promise<WarrantyRequestDetail> => {
  if (!request.media.some(item => item.url.startsWith(`${API_BASE_URL}/`))) return request
  const media = await Promise.all(request.media.map(async item => {
    if (!item.url.startsWith(`${API_BASE_URL}/`)) return item
    try {
      const file = await apiClient.get<Blob>(item.url.slice(API_BASE_URL.length), { responseType: 'blob' })
      return { ...item, url: URL.createObjectURL(file.data) }
    } catch {
      return item
    }
  }))
  return { ...request, media }
}
const detail = (call: Promise<WarrantyRequestDetailDto>) => call.then(fromDetail).then(withMediaFiles)
const toCreate = ({ eyes, ...body }: CreateWarrantyRequest): CreateWarrantyRequestDto => ({ ...body, eye: warrantyEyeOf(eyes) })
const toUpdate = ({ defectEyes, ...body }: UpdateWarrantyRequest): UpdateWarrantyRequestDto => ({ ...body, ...(defectEyes && { eye: warrantyEyeOf(defectEyes) }) })
const TICKETS = '/warranty-tickets'
/** The mock keeps its JSON / FE shapes (media as data URLs, DELETE of a ticket); the backend shapes are used otherwise. */
const mocked = () => isMockedDomain('warranty')
/** A picked photo / video (data URL) → the file of the multipart "files" part. */
const toFile = async (item: CreateWarrantyRequest['media'][number], index: number) => {
  const blob = await (await fetch(item.url)).blob()
  const extension = blob.type.split('/')[1]?.split(';')[0] || (item.type === 'VIDEO' ? 'mp4' : 'jpg')
  return new File([blob], `media-${index + 1}.${extension}`, { type: blob.type })
}

/**
 * Warranty request endpoints for CS, QC and the Lab Leader (FE only, see docs/api-catalog.md). Every status change is
 * an action endpoint; the server checks the current status and sets the next one. Sample data: services/mock/mockWarranty.ts.
 */
export const warrantyApi = {
  // GET /api/v1/warranty-requests | KHỚP BE (Spring Page; requestStatus / processingStatus gửi dạng chuỗi phẩy) | GBR-SL-36, UC-QC-05, UC-LL-12
  getRequests: ({ processingStatus, requestStatus, ...filter }: WarrantyRequestFilter) =>
    http.get<PageResponse<WarrantyRequestRowDto>>(REQUESTS, {
      params: { ...filter, processingStatus: processingStatus?.join(','), requestStatus: requestStatus?.join(',') },
    }).then(page => ({ ...page, content: page.content.map(fromRow) })),
  // GET /api/v1/warranty-requests/{requestId} | BE THIẾU FIELD: physicalLensRequest, release.productionMode (quoteBasis, warrantyOrder có từ develop 1a106e00; quoteBasis lấy giá danh mục thay vì giá đơn gốc: be-missing 52; QC / Lab Leader còn nhận tên đại lý: be-missing 53) | GBR-SL-35, UC-QC-05, UC-LL-12, UC-CS-14
  // (quote / preferentialProposal / finalAmount: luồng UC-CS-14 cũ đã bỏ 26/11, chỉ mock còn trả)
  getRequest: (requestId: number) => detail(http.get<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}`)),

  // POST /api/v1/warranty-requests | KHỚP BE (develop 20d264d: multipart "request" = CreateWarrantyRequest + "files"; SALES, DEALER, BRANCH) | UC-SL-11
  // Requester: Sales / Dealer / Branch (UC-SL-11, UC-SL-16). Their detail has no internal QC data (GBR-SL-35).
  createRequest: async (body: CreateWarrantyRequest): Promise<WarrantyRequestDetail> => {
    if (mocked()) return detail(http.post<WarrantyRequestDetailDto, CreateWarrantyRequestDto>(REQUESTS, toCreate(body)))
    const { media, ...request } = toCreate(body)
    const form = new FormData()
    form.append('request', new Blob([JSON.stringify(request)], { type: 'application/json' }))
    ;(await Promise.all(media.map(toFile))).forEach(file => form.append('files', file))
    return detail(http.post<WarrantyRequestDetailDto, FormData>(REQUESTS, form, { headers: { 'Content-Type': 'multipart/form-data' } }))
  },
  // POST /api/v1/warranty-requests/{requestId}/cancel | KHỚP BE (develop 20d264d; SALES, DEALER, BRANCH) | UC-SL-16
  /** Only the submitting account, only while Submitted (GBR-SL-36). */
  cancelRequest: (requestId: number) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/cancel`)),

  // POST /api/v1/warranty-requests/{requestId}/accept | KHỚP BE (develop 20d264d; chỉ CS) | UC-CS-11
  // CS (UC-CS-06, 11, 14)
  accept: (requestId: number) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/accept`)),
  // POST /api/v1/warranty-requests/{requestId}/reject | KHỚP BE (develop 20d264d: RejectClaimRequest {rejectReason}; chỉ CS) | UC-CS-11
  reject: (requestId: number, reason: string) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/reject`, { rejectReason: reason })),
  // PUT /api/v1/warranty-requests/{requestId} | KHỚP BE (develop e64bb85: multipart "request" = {version, itemId, eye, defectGroup, description, appendNote, removeMediaIds} + "files"; chỉ CS; appendNote từ develop bc9c631) | UC-CS-06
  update: async (requestId: number, body: UpdateWarrantyRequest): Promise<WarrantyRequestDetail> => {
    if (mocked()) return detail(http.put<WarrantyRequestDetailDto, UpdateWarrantyRequestDto>(`${REQUESTS}/${requestId}`, toUpdate(body)))
    const { addMedia, ...request } = toUpdate(body)
    const form = new FormData()
    form.append('request', new Blob([JSON.stringify(request)], { type: 'application/json' }))
    ;(await Promise.all((addMedia ?? []).map(toFile))).forEach(file => form.append('files', file))
    return detail(http.put<WarrantyRequestDetailDto, FormData>(`${REQUESTS}/${requestId}`, form, { headers: { 'Content-Type': 'multipart/form-data' } }))
  },
  // POST /api/v1/warranty-requests/{requestId}/old-lens/sent-back | KHỚP BE (body tuỳ chọn { version } → 409 STALE_DATA khi lệch; chỉ CS) | UC-CS-06
  /** Old lens: the dealer has sent it back / it arrived at the lab (UC-CS-06 7.1 / 7.3). Pass the version shown on the form (step 9.1). */
  markOldLensSentBack: (requestId: number, version?: number) =>
    detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/old-lens/sent-back`, version === undefined ? undefined : { version })),
  // POST /api/v1/warranty-requests/{requestId}/old-lens/received | KHỚP BE (body tuỳ chọn { version }; BE ghi người nhận + thời điểm; chỉ CS) | UC-CS-06, GBR-CS-02
  markOldLensReceived: (requestId: number, version?: number) =>
    detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/old-lens/received`, version === undefined ? undefined : { version })),
  // POST /api/v1/warranty-requests/{requestId}/warranty-order | KHỚP BE (develop 88e5e74; chỉ CS; SubmitRxOrderResponse) | UC-CS-14 bản 23/11
  /**
   * UC-CS-14 step 3–9: after agreeing the price with the dealer outside IPOMS, CS creates the "-BH" order of the eye(s) being
   * remade with the original price and a discount (percent or amount). The answers of an ordinary submission apply: 422
   * DISCOUNT_APPROVAL_REASON_REQUIRED (above the maximum → Director), CREDIT_APPROVAL_CONFIRMATION_REQUIRED, OVER_LIMIT_CONFIRMATION_REQUIRED.
   */
  createWarrantyOrder: (requestId: number, body: CreateWarrantyOrderRequest) =>
    http.post<WarrantyOrderCreated, CreateWarrantyOrderRequest>(`${REQUESTS}/${requestId}/warranty-order`, body),
  // POST /api/v1/warranty-requests/{requestId}/decline-chargeable | KHỚP BE (develop 4286f96; chỉ CS; {version, reason ≤ 255}) | UC-CS-14 bước 3.1
  /** Dealer declined the Remake price: processing status Closed; unstarted "-BH" orders are cancelled (409 if one started). */
  declineChargeable: (requestId: number, body: DeclineChargeableRequest) =>
    detail(http.post<WarrantyRequestDetailDto, DeclineChargeableRequest>(`${REQUESTS}/${requestId}/decline-chargeable`, body)),

  // POST /api/v1/warranty-requests/{requestId}/qc-verification | KHỚP BE (rút gọn theo DB V11; conclusion đọc qua alias) | UC-QC-05, GBR-QC-12
  // QC (UC-QC-05): final result → APPROVED_FREE / CHARGEABLE / REJECTED
  verify: (requestId: number, body: QcVerificationRequest) =>
    detail(http.post<WarrantyRequestDetailDto, QcVerificationRequest>(`${REQUESTS}/${requestId}/qc-verification`, body)),
  // POST /api/v1/warranty-requests/{requestId}/request-physical-lens | KHỚP BE | UC-QC-05
  requestPhysicalLens: (requestId: number, reason: string) =>
    detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/request-physical-lens`, { reason })),

  // POST /api/v1/warranty-requests/{requestId}/release | BE THIẾU: bỏ qua productionMode, blankId; không chuyển đơn gốc sang WARRANTY_IN_PROGRESS (be-missing 43–45; lenswareJob đọc qua alias newJobNo) | UC-LL-12
  // Lab Leader (UC-LL-12): approve production only; QC has set the result.
  /** Approve for production: original order + JOB, a "<code>-BH" order, or a new chargeable order → IN_PRODUCTION. */
  release: (requestId: number, body: ReleaseWarrantyRequest) =>
    detail(http.post<WarrantyRequestDetailDto, ReleaseWarrantyRequest>(`${REQUESTS}/${requestId}/release`, body)),
}

/** Warranty tickets (UC-CS-04, 05, 07). One non-deleted ticket per delivered order. */
export const warrantyTicketApi = {
  // GET /api/v1/warranty-tickets | KHỚP BE (develop 20d264d: WarrantyTicketRowResponse; chỉ CS; lọc keyword, createdFrom/To, validFrom/To, hasNew, hasOngoing) | UC-CS-05, GBR-CS-01
  getTickets: (filter: WarrantyTicketFilter) => http.get<PageResponse<WarrantyTicketRow>>(TICKETS, { params: filter }),
  // GET /api/v1/warranty-tickets/{ticketId} | KHỚP BE (develop 20d264d: WarrantyTicketDetailResponse; chỉ CS; BE THIẾU FIELD: history) | UC-CS-07
  getTicket: async (ticketId: number): Promise<WarrantyTicketDetail> => mocked()
    ? http.get<WarrantyTicketDetailDto>(`${TICKETS}/${ticketId}`).then(ticket => ({ ...ticket, requests: ticket.requests.map(fromRow) }))
    : toWarrantyTicketDetail(await http.get<WarrantyTicketDetailBeDto>(`${TICKETS}/${ticketId}`)),
  // POST /api/v1/rx-orders/{orderId}/warranty-tickets | KHỚP BE (develop 20d264d: trả WarrantyTicketResponse rút gọn, màn chỉ dùng id; 409 WARRANTY_TICKET_EXISTS; chỉ CS) | UC-CS-04
  create: (orderId: number) => http.post<{ id: number; ticketCode: string }>(`/rx-orders/${orderId}/warranty-tickets`),
  // DELETE /api/v1/warranty-tickets/{ticketId} | KHỚP BE (develop f4acbc7: DeleteWarrantyTicketRequest {reason}; chỉ CS) | UC-CS-07 (xoá mềm, DR-08)
  /** Soft delete with a reason; refused when the ticket has a request. */
  remove: (ticketId: number, reason: string) => http.delete<void>(`${TICKETS}/${ticketId}`, { data: { reason } }),
}
