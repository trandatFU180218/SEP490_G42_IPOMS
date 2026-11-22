import { apiClient, http } from '@/services/apiClient'
import { API_BASE_URL } from '@/constants/config'
import type { PageResponse } from '@/types/api'
import { warrantyEyeOf } from '@/constants/warrantyRules'
import { toWarrantyDetail, toWarrantyRow } from '../mappers/warrantyMapper'
import type {
  CreateWarrantyRequest,
  CreateWarrantyRequestDto,
  UpdateWarrantyRequestDto,
  WarrantyRequestDetailDto,
  WarrantyRequestRowDto,
  WarrantyTicketDetailDto,
  DealerResponse,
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
  // GET /api/v1/warranty-requests/{requestId} | BE THIẾU FIELD: physicalLensRequest, quoteBasis, quote, preferentialProposal, finalAmount, release.productionMode | GBR-SL-35, UC-QC-05, UC-LL-12
  getRequest: (requestId: number) => detail(http.get<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}`)),

  // POST /api/v1/warranty-requests | BE-MISSING | UC-SL-11
  // Requester: Sales / Dealer / Branch (UC-SL-11, UC-SL-16). Their detail has no internal QC data (GBR-SL-35).
  createRequest: (body: CreateWarrantyRequest) => detail(http.post<WarrantyRequestDetailDto, CreateWarrantyRequestDto>(REQUESTS, toCreate(body))),
  // POST /api/v1/warranty-requests/{requestId}/cancel | BE-MISSING | UC-SL-16
  /** Only the submitting account, only while Submitted (GBR-SL-36). */
  cancelRequest: (requestId: number) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/cancel`)),

  // POST /api/v1/warranty-requests/{requestId}/accept | BE-MISSING | UC-CS-11
  // CS (UC-CS-06, 11, 14)
  accept: (requestId: number) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/accept`)),
  // POST /api/v1/warranty-requests/{requestId}/reject | BE-MISSING | UC-CS-11
  reject: (requestId: number, reason: string) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/reject`, { reason })),
  // PUT /api/v1/warranty-requests/{requestId} | BE-MISSING | UC-CS-06
  update: (requestId: number, body: UpdateWarrantyRequest) => detail(http.put<WarrantyRequestDetailDto, UpdateWarrantyRequestDto>(`${REQUESTS}/${requestId}`, toUpdate(body))),
  // POST /api/v1/warranty-requests/{requestId}/old-lens/sent-back | BE-MISSING | UC-CS-06
  /** Old lens: the dealer has sent it back / it arrived at the lab (UC-CS-06 7.1 / 7.3). */
  markOldLensSentBack: (requestId: number) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/old-lens/sent-back`)),
  // POST /api/v1/warranty-requests/{requestId}/old-lens/received | BE-MISSING | UC-CS-06, GBR-CS-02
  markOldLensReceived: (requestId: number) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/old-lens/received`)),
  // POST /api/v1/warranty-requests/{requestId}/quote | BE-MISSING | UC-CS-14
  /** Records the standard price; the server computes it per eye to rework from the original order. */
  quote: (requestId: number) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/quote`)),
  // POST /api/v1/warranty-requests/{requestId}/dealer-response | BE-MISSING | UC-CS-14
  dealerResponse: (requestId: number, response: Exclude<DealerResponse, 'PENDING'>) =>
    detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/dealer-response`, { response })),

  // POST /api/v1/warranty-requests/{requestId}/qc-verification | BE THIẾU FIELD: reworkEyes, rejectReason, measurements (BE bỏ qua; conclusion đọc qua alias) | UC-QC-05, GBR-QC-12
  // QC (UC-QC-05): final result → APPROVED_FREE / CHARGEABLE / REJECTED
  verify: (requestId: number, body: QcVerificationRequest) =>
    detail(http.post<WarrantyRequestDetailDto, QcVerificationRequest>(`${REQUESTS}/${requestId}/qc-verification`, body)),
  // POST /api/v1/warranty-requests/{requestId}/request-physical-lens | BE-MISSING | UC-QC-05
  requestPhysicalLens: (requestId: number, reason: string) =>
    detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/request-physical-lens`, { reason })),

  // POST /api/v1/warranty-requests/{requestId}/release | KHỚP BE (lenswareJob đọc qua alias newJobNo) | UC-LL-12
  // Lab Leader (UC-LL-12): approve production only; QC has set the result.
  /** Approve for production: original order + JOB, a "<code>-BH" order, or a new chargeable order → IN_PRODUCTION. */
  release: (requestId: number, body: ReleaseWarrantyRequest) =>
    detail(http.post<WarrantyRequestDetailDto, ReleaseWarrantyRequest>(`${REQUESTS}/${requestId}/release`, body)),
}

/** Warranty tickets (UC-CS-04, 05, 07). One non-deleted ticket per delivered order. */
export const warrantyTicketApi = {
  // GET /api/v1/warranty-tickets | BE-MISSING | UC-CS-05, GBR-CS-01
  getTickets: (filter: WarrantyTicketFilter) => http.get<PageResponse<WarrantyTicketRow>>(TICKETS, { params: filter }),
  // GET /api/v1/warranty-tickets/{ticketId} | BE-MISSING | UC-CS-07
  getTicket: (ticketId: number) => http.get<WarrantyTicketDetailDto>(`${TICKETS}/${ticketId}`).then(ticket => ({ ...ticket, requests: ticket.requests.map(fromRow) })),
  // POST /api/v1/rx-orders/{orderId}/warranty-tickets | BE-MISSING | UC-CS-04
  create: (orderId: number) => http.post<WarrantyTicketDetail>(`/rx-orders/${orderId}/warranty-tickets`),
  // DELETE /api/v1/warranty-tickets/{ticketId} | BE-MISSING | UC-CS-07 (chỉ CS; xoá mềm, DR-08)
  /** Soft delete with a reason; refused when the ticket has a request. */
  remove: (ticketId: number, reason: string) => http.delete<void>(`${TICKETS}/${ticketId}`, { data: { reason } }),
}
