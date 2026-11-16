import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { BranchFilter, CreateBranchRequest, CreateDealerRequest, DealerFilter, VerifyDealerCodeRequest } from '@/types/dealer'
import { dealerApi } from '../api/dealerApi'
import { toDealerSummaryPage } from '../mappers/dealerMapper'

export function useDealers(filter: DealerFilter) {
  return useQuery({ queryKey: QUERY_KEYS.dealer.list(filter), queryFn: async () => toDealerSummaryPage(await dealerApi.getDealers(filter)), placeholderData: keepPreviousData, staleTime: 0 })
}

export function useDealer(id: number) {
  return useQuery({ queryKey: QUERY_KEYS.dealer.detail(id), queryFn: () => dealerApi.getDealer(id), enabled: id > 0, staleTime: 0 })
}

/** The dealer code is generated when the form opens (GBR-SL-02): never cached. */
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
