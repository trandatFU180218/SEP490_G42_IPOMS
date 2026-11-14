import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  ApprovalRequestFilter, ApprovalRequestPageResponse, ApprovalRequestResponse, ApproveRequest, CreateDiscountRequest, CreateTierRequest, CreditRequestResponse,
  DiscountRequestResponse, RejectRequest,
} from '@/types/finance'

/**
 * Credit requests (raise credit limit, release held order) and approval requests (docs/api-catalog.md § finance). The Sales
 * creates and follows them (UC-SL-12…15); the Accountant / Director decide credit requests, the Director approval requests.
 * `getDiscountRequests` / `getDiscountRequest` read /approval-requests (resource renamed from /discount-requests).
 */
export const approvalRequestApi = {
  // GET /api/v1/credit-requests | BE-MISSING | UC-SL-02, file 00 §6
  getCreditRequests: (filter: ApprovalRequestFilter) => http.get<PageResponse<CreditRequestResponse>>('/credit-requests', { params: filter }),
  // GET /api/v1/credit-requests/{id} | BE-MISSING | UC-SL-13
  getCreditRequest: (id: number) => http.get<CreditRequestResponse>(`/credit-requests/${id}`),
  // POST /api/v1/credit-requests | BE-MISSING | UC-SL-12
  createTierRequest: (body: CreateTierRequest) => http.post<CreditRequestResponse, CreateTierRequest>('/credit-requests', body),
  // GET /api/v1/approval-requests | BE-MISSING | UC-SL-15, UC-SL-14, GBR-SL-32 (theo resource)
  getDiscountRequests: (filter: ApprovalRequestFilter) => http.get<ApprovalRequestPageResponse>('/approval-requests', { params: filter }),
  // GET /api/v1/approval-requests/{id} | BE-MISSING | UC-SL-15
  getDiscountRequest: (id: number) => http.get<DiscountRequestResponse>(`/approval-requests/${id}`),
  // POST /api/v1/approval-requests | BE-MISSING | UC-SL-14, GBR-SL-32
  createDiscountRequest: (body: CreateDiscountRequest) => http.post<DiscountRequestResponse, CreateDiscountRequest>('/approval-requests', body),
  // POST /api/v1/approval-requests/{id}/approve | BE-MISSING | UC-SL-15 (theo resource)
  /** Review Approval Request (Director): 409 when the request is no longer Pending. */
  approveApprovalRequest: (id: number, body: ApproveRequest) => http.post<ApprovalRequestResponse, ApproveRequest>(`/approval-requests/${id}/approve`, body),
  // POST /api/v1/approval-requests/{id}/reject | BE-MISSING | UC-SL-15 (theo resource)
  rejectApprovalRequest: (id: number, body: RejectRequest) => http.post<ApprovalRequestResponse, RejectRequest>(`/approval-requests/${id}/reject`, body),
}
