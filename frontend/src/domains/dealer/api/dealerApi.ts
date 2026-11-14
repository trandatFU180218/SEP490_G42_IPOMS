import { http } from '@/services/apiClient'
import type { BranchOptionResponse, DealerResponse, PageResponse } from '@/types/api'
import type {
  BranchFilter, BranchOrderSummaryResponse, BranchResponse, CreateBranchRequest, CreateDealerRequest, CreatedAccountResponse, CreditStatusResponse,
  DealerCreationDefaults, DealerDetailResponse, DealerFilter, DealerTier,
} from '@/types/dealer'

/**
 * Dealers and branches (docs/api-catalog.md § dealer). Scope is enforced by the server: a dealer account sees its own
 * dealer (Head Office only, GBR-DE-04), the Sales sees the dealers assigned to them (GBR-SL-01), the Accountant and the
 * Director see every dealer.
 */
export const dealerApi = {
  /** Assigned dealers (UC-SL-01) and dealer debt list (UC-SL-05): same rows, debt figures calculated at load time. */
  getDealers: (filter: DealerFilter) => http.get<PageResponse<DealerResponse>>('/dealers', { params: filter }),
  /** Dealer of the signed-in dealer / branch account (order header, GBR-CM-11). */
  getMyDealer: () => http.get<DealerResponse>('/dealers/me'),
  /** ACTIVE branches of a dealer, by code (order form dropdown); a Branch account gets its own branch only. */
  getDealerBranches: (dealerId: number) => http.get<BranchOptionResponse[]>(`/dealers/${dealerId}/branches`),
  getDealer: (id: number) => http.get<DealerDetailResponse>(`/dealers/${id}`),
  /** Provisional dealer code, default tier and maximum discount for the Create Dealer form (UC-SL-03). */
  getCreationDefaults: () => http.get<DealerCreationDefaults>('/dealers/creation-defaults'),
  createDealer: (body: CreateDealerRequest) => http.post<CreatedAccountResponse<DealerDetailResponse>, CreateDealerRequest>('/dealers', body),
  getTiers: () => http.get<DealerTier[]>('/catalog/dealer-tiers'),

  /** Branches: of the logged-in dealer (UC-DE-06), or of one assigned dealer for the Sales (`dealerId`, UC-SL-02). */
  getBranches: (filter: BranchFilter) => http.get<PageResponse<BranchResponse>>('/branches', { params: filter }),
  getBranch: (id: number) => http.get<BranchResponse>(`/branches/${id}`),
  getBranchOrderSummary: (id: number) => http.get<BranchOrderSummaryResponse>(`/branches/${id}/order-summary`),
  createBranch: (body: CreateBranchRequest) => http.post<CreatedAccountResponse<BranchResponse>, CreateBranchRequest>('/branches', body),

  /** UC-DE-05 for the dealer; staff roles also receive the debt breakdown of the current period (UC-SL-06). */
  getCreditStatus: (dealerId: number) => http.get<CreditStatusResponse>(`/dealers/${dealerId}/credit-status`),
}
