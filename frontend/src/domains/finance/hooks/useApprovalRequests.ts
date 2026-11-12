import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { ApprovalRequestFilter, CreateDiscountRequest, CreateTierRequest } from '@/types/finance'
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

export function useCreateTierRequest() {
  const client = useQueryClient()
  return useMutation({ mutationFn: (body: CreateTierRequest) => approvalRequestApi.createTierRequest(body), onSuccess: () => client.invalidateQueries({ queryKey: QUERY_KEYS.finance.all }) })
}
export function useCreateDiscountRequest() {
  const client = useQueryClient()
  return useMutation({ mutationFn: (body: CreateDiscountRequest) => approvalRequestApi.createDiscountRequest(body), onSuccess: () => client.invalidateQueries({ queryKey: QUERY_KEYS.finance.all }) })
}
