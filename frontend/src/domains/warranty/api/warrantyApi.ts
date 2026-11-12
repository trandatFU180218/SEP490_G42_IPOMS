import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  CreateWarrantyRequest,
  DealerResponse,
  LabDecisionRequest,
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
const TICKETS = '/warranty-tickets'

/**
 * Warranty request endpoints for CS, QC and the Lab Leader (FE only, see docs/api-catalog.md). Every status change is
 * an action endpoint; the server checks the current status and sets the next one. Sample data: services/mock/mockWarranty.ts.
 */
export const warrantyApi = {
  getRequests: ({ processingStatus, requestStatus, ...filter }: WarrantyRequestFilter) =>
    http.get<PageResponse<WarrantyRequestRow>>(REQUESTS, {
      params: { ...filter, processingStatus: processingStatus?.join(','), requestStatus: requestStatus?.join(',') },
    }),
  getRequest: (requestId: number) => http.get<WarrantyRequestDetail>(`${REQUESTS}/${requestId}`),

  // Requester: Sales / Dealer / Branch (UC-SL-11, UC-SL-16). Their detail has no internal QC data (GBR-SL-35).
  createRequest: (body: CreateWarrantyRequest) => http.post<WarrantyRequestDetail, CreateWarrantyRequest>(REQUESTS, body),
  /** Only the submitting account, only while Submitted (GBR-SL-36). */
  cancelRequest: (requestId: number) => http.post<WarrantyRequestDetail>(`${REQUESTS}/${requestId}/cancel`),

  // CS (UC-CS-06, 11, 14)
  accept: (requestId: number) => http.post<WarrantyRequestDetail>(`${REQUESTS}/${requestId}/accept`),
  reject: (requestId: number, reason: string) => http.post<WarrantyRequestDetail>(`${REQUESTS}/${requestId}/reject`, { reason }),
  update: (requestId: number, body: UpdateWarrantyRequest) => http.put<WarrantyRequestDetail, UpdateWarrantyRequest>(`${REQUESTS}/${requestId}`, body),
  /** Old lens: the dealer has sent it back / it arrived at the lab (UC-CS-06 7.1 / 7.3). */
  markOldLensSentBack: (requestId: number) => http.post<WarrantyRequestDetail>(`${REQUESTS}/${requestId}/old-lens/sent-back`),
  markOldLensReceived: (requestId: number) => http.post<WarrantyRequestDetail>(`${REQUESTS}/${requestId}/old-lens/received`),
  /** Records the standard price; the server computes it per eye to rework from the original order. */
  quote: (requestId: number) => http.post<WarrantyRequestDetail>(`${REQUESTS}/${requestId}/quote`),
  dealerResponse: (requestId: number, response: Exclude<DealerResponse, 'PENDING'>) =>
    http.post<WarrantyRequestDetail>(`${REQUESTS}/${requestId}/dealer-response`, { response }),

  // QC (UC-QC-05)
  verify: (requestId: number, body: QcVerificationRequest) =>
    http.post<WarrantyRequestDetail, QcVerificationRequest>(`${REQUESTS}/${requestId}/qc-verification`, body),
  requestPhysicalLens: (requestId: number, reason: string) =>
    http.post<WarrantyRequestDetail>(`${REQUESTS}/${requestId}/request-physical-lens`, { reason }),

  // Lab Leader (UC-LL-12)
  /** Final decision: Free of charge / Chargeable / Rejected. The server sets the processing status. */
  decide: (requestId: number, body: LabDecisionRequest) =>
    http.post<WarrantyRequestDetail, LabDecisionRequest>(`${REQUESTS}/${requestId}/lab-decision`, body),
  /** Release for Production: original order + JOB, a "<code>-BH" order, or a new chargeable order. */
  release: (requestId: number, body: ReleaseWarrantyRequest) =>
    http.post<WarrantyRequestDetail, ReleaseWarrantyRequest>(`${REQUESTS}/${requestId}/release`, body),
}

/** Warranty tickets (UC-CS-04, 05, 07). One non-deleted ticket per delivered order. */
export const warrantyTicketApi = {
  getTickets: (filter: WarrantyTicketFilter) => http.get<PageResponse<WarrantyTicketRow>>(TICKETS, { params: filter }),
  getTicket: (ticketId: number) => http.get<WarrantyTicketDetail>(`${TICKETS}/${ticketId}`),
  create: (orderId: number) => http.post<WarrantyTicketDetail>(`/rx-orders/${orderId}/warranty-tickets`),
  /** Soft delete with a reason; refused when the ticket has a request. */
  remove: (ticketId: number, reason: string) => http.delete<void>(`${TICKETS}/${ticketId}`, { data: { reason } }),
}
