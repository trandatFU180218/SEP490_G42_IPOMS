import { http } from '@/services/apiClient'
import type { BranchOptionResponse, DealerResponse, PageResponse } from '@/types/api'
import type {
  BranchFilter, BranchOrderSummaryResponse, BranchResponse, CreateBranchRequest, CreateDealerRequest, CreatedAccountResponse, CreditStatusResponse,
  DealerCreationDefaults, DealerDetailResponse, DealerFilter, ReassignSalesRequest, UpdateCreditTermsRequest, VerifyDealerCodeRequest,
} from '@/types/dealer'

/**
 * Dealers and branches (docs/api-catalog.md § dealer). Scope is enforced by the server: a dealer account sees its own
 * dealer (Head Office only, GBR-DE-04), the Sales sees the dealers assigned to them (GBR-SL-01), the Accountant and the
 * Director see every dealer.
 */
export const dealerApi = {
  // GET /api/v1/dealers | BE THIẾU FIELD: codeStatus,contactPerson,phone,branchCount,status,salesEmployeeId,salesName,creditLimit,paymentTermDays,currentDebt,openOrders,creditUsed,availableCredit,prepayment,pendingPayments,overdueCount,overdueAmount,creditStatus; filter creditStatus,codeStatus,salesEmployeeId,sort | UC-SL-01, UC-SL-05, file 00 §6
  /** Assigned dealers (UC-SL-01) and dealer debt list (UC-SL-05): same rows, debt figures calculated at load time. */
  getDealers: (filter: DealerFilter) => http.get<PageResponse<DealerResponse>>('/dealers', { params: filter }),
  // GET /api/v1/dealers/me | BE THIẾU FIELD: salesName,address | UC-DE-01, GBR-CM-11
  /** Dealer of the signed-in dealer / branch account (order header, GBR-CM-11). */
  getMyDealer: () => http.get<DealerResponse>('/dealers/me'),
  // GET /api/v1/dealers/{dealerId}/branches | BE THIẾU FIELD: branchCode,address | UC-DE-01, GBR-CM-11
  /** ACTIVE branches of a dealer, by code (order form dropdown); a Branch account gets its own branch only. */
  getDealerBranches: (dealerId: number) => http.get<BranchOptionResponse[]>(`/dealers/${dealerId}/branches`),
  // GET /api/v1/dealers/{id} | BE-MISSING | UC-SL-02, file 00 §6
  getDealer: (id: number) => http.get<DealerDetailResponse>(`/dealers/${id}`),
  // GET /api/v1/dealers/creation-defaults | BE-MISSING | UC-SL-03, GBR-SL-02, file 00 §6, UC-SL-12
  /** Provisional dealer code, default credit limit and maximum discount for the Create Dealer form (UC-SL-03). */
  getCreationDefaults: () => http.get<DealerCreationDefaults>('/dealers/creation-defaults'),
  // POST /api/v1/dealers/{id}/verify-code | BE-MISSING | UC-AC-14, GBR-AC-14
  /** AC-14: replace the provisional TMP code with the official one (Accountant); written to the history / audit (GBR-AC-13). */
  verifyCode: (id: number, body: VerifyDealerCodeRequest) => http.post<DealerDetailResponse, VerifyDealerCodeRequest>(`/dealers/${id}/verify-code`, body),
  // PUT /api/v1/dealers/{id}/credit-terms | BE-MISSING | UC-AC-03, GBR-AC-04
  /** AC-03: new credit limit and/or payment term of an Active dealer, with a reason; history / audit (GBR-AC-13). */
  updateCreditTerms: (id: number, body: UpdateCreditTermsRequest) => http.put<DealerDetailResponse, UpdateCreditTermsRequest>(`/dealers/${id}/credit-terms`, body),
  // POST /api/v1/dealers/{id}/sales-assignment | BE-MISSING | UC-AC-04, GBR-AC-05
  /** AC-04: close the current sales_assignment and open one for the new Sales at the same moment. */
  reassignSales: (id: number, body: ReassignSalesRequest) => http.post<DealerDetailResponse, ReassignSalesRequest>(`/dealers/${id}/sales-assignment`, body),
  // POST /api/v1/dealers | BE-MISSING | UC-SL-03, GBR-SL-08
  createDealer: (body: CreateDealerRequest) => http.post<CreatedAccountResponse<DealerDetailResponse>, CreateDealerRequest>('/dealers', body),

  // GET /api/v1/branches | BE-MISSING | UC-DE-06, GBR-DE-06, GBR-DE-04, UC-SL-02
  /** Branches: of the logged-in dealer (UC-DE-06), or of one assigned dealer for the Sales (`dealerId`, UC-SL-02). */
  getBranches: (filter: BranchFilter) => http.get<PageResponse<BranchResponse>>('/branches', { params: filter }),
  // GET /api/v1/branches/{id} | BE-MISSING | UC-DE-07
  getBranch: (id: number) => http.get<BranchResponse>(`/branches/${id}`),
  // GET /api/v1/branches/{id}/order-summary | BE-MISSING | UC-DE-07, GBR-DE-07, GBR-CM-25, file 00 §6
  getBranchOrderSummary: (id: number) => http.get<BranchOrderSummaryResponse>(`/branches/${id}/order-summary`),
  // POST /api/v1/branches | BE-MISSING | UC-SL-04
  createBranch: (body: CreateBranchRequest) => http.post<CreatedAccountResponse<BranchResponse>, CreateBranchRequest>('/branches', body),

  // GET /api/v1/dealers/{dealerId}/credit-status | BE-MISSING | UC-DE-05, file 00 §6
  /** UC-DE-05 for the dealer; staff roles also receive the debt breakdown of the current period (UC-SL-06). */
  getCreditStatus: (dealerId: number) => http.get<CreditStatusResponse>(`/dealers/${dealerId}/credit-status`),
}
