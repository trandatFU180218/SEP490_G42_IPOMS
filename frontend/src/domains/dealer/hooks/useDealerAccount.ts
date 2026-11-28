import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import { accountApi } from '@/domains/account/api/accountApi'
import { approvalRequestApi } from '@/domains/finance/api/approvalRequestApi'
import { paymentApi } from '@/domains/finance/api/paymentApi'
import type { BranchFilter, CreateBranchRequest, CreateDealerRequest, DealerFilter, ReassignSalesRequest, UpdateCreditTermsRequest, VerifyDealerCodeRequest } from '@/types/dealer'
import { dealerApi } from '../api/dealerApi'
import { toDealerSummaryPage } from '../mappers/dealerMapper'

export function useDealers(filter: DealerFilter) {
  return useQuery({ queryKey: QUERY_KEYS.dealer.list(filter), queryFn: async () => toDealerSummaryPage(await dealerApi.getDealers(filter)), placeholderData: keepPreviousData, staleTime: 0 })
}

/** Who created the dealer (Sales only, GET /dealers/{id}/sales-detail); null while BE adds createdBy to GET /dealers/{id}. */
export function useDealerCreator(id: number, enabled = true) {
  return useQuery({ queryKey: [...QUERY_KEYS.dealer.detail(id), 'creator'], queryFn: () => dealerApi.getDealerCreator(id), enabled: enabled && id > 0 })
}

export function useDealer(id: number) {
  return useQuery({ queryKey: QUERY_KEYS.dealer.detail(id), queryFn: () => dealerApi.getDealer(id), enabled: id > 0, staleTime: 0 })
}

/** The dealer code is generated when the form opens (GBR-SL-02): never cached. */
/** UC-DE-01 flow 1.1: the dealer of an exact code (Sales). Empty code → no request; 404 / 409 are shown by the picker. */
export function useDealerByCode(code: string) {
  return useQuery({ queryKey: [...QUERY_KEYS.dealer.all, 'by-code', code.toUpperCase()], queryFn: () => dealerApi.getDealerByCode(code), enabled: code.length > 0, retry: false, staleTime: 0 })
}

export function useDealerCreationDefaults() {
  return useQuery({ queryKey: QUERY_KEYS.dealer.creationDefaults, queryFn: dealerApi.getCreationDefaults, staleTime: 0, gcTime: 0 })
}

export function useCreateDealer() {
  const client = useQueryClient()
  return useMutation({ mutationFn: (body: CreateDealerRequest) => dealerApi.createDealer(body), onSuccess: () => client.invalidateQueries({ queryKey: QUERY_KEYS.dealer.all }) })
}

export function useCreateBranch() {
  const client = useQueryClient()
  return useMutation({ mutationFn: (body: CreateBranchRequest) => dealerApi.createBranch(body), onSuccess: () => client.invalidateQueries({ queryKey: QUERY_KEYS.dealer.all }) })
}

/** Issue a new temporary password (UC-SL-03 step 11.1, UC-SL-04): the dealer head office or one branch, shown once. */
export function useIssueTemporaryPassword() {
  return useMutation({ mutationFn: ({ kind, id }: { kind: 'dealer' | 'branch'; id: number }): Promise<{ temporaryPassword?: string | null }> =>
    kind === 'dealer' ? dealerApi.issueDealerTemporaryPassword(id) : dealerApi.issueBranchTemporaryPassword(id) })
}

export function useBranches(filter: BranchFilter, enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.dealer.branches(filter), queryFn: () => dealerApi.getBranches(filter), placeholderData: keepPreviousData, enabled })
}

export function useBranch(id: number) {
  return useQuery({ queryKey: QUERY_KEYS.dealer.branch(id), queryFn: () => dealerApi.getBranch(id), enabled: id > 0 })
}

export function useBranchOrderSummary(id: number, enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.dealer.branchSummary(id), queryFn: () => dealerApi.getBranchOrderSummary(id), enabled: enabled && id > 0 })
}

/** Figures are calculated at load time (GBR-DE-05, GBR-SL-26); refetch on every visit. */
export function useCreditStatus(dealerId: number | null | undefined) {
  return useQuery({ queryKey: QUERY_KEYS.dealer.credit(dealerId ?? 0), queryFn: () => dealerApi.getCreditStatus(dealerId!), enabled: !!dealerId, staleTime: 0 })
}

/** Verify Dealer Code (AC-14): refreshes every dealer query (list, detail, code to verify). */
export function useVerifyDealerCode(id: number) {
  const client = useQueryClient()
  return useMutation({ mutationFn: (body: VerifyDealerCodeRequest) => dealerApi.verifyCode(id, body), onSuccess: () => client.invalidateQueries({ queryKey: QUERY_KEYS.dealer.all }) })
}

/** Update Dealer Credit Terms (AC-03). */
export function useUpdateCreditTerms(id: number) {
  const client = useQueryClient()
  return useMutation({ mutationFn: (body: UpdateCreditTermsRequest) => dealerApi.updateCreditTerms(id, body), onSuccess: () => client.invalidateQueries({ queryKey: QUERY_KEYS.dealer.all }) })
}

/** Reassign Sales in Charge (AC-04). */
export function useReassignSales(id: number) {
  const client = useQueryClient()
  return useMutation({ mutationFn: (body: ReassignSalesRequest) => dealerApi.reassignSales(id, body), onSuccess: () => client.invalidateQueries({ queryKey: QUERY_KEYS.dealer.all }) })
}

/** Active Sales for the new Sales dropdown (GBR-AC-05). */
export function useActiveSales(enabled: boolean) {
  return useQuery({ queryKey: [...QUERY_KEYS.dealer.all, 'active-sales'], queryFn: () => accountApi.getEmployees({ role: 'SALES', status: 'ACTIVE', page: 0, size: 200 }), enabled })
}

/** Items of the dealer still waiting (MSG-AC-34): payments not reconciled yet and pending credit requests. */
export function useDealerPendingItems(dealerId: number, enabled: boolean) {
  return useQuery({
    queryKey: [...QUERY_KEYS.dealer.all, 'pending-items', dealerId],
    queryFn: async () => {
      const [payments, credits] = await Promise.all([
        paymentApi.getRequests({ dealerId, page: 0, size: 1 }),
        approvalRequestApi.getCreditRequests({ dealerId, status: 'PENDING', page: 0, size: 1 }),
      ])
      const pendingPayments = payments.summary.filter(row => row.status === 'WAITING_EVIDENCE' || row.status === 'EVIDENCE_SUBMITTED').reduce((sum, row) => sum + row.count, 0)
      return { pendingPayments, pendingCredits: credits.totalElements }
    },
    enabled,
  })
}
