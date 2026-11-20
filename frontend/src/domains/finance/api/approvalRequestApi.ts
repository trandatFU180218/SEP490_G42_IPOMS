import { http } from '@/services/apiClient'
import { toApprovalRequest, type ApprovalRequestDto } from '../mappers/approvalRequestMapper'
import type {
  ApprovalRequestFilter, ApprovalRequestPageResponse, ApprovalRequestResponse, ApproveCreditRequest, ApproveRequest, CreateDiscountRequest, CreateCreditLimitRequest,
  CreditRequestFilter, CreditRequestPageResponse, CreditRequestResponse, DiscountRequestResponse, RejectRequest,
} from '@/types/finance'

/**
 * Credit requests (raise credit limit, release held order) and approval requests (docs/api-catalog.md § finance). The Sales
 * creates and follows them (UC-SL-12…15); the Accountant / Director decide credit requests, the Director approval requests.
 * `getDiscountRequests` / `getDiscountRequest` read /approval-requests (resource renamed from /discount-requests).
 */
export const approvalRequestApi = {
  // GET /api/v1/credit-requests | BE-MISSING | UC-AC-06, UC-SL-02, GBR-AC-08, file 00 §6
  getCreditRequests: (filter: CreditRequestFilter) => http.get<CreditRequestPageResponse>('/credit-requests', { params: filter }),
  // GET /api/v1/credit-requests/{id} | BE-MISSING | UC-AC-07, UC-SL-13
  getCreditRequest: (id: number) => http.get<CreditRequestResponse>(`/credit-requests/${id}`),
  // POST /api/v1/credit-requests | BE-MISSING | UC-SL-12
  createCreditLimitRequest: (body: CreateCreditLimitRequest) => http.post<CreditRequestResponse, CreateCreditLimitRequest>('/credit-requests', body),
  // POST /api/v1/credit-requests/{id}/approve | BE-MISSING | UC-AC-08, GBR-AC-04, GBR-AC-08, GBR-CM-20
  /** Review Credit Request (Accountant or Director): 409 when no longer Pending or the order is no longer on hold. */
  approveCreditRequest: (id: number, body: ApproveCreditRequest) => http.post<CreditRequestResponse, ApproveCreditRequest>(`/credit-requests/${id}/approve`, body),
  // POST /api/v1/credit-requests/{id}/reject | BE-MISSING | UC-AC-08, GBR-AC-08, GBR-CM-20
  rejectCreditRequest: (id: number, body: RejectRequest) => http.post<CreditRequestResponse, RejectRequest>(`/credit-requests/${id}/reject`, body),
  // GET /api/v1/approval-requests | KHỚP BE | UC-DR-06
  getDiscountRequests: async (filter: ApprovalRequestFilter): Promise<ApprovalRequestPageResponse> => {
    const page = await http.get<Omit<ApprovalRequestPageResponse, 'content'> & {
      content: (ApprovalRequestResponse | ApprovalRequestDto)[]
    }>('/approval-requests', { params: filter })
    return { ...page, content: page.content.map(toApprovalRequest) }
  },
  // GET /api/v1/approval-requests/{id} | KHỚP BE | UC-DR-07
  getDiscountRequest: async (id: number) =>
    toApprovalRequest(await http.get<DiscountRequestResponse | ApprovalRequestDto>(`/approval-requests/${id}`)),
  // POST /api/v1/approval-requests | BE-MISSING | UC-SL-14, GBR-SL-32
  createDiscountRequest: (body: CreateDiscountRequest) => http.post<DiscountRequestResponse, CreateDiscountRequest>('/approval-requests', body),
  // POST /api/v1/approval-requests/{id}/approve | KHỚP BE | UC-DR-08
  /** Review Approval Request (Director): 409 when the request is no longer Pending. */
  approveApprovalRequest: async (id: number, body: ApproveRequest) =>
    toApprovalRequest(await http.post<ApprovalRequestResponse | ApprovalRequestDto, ApproveRequest>(`/approval-requests/${id}/approve`, body)),
  // POST /api/v1/approval-requests/{id}/reject | KHỚP BE | UC-DR-08
  rejectApprovalRequest: async (id: number, body: RejectRequest) =>
    toApprovalRequest(await http.post<ApprovalRequestResponse | ApprovalRequestDto, RejectRequest>(`/approval-requests/${id}/reject`, body)),
}
