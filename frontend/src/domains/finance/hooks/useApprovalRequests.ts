import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { ApprovalRequestFilter, CreateDiscountRequest, CreateCreditLimitRequest } from '@/types/finance'
import { approvalRequestApi } from '../api/approvalRequestApi'

export function useCreditRequests(filter: ApprovalRequestFilter, enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.finance.creditRequests(filter), queryFn: () => approvalRequestApi.getCreditRequests(filter), enabled })
}
export function useCreditRequest(id: number) {
  return useQuery({ queryKey: QUERY_KEYS.finance.creditRequest(id), queryFn: () => approvalRequestApi.getCreditRequest(id), enabled: id > 0 })
}
export function useDiscountRequests(filter: ApprovalRequestFilter, enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.finance.discountRequests(filter), queryFn: () => approvalRequestApi.getDiscountRequests(filter), enabled })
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

/** UC-SL-12 Create Credit Limit Request. */
export function useCreateCreditLimitRequest() {
  const client = useQueryClient()
  return useMutation({ mutationFn: (body: CreateCreditLimitRequest) => approvalRequestApi.createCreditLimitRequest(body), onSuccess: () => client.invalidateQueries({ queryKey: QUERY_KEYS.finance.all }) })
}
export function useCreateDiscountRequest() {
  const client = useQueryClient()
  return useMutation({ mutationFn: (body: CreateDiscountRequest) => approvalRequestApi.createDiscountRequest(body), onSuccess: () => client.invalidateQueries({ queryKey: QUERY_KEYS.finance.all }) })
}
