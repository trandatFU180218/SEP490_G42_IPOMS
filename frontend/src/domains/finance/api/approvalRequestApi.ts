import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  ApprovalRequestFilter, CreateDiscountRequest, CreateTierRequest, CreditRequestResponse, DiscountRequestResponse,
} from '@/types/finance'

/**
 * Credit requests (raise tier, release held order) and discount requests (docs/api-catalog.md § finance). The Sales
 * creates and follows them (UC-SL-12…15); the Accountant and the Director decide them (UC-AC-06…08, UC-DR).
 */
export const approvalRequestApi = {
  getCreditRequests: (filter: ApprovalRequestFilter) => http.get<PageResponse<CreditRequestResponse>>('/credit-requests', { params: filter }),
  getCreditRequest: (id: number) => http.get<CreditRequestResponse>(`/credit-requests/${id}`),
  createTierRequest: (body: CreateTierRequest) => http.post<CreditRequestResponse, CreateTierRequest>('/credit-requests', body),
  getDiscountRequests: (filter: ApprovalRequestFilter) => http.get<PageResponse<DiscountRequestResponse>>('/approval-requests', { params: filter }),
  getDiscountRequest: (id: number) => http.get<DiscountRequestResponse>(`/approval-requests/${id}`),
  createDiscountRequest: (body: CreateDiscountRequest) => http.post<DiscountRequestResponse, CreateDiscountRequest>('/approval-requests', body),
}
