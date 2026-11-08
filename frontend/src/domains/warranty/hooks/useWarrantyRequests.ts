import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { ReleaseWarrantyRequest, WarrantyDecisionRequest, WarrantyRequestFilter } from '@/types/warranty'
import { warrantyApi } from '../api/warrantyApi'

export function useWarrantyRequests(filter: WarrantyRequestFilter) {
  return useQuery({ queryKey: QUERY_KEYS.warranty.requests(filter), queryFn: () => warrantyApi.getRequests(filter), placeholderData: keepPreviousData })
}

/** Release creates a JOB (and maybe a "-BH" order), so production and order lists are refreshed too. */
export function useReleaseWarranty() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ requestId, ...body }: ReleaseWarrantyRequest & { requestId: number }) => warrantyApi.release(requestId, body),
    onSettled: () => Promise.all([
      queryClient.invalidateQueries({ queryKey: QUERY_KEYS.warranty.all }),
      queryClient.invalidateQueries({ queryKey: QUERY_KEYS.production.all }),
      queryClient.invalidateQueries({ queryKey: QUERY_KEYS.orders.all }),
    ]),
  })
}

export function useDecideWarranty() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ requestId, ...body }: WarrantyDecisionRequest & { requestId: number }) => warrantyApi.decide(requestId, body),
    onSettled: () => queryClient.invalidateQueries({ queryKey: QUERY_KEYS.warranty.all }),
  })
}
