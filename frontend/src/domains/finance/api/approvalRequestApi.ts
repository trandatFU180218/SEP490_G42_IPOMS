import { http } from '@/services/apiClient'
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
  // GET /api/v1/approval-requests | BE-MISSING | UC-DR-06, UC-SL-15
  getDiscountRequests: (filter: ApprovalRequestFilter) => http.get<ApprovalRequestPageResponse>('/approval-requests', { params: filter }),
  // GET /api/v1/approval-requests/{id} | BE-MISSING | UC-DR-07, UC-SL-15
  getDiscountRequest: (id: number) => http.get<DiscountRequestResponse>(`/approval-requests/${id}`),
  // POST /api/v1/approval-requests | BE-MISSING | UC-SL-14, GBR-SL-32
  createDiscountRequest: (body: CreateDiscountRequest) => http.post<DiscountRequestResponse, CreateDiscountRequest>('/approval-requests', body),
  // POST /api/v1/approval-requests/{id}/approve | BE-MISSING | UC-DR-08
  /** Review Approval Request (Director): 409 when the request is no longer Pending. */
  approveApprovalRequest: (id: number, body: ApproveRequest) => http.post<ApprovalRequestResponse, ApproveRequest>(`/approval-requests/${id}/approve`, body),
  // POST /api/v1/approval-requests/{id}/reject | BE-MISSING | UC-DR-08
  rejectApprovalRequest: (id: number, body: RejectRequest) => http.post<ApprovalRequestResponse, RejectRequest>(`/approval-requests/${id}/reject`, body),
}
