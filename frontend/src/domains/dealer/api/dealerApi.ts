import { http } from '@/services/apiClient'
import { toCreditStatus, toDealerDetail, type CreditStatusDto, type DealerDetailDto } from '../mappers/dealerMapper'
import type { BranchOptionResponse, DealerResponse, PageResponse } from '@/types/api'
import type {
  BranchFilter, BranchOrderSummaryResponse, BranchResponse, CreateBranchRequest, CreateDealerRequest, CreatedAccountResponse, CreditStatusResponse,
  DealerCreated, DealerCreationDefaults, DealerDetailResponse, DealerFilter, ReassignSalesRequest, UpdateCreditTermsRequest, VerifyDealerCodeRequest,
} from '@/types/dealer'

/**
 * Dealers and branches (docs/api-catalog.md § dealer). Scope is enforced by the server: a dealer account sees its own
 * dealer (Head Office only, GBR-DE-04), the Sales sees the dealers assigned to them (GBR-SL-01), the Accountant and the
 * Director see every dealer.
 */
export const dealerApi = {
  // GET /api/v1/dealers | KHỚP BE | UC-SL-01, UC-SL-05
  /** Assigned dealers (UC-SL-01) and dealer debt list (UC-SL-05): same rows, debt figures calculated at load time. */
  getDealers: (filter: DealerFilter) => http.get<PageResponse<DealerResponse>>('/dealers', { params: filter }),
  // GET /api/v1/dealers/me | KHỚP BE (DealerResponse có salesName, address) | UC-DE-01, GBR-CM-11
  /** Dealer of the signed-in dealer / branch account (order header, GBR-CM-11). */
  getMyDealer: () => http.get<DealerResponse>('/dealers/me'),
  // GET /api/v1/dealers/{dealerId}/branches | KHỚP BE (develop 20d264d: BranchResponse có branchCode, address) | UC-DE-01, GBR-CM-11
  /** ACTIVE branches of a dealer, by code (order form dropdown); a Branch account gets its own branch only. */
  getDealerBranches: (dealerId: number) => http.get<BranchOptionResponse[]>(`/dealers/${dealerId}/branches`),
  // GET /api/v1/dealers/{id} | KHỚP BE | UC-SL-02
  getDealer: (id: number) => http.get<DealerDetailDto>(`/dealers/${id}`).then(toDealerDetail),
  // GET /api/v1/dealers/{id}/sales-detail | KHỚP BE (chỉ SALES; DealerDetailResponse: id, dealerCode, dealerName, …, createdBy, createdAt) | UC-SL-02
  /** Only for "Created by" of the Sales dealer detail: GET /dealers/{id} has no createdBy (be-missing mục 36). */
  getDealerCreator: async (id: number): Promise<{ createdBy: string | null; createdAt: string | null }> => {
    const dto = await http.get<{ createdBy?: string | null; createdAt?: string | null }>(`/dealers/${id}/sales-detail`)
    return { createdBy: dto.createdBy ?? null, createdAt: dto.createdAt ?? null }
  },
  // GET /api/v1/dealers/by-code?dealerCode= | KHỚP BE (develop 3ca57b3; chỉ SALES; mã khớp chính xác, không phân biệt hoa thường; ngoài phạm vi → 404, không Active → 409 DEALER_STATUS_NOT_ALLOWED) | UC-DE-01 luồng 1.1
  /** Sales creating an order on behalf of a dealer: the full dealer code typed in step 1 finds that one dealer. */
  getDealerByCode: (dealerCode: string) => http.get<DealerDetailDto>('/dealers/by-code', { params: { dealerCode } }).then(toDealerDetail),
  // GET /api/v1/dealers/creation-defaults | KHỚP BE (develop 20d264d, chỉ SALES) | UC-SL-03, GBR-SL-02, file 00 §6, UC-SL-12
  /** Provisional dealer code, default credit limit and maximum discount for the Create Dealer form (UC-SL-03). */
  getCreationDefaults: () => http.get<DealerCreationDefaults>('/dealers/creation-defaults'),
  // PUT /api/v1/dealers/{id}/verify-code | KHỚP BE | UC-AC-14, GBR-AC-14
  /** AC-14: replace the provisional TMP code with the official one (Accountant); written to the history / audit (GBR-AC-13). */
  verifyCode: (id: number, body: VerifyDealerCodeRequest) => http.put<DealerDetailResponse, VerifyDealerCodeRequest>(`/dealers/${id}/verify-code`, body),
  // PUT /api/v1/dealers/{id}/credit-terms | KHỚP BE | UC-AC-03, GBR-AC-04
  /** AC-03: new credit limit and/or payment term of an Active dealer, with a reason; history / audit (GBR-AC-13). */
  updateCreditTerms: (id: number, body: UpdateCreditTermsRequest) => http.put<DealerDetailDto, UpdateCreditTermsRequest>(`/dealers/${id}/credit-terms`, body).then(toDealerDetail),
  // POST /api/v1/dealers/{id}/sales-assignment | KHỚP BE (BE trả DealerResponse, đọc qua toDealerDetail như credit-terms) | UC-AC-04, GBR-AC-05
  /** AC-04: close the current sales_assignment and open one for the new Sales at the same moment. */
  reassignSales: (id: number, body: ReassignSalesRequest) =>
    http.post<DealerDetailDto, ReassignSalesRequest>(`/dealers/${id}/sales-assignment`, body).then(toDealerDetail),
  // POST /api/v1/dealers | KHỚP BE (develop c3eb4d4: record = DealerCreatedResponse; trùng mã số thuế / SĐT / email → 409 SIMILAR_DEALER chặn tạo, lỗi theo từng ô, message = mã đại lý đã có; temporaryPassword từ develop 3a0b706, null khi đại lý chờ duyệt) | UC-SL-03, GBR-SL-08
  createDealer: (body: CreateDealerRequest) => http.post<CreatedAccountResponse<DealerCreated>, CreateDealerRequest>('/dealers', body),
  // POST /api/v1/dealers/{id}/temporary-password | KHỚP BE (develop 3a0b706; chỉ SALES, đại lý Active được giao; tài khoản chưa đổi mật khẩu lần đầu, không thì 409 DEALER_STATUS_NOT_ALLOWED) | UC-SL-03 bước 11.1
  /** New temporary password of the head-office account, shown once (nhóm chốt 25/11: no e-mail); also after the Director approves a pending dealer. */
  issueDealerTemporaryPassword: (id: number) => http.post<CreatedAccountResponse<DealerCreated>>(`/dealers/${id}/temporary-password`),

  // GET /api/v1/branches | KHỚP BE (develop 20d264d: BranchListItemResponse; DEALER, SALES) | UC-DE-06, GBR-DE-06, GBR-DE-04, UC-SL-02
  /** Branches: of the logged-in dealer (UC-DE-06), or of one assigned dealer for the Sales (`dealerId`, UC-SL-02). */
  getBranches: (filter: BranchFilter) => http.get<PageResponse<BranchResponse>>('/branches', { params: filter }),
  // GET /api/v1/branches/{id} | KHỚP BE (develop 20d264d; chỉ DEALER) | UC-DE-07
  getBranch: (id: number) => http.get<BranchResponse>(`/branches/${id}`),
  // GET /api/v1/branches/{id}/order-summary | KHỚP BE (develop 20d264d; chỉ DEALER) | UC-DE-07, GBR-DE-07, GBR-CM-25, file 00 §6
  getBranchOrderSummary: (id: number) => http.get<BranchOrderSummaryResponse>(`/branches/${id}/order-summary`),
  // POST /api/v1/branches | KHỚP BE (develop 20d264d; chỉ SALES; temporaryPassword từ develop 3a0b706, null khi đại lý chờ duyệt) | UC-SL-04
  createBranch: (body: CreateBranchRequest) => http.post<CreatedAccountResponse<BranchResponse>, CreateBranchRequest>('/branches', body),
  // POST /api/v1/branches/{id}/temporary-password | KHỚP BE (develop 3a0b706; chỉ SALES; điều kiện như đại lý) | UC-SL-04
  issueBranchTemporaryPassword: (id: number) => http.post<CreatedAccountResponse<BranchResponse>>(`/branches/${id}/temporary-password`),

  // GET /api/v1/dealers/{dealerId}/credit-status | KHỚP BE (develop 20d264d; breakdown qua toCreditStatus; allocatedAt từ develop 4d51b7d) | UC-DE-05, file 00 §6
  /** UC-DE-05 for the dealer; staff roles also receive the debt breakdown of the current period (UC-SL-06). */
  getCreditStatus: async (dealerId: number): Promise<CreditStatusResponse> => toCreditStatus(await http.get<CreditStatusDto>(`/dealers/${dealerId}/credit-status`)),
}
