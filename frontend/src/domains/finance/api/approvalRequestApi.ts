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
  getCreditRequests: (filter: ApprovalRequestFilter) => http.get<PageResponse<CreditRequestResponse>>('/credit-requests', { params: filter }),
  getCreditRequest: (id: number) => http.get<CreditRequestResponse>(`/credit-requests/${id}`),
  createTierRequest: (body: CreateTierRequest) => http.post<CreditRequestResponse, CreateTierRequest>('/credit-requests', body),
  getDiscountRequests: (filter: ApprovalRequestFilter) => http.get<ApprovalRequestPageResponse>('/approval-requests', { params: filter }),
  getDiscountRequest: (id: number) => http.get<DiscountRequestResponse>(`/approval-requests/${id}`),
  createDiscountRequest: (body: CreateDiscountRequest) => http.post<DiscountRequestResponse, CreateDiscountRequest>('/approval-requests', body),
  /** Review Approval Request (Director): 409 when the request is no longer Pending. */
  approveApprovalRequest: (id: number, body: ApproveRequest) => http.post<ApprovalRequestResponse, ApproveRequest>(`/approval-requests/${id}/approve`, body),
  rejectApprovalRequest: (id: number, body: RejectRequest) => http.post<ApprovalRequestResponse, RejectRequest>(`/approval-requests/${id}/reject`, body),
}
