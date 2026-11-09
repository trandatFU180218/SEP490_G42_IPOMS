import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { LabDecisionRequest, ReleaseWarrantyRequest, WarrantyRequestFilter } from '@/types/warranty'
import { warrantyApi } from '../api/warrantyApi'

export function useWarrantyRequests(filter: WarrantyRequestFilter) {
  return useQuery({ queryKey: QUERY_KEYS.warranty.requests(filter), queryFn: () => warrantyApi.getRequests(filter), placeholderData: keepPreviousData })
}

export function useWarrantyRequest(requestId: number | null) {
  return useQuery({
    queryKey: QUERY_KEYS.warranty.detail(requestId ?? 0),
    queryFn: () => warrantyApi.getRequest(requestId as number),
    enabled: requestId !== null,
  })
}

/**
 * Lists and the detail are refreshed after success and after a failure too: a 409 means the request changed
 * in the meantime (e.g. decided by someone else), so the screen should show the current state.
 */
export function useLabDecision() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ requestId, ...body }: LabDecisionRequest & { requestId: number }) => warrantyApi.decide(requestId, body),
    onSettled: () => queryClient.invalidateQueries({ queryKey: QUERY_KEYS.warranty.all }),
  })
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
