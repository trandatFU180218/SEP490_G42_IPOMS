import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import { dealerApi } from '@/domains/dealer/api/dealerApi'
import type { PageParams } from '@/types/api/common'
import type { ApprovalRequestFilter, CreateDiscountRequest, CreateCreditLimitRequest, CreditRequestFilter } from '@/types/finance'
import { approvalRequestApi } from '../api/approvalRequestApi'

export function useCreditRequests(filter: CreditRequestFilter, enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.finance.creditRequests(filter), queryFn: () => approvalRequestApi.getCreditRequests(filter), enabled })
}
export function useCreditRequest(id: number) {
  return useQuery({ queryKey: QUERY_KEYS.finance.creditRequest(id), queryFn: () => approvalRequestApi.getCreditRequest(id), enabled: id > 0 })
}
/** Dealers for the dealer / Sales filters of the Credit Request List (all dealers in scope, by code). */
export function useCreditDealers() {
  const filter = { sort: 'dealerCode' as const, page: 0, size: 200 }
  // Own key: dealer/hooks caches the same request mapped to another shape under QUERY_KEYS.dealer.list.
  return useQuery({ queryKey: [...QUERY_KEYS.finance.all, 'credit-dealers'] as const, queryFn: () => dealerApi.getDealers(filter) })
}
/** Credit figures of the dealer now (column "Now" of the Credit Request Detail); recalculated on every visit. */
export function useDealerCreditNow(dealerId: number | undefined) {
  return useQuery({ queryKey: QUERY_KEYS.dealer.credit(dealerId ?? 0), queryFn: () => dealerApi.getCreditStatus(dealerId!), enabled: !!dealerId, staleTime: 0 })
}
export function useDiscountRequests(filter: ApprovalRequestFilter, enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.finance.discountRequests(filter), queryFn: () => approvalRequestApi.getDiscountRequests(filter), enabled })
}
/** Discount requests on the Requests tab of the Sales dealer detail (UC-SL-02). */
export function useDealerDiscountRequests(dealerId: number, params: PageParams) {
  return useQuery({ queryKey: QUERY_KEYS.finance.dealerDiscountRequests(dealerId, params), queryFn: () => approvalRequestApi.getDealerDiscountRequests(dealerId, params) })
}
export function useDiscountRequest(id: number) {
  return useQuery({ queryKey: QUERY_KEYS.finance.discountRequest(id), queryFn: () => approvalRequestApi.getDiscountRequest(id), enabled: id > 0 })
}

/** Approval Request List / Detail of the Director (same resource as useDiscountRequests). */
export const useApprovalRequests = useDiscountRequests
export const useApprovalRequest = useDiscountRequest

/** Review Approval Request: approve (optional note) or reject (reason required). Refreshes finance, orders and warranty data. */
export function useDecideApproval() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: ({ id, approve, text, version }: { id: number; approve: boolean; text: string; version?: number }) => approve
      ? approvalRequestApi.approveApprovalRequest(id, { note: text.trim() || undefined, version })
      : approvalRequestApi.rejectApprovalRequest(id, { reason: text.trim(), version }),
    onSettled: () => client.invalidateQueries(),
  })
}

/**
 * Review Credit Request (Accountant or Director): approve (optional note; raise → approved limit) or reject (reason
 * required). Refreshes finance, dealer and order data (the held order is released or rejected).
 */
export function useDecideCredit() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: ({ id, approve, text, approvedLimit, version }: { id: number; approve: boolean; text: string; approvedLimit?: number; version?: number }) => approve
      ? approvalRequestApi.approveCreditRequest(id, { note: text.trim() || undefined, approvedLimit, version })
      : approvalRequestApi.rejectCreditRequest(id, { reason: text.trim(), version }),
    onSettled: () => client.invalidateQueries(),
  })
}

/** UC-SL-12 Create Credit Limit Request. */
export function useCreateCreditLimitRequest() {
  const client = useQueryClient()
  return useMutation({ mutationFn: (body: CreateCreditLimitRequest) => approvalRequestApi.createCreditLimitRequest(body), onSuccess: () => client.invalidateQueries({ queryKey: QUERY_KEYS.finance.all }) })
}
export function useCreateDiscountRequest() {
  const client = useQueryClient()
  return useMutation({ mutationFn: (body: CreateDiscountRequest) => approvalRequestApi.createDiscountRequest(body), onSuccess: () => client.invalidateQueries({ queryKey: QUERY_KEYS.finance.all }) })
}
