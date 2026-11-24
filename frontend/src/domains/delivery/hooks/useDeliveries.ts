import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { CreateDeliveryRequest } from '@/types/order'
import { accountApi } from '@/domains/account/api/accountApi'
import { deliveryApi } from '../api/deliveryApi'

export function useSalesStaff(enabled = true) {
  return useQuery({ queryKey: ['delivery', 'sales-staff'] as const, queryFn: () => accountApi.lookupEmployees(), staleTime: 10 * 60_000, enabled })
}

/** A delivery changes the order, its debt (delivered date) and, on success, the warranty tickets. */
function useInvalidate() {
  const client = useQueryClient()
  return () => Promise.all([client.invalidateQueries({ queryKey: QUERY_KEYS.orders.all }), client.invalidateQueries({ queryKey: QUERY_KEYS.dealer.all }),
    client.invalidateQueries({ queryKey: QUERY_KEYS.warranty.all })])
}

export function useCreateDelivery(orderId: number) {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: (body: CreateDeliveryRequest) => deliveryApi.create(orderId, body), onSettled: invalidate })
}

export type DeliveryResult = { kind: 'success'; deliveredAt: string; files: File[] } | { kind: 'fail'; reason: string }
export function useRecordDeliveryResult(deliveryId: number) {
  const invalidate = useInvalidate()
  return useMutation({
    mutationFn: (result: DeliveryResult) => result.kind === 'success'
      ? deliveryApi.recordSuccess(deliveryId, { deliveredAt: result.deliveredAt }, result.files)
      : deliveryApi.recordFail(deliveryId, { reason: result.reason }),
    onSettled: invalidate,
  })
}
