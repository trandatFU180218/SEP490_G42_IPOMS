import { apiClient, http } from '@/services/apiClient'
import type { PageParams, PageResponse } from '@/types/api/common'
import { toApprovalRequest, type ApprovalRequestDto } from '../mappers/approvalRequestMapper'
import { toCreditRequest, toCreditRequestPage, type CreditRequestDto } from '../mappers/creditRequestMapper'
import type {
  ApprovalRequestFilter, ApprovalRequestPageResponse, ApprovalRequestResponse, ApproveCreditRequest, ApproveRequest, CreateDiscountRequest, CreateCreditLimitRequest,
  CreditRequestFilter, CreditRequestPageResponse, CreditRequestResponse, DealerDiscountRequestItem, DiscountRequestResponse, RejectRequest,
} from '@/types/finance'

/**
 * Credit requests (raise credit limit, release held order) and approval requests (docs/api-catalog.md § finance). The Sales
 * creates and follows them (UC-SL-12…15); the Accountant / Director decide credit requests, the Director approval requests.
 * `getDiscountRequests` / `getDiscountRequest` read /approval-requests (resource renamed from /discount-requests).
 */
export const approvalRequestApi = {
  // GET /api/v1/credit-requests | KHỚP BE (develop 8d681ef: có closedReason) | UC-AC-05, UC-SL-02, GBR-AC-08, file 00 §6
  getCreditRequests: async (filter: CreditRequestFilter): Promise<CreditRequestPageResponse> =>
    toCreditRequestPage(await http.get<Parameters<typeof toCreditRequestPage>[0]>('/credit-requests', { params: filter })),
  // GET /api/v1/credit-requests/{id} | KHỚP BE (develop 8d681ef: có closedReason) | UC-AC-06, UC-SL-13
  getCreditRequest: async (id: number): Promise<CreditRequestResponse> =>
    toCreditRequest(await http.get<CreditRequestDto | CreditRequestResponse>(`/credit-requests/${id}`)),
  // GET /api/v1/credit-requests/{id}/attachments/{fileId} | KHỚP BE (stream qua BE, cùng phạm vi với GET /credit-requests/{id}; đại lý 403) | UC-AC-06
  getCreditAttachment: async (id: number, fileId: number): Promise<Blob> =>
    (await apiClient.get<Blob>(`/credit-requests/${id}/attachments/${fileId}`, { responseType: 'blob' })).data,
  // POST /api/v1/credit-requests | KHỚP BE (develop 20d264d: CreateCreditLimitRequest; chỉ SALES) | UC-SL-12
  createCreditLimitRequest: async (body: CreateCreditLimitRequest): Promise<CreditRequestResponse> =>
    toCreditRequest(await http.post<CreditRequestDto | CreditRequestResponse, CreateCreditLimitRequest>('/credit-requests', body)),
  // POST /api/v1/credit-requests/{id}/approve | KHỚP BE | UC-AC-07, GBR-AC-04, GBR-AC-08, GBR-CM-20
  /** Review Credit Request (Accountant or Director): 409 when no longer Pending or the order is no longer on hold. */
  approveCreditRequest: async (id: number, body: ApproveCreditRequest): Promise<CreditRequestResponse> =>
    toCreditRequest(await http.post<CreditRequestDto | CreditRequestResponse, ApproveCreditRequest>(`/credit-requests/${id}/approve`, body)),
  // POST /api/v1/credit-requests/{id}/reject | KHỚP BE | UC-AC-07, GBR-AC-08, GBR-CM-20
  rejectCreditRequest: async (id: number, body: RejectRequest): Promise<CreditRequestResponse> =>
    toCreditRequest(await http.post<CreditRequestDto | CreditRequestResponse, RejectRequest>(`/credit-requests/${id}/reject`, body)),
  // GET /api/v1/approval-requests | KHỚP BE | UC-DR-06
  getDiscountRequests: async (filter: ApprovalRequestFilter): Promise<ApprovalRequestPageResponse> => {
    const page = await http.get<Omit<ApprovalRequestPageResponse, 'content'> & {
      content: (ApprovalRequestResponse | ApprovalRequestDto)[]
    }>('/approval-requests', { params: filter })
    return { ...page, content: page.content.map(toApprovalRequest) }
  },
  // GET /api/v1/sales/approval-requests | KHỚP BE | UC-SL-02 tab Requests, GBR-SL-33
  /** Discount requests (dealer discount, new dealer terms, order discount) of a dealer assigned to the Sales, newest first. */
  getDealerDiscountRequests: (dealerId: number, params: PageParams) =>
    http.get<PageResponse<DealerDiscountRequestItem>>('/sales/approval-requests', { params: { dealerId, ...params } }),
  // GET /api/v1/approval-requests/{id} | KHỚP BE | UC-DR-07
  getDiscountRequest: async (id: number) =>
    toApprovalRequest(await http.get<DiscountRequestResponse | ApprovalRequestDto>(`/approval-requests/${id}`)),
  // POST /api/v1/approval-requests | KHỚP BE (develop 20d264d: CreateDealerDiscountRequest; chỉ SALES) | UC-SL-14, GBR-SL-32
  createDiscountRequest: async (body: CreateDiscountRequest) =>
    toApprovalRequest(await http.post<DiscountRequestResponse | ApprovalRequestDto, CreateDiscountRequest>('/approval-requests', body)),
  // POST /api/v1/approval-requests/{id}/approve | KHỚP BE | UC-DR-08
  /** Review Approval Request (Director): 409 when the request is no longer Pending. */
  approveApprovalRequest: async (id: number, body: ApproveRequest) =>
    toApprovalRequest(await http.post<ApprovalRequestResponse | ApprovalRequestDto, ApproveRequest>(`/approval-requests/${id}/approve`, body)),
  // POST /api/v1/approval-requests/{id}/reject | KHỚP BE | UC-DR-08
  rejectApprovalRequest: async (id: number, body: RejectRequest) =>
    toApprovalRequest(await http.post<ApprovalRequestResponse | ApprovalRequestDto, RejectRequest>(`/approval-requests/${id}/reject`, body)),
}
