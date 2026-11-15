import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import { eyesOfWarrantyEye, warrantyEyeOf } from '@/constants/warrantyRules'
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
const fromRow = ({ eye, ...row }: WarrantyRequestRowDto): WarrantyRequestRow => ({ ...row, defectEyes: eyesOfWarrantyEye(eye) })
const fromDetail = ({ eye, ...row }: WarrantyRequestDetailDto): WarrantyRequestDetail => ({ ...row, defectEyes: eyesOfWarrantyEye(eye) })
const detail = (call: Promise<WarrantyRequestDetailDto>) => call.then(fromDetail)
const toCreate = ({ eyes, ...body }: CreateWarrantyRequest): CreateWarrantyRequestDto => ({ ...body, eye: warrantyEyeOf(eyes) })
const toUpdate = ({ defectEyes, ...body }: UpdateWarrantyRequest): UpdateWarrantyRequestDto => ({ ...body, ...(defectEyes && { eye: warrantyEyeOf(defectEyes) }) })
const TICKETS = '/warranty-tickets'

/**
 * Warranty request endpoints for CS, QC and the Lab Leader (FE only, see docs/api-catalog.md). Every status change is
 * an action endpoint; the server checks the current status and sets the next one. Sample data: services/mock/mockWarranty.ts.
 */
export const warrantyApi = {
  getRequests: ({ processingStatus, requestStatus, ...filter }: WarrantyRequestFilter) =>
    http.get<PageResponse<WarrantyRequestRowDto>>(REQUESTS, {
      params: { ...filter, processingStatus: processingStatus?.join(','), requestStatus: requestStatus?.join(',') },
    }).then(page => ({ ...page, content: page.content.map(fromRow) })),
  getRequest: (requestId: number) => detail(http.get<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}`)),

  // Requester: Sales / Dealer / Branch (UC-SL-11, UC-SL-16). Their detail has no internal QC data (GBR-SL-35).
  createRequest: (body: CreateWarrantyRequest) => detail(http.post<WarrantyRequestDetailDto, CreateWarrantyRequestDto>(REQUESTS, toCreate(body))),
  /** Only the submitting account, only while Submitted (GBR-SL-36). */
  cancelRequest: (requestId: number) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/cancel`)),

  // CS (UC-CS-06, 11, 14)
  accept: (requestId: number) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/accept`)),
  reject: (requestId: number, reason: string) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/reject`, { reason })),
  update: (requestId: number, body: UpdateWarrantyRequest) => detail(http.put<WarrantyRequestDetailDto, UpdateWarrantyRequestDto>(`${REQUESTS}/${requestId}`, toUpdate(body))),
  /** Old lens: the dealer has sent it back / it arrived at the lab (UC-CS-06 7.1 / 7.3). */
  markOldLensSentBack: (requestId: number) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/old-lens/sent-back`)),
  markOldLensReceived: (requestId: number) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/old-lens/received`)),
  /** Records the standard price; the server computes it per eye to rework from the original order. */
  quote: (requestId: number) => detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/quote`)),
  dealerResponse: (requestId: number, response: Exclude<DealerResponse, 'PENDING'>) =>
    detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/dealer-response`, { response })),

  // QC (UC-QC-05): final result → APPROVED_FREE / CHARGEABLE / REJECTED
  verify: (requestId: number, body: QcVerificationRequest) =>
    detail(http.post<WarrantyRequestDetailDto, QcVerificationRequest>(`${REQUESTS}/${requestId}/qc-verification`, body)),
  requestPhysicalLens: (requestId: number, reason: string) =>
    detail(http.post<WarrantyRequestDetailDto>(`${REQUESTS}/${requestId}/request-physical-lens`, { reason })),

  // Lab Leader (UC-LL-12): approve production only; QC has set the result.
  /** Approve for production: original order + JOB, a "<code>-BH" order, or a new chargeable order → IN_PRODUCTION. */
  release: (requestId: number, body: ReleaseWarrantyRequest) =>
    detail(http.post<WarrantyRequestDetailDto, ReleaseWarrantyRequest>(`${REQUESTS}/${requestId}/release`, body)),
}

/** Warranty tickets (UC-CS-04, 05, 07). One non-deleted ticket per delivered order. */
export const warrantyTicketApi = {
  getTickets: (filter: WarrantyTicketFilter) => http.get<PageResponse<WarrantyTicketRow>>(TICKETS, { params: filter }),
  getTicket: (ticketId: number) => http.get<WarrantyTicketDetailDto>(`${TICKETS}/${ticketId}`).then(ticket => ({ ...ticket, requests: ticket.requests.map(fromRow) })),
  create: (orderId: number) => http.post<WarrantyTicketDetail>(`/rx-orders/${orderId}/warranty-tickets`),
  /** Soft delete with a reason; refused when the ticket has a request. */
  remove: (ticketId: number, reason: string) => http.delete<void>(`${TICKETS}/${ticketId}`, { data: { reason } }),
}
