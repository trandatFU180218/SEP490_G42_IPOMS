import { useMutation, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { LabReasonRequest, SaveProductionSetupRequest, WaitingBlankRequest } from '@/types/production'
import { productionApi } from '../api/productionApi'

/** Every Lab action changes order state, so the whole production group and the order lists are refreshed. */
function useInvalidateOrders() {
  const queryClient = useQueryClient()
  return () => Promise.all([
    queryClient.invalidateQueries({ queryKey: QUERY_KEYS.production.all }),
    queryClient.invalidateQueries({ queryKey: QUERY_KEYS.orders.all }),
  ])
}

export function useSaveSetup(orderId: number) {
  const invalidate = useInvalidateOrders()
  return useMutation({
    mutationFn: (body: SaveProductionSetupRequest) => productionApi.saveSetup(orderId, body),
    onSuccess: invalidate,
  })
}

export function useReleaseSetup(orderId: number) {
  const invalidate = useInvalidateOrders()
  return useMutation({
    mutationFn: (body: SaveProductionSetupRequest) => productionApi.release(orderId, body),
    onSuccess: invalidate,
  })
}

export function useRecordWaitingBlank() {
  const invalidate = useInvalidateOrders()
  return useMutation({
    mutationFn: ({ orderId, ...body }: WaitingBlankRequest & { orderId: number }) => productionApi.recordWaitingBlank(orderId, body),
    onSuccess: invalidate,
  })
}

export function useReportCannotProduce() {
  const invalidate = useInvalidateOrders()
  return useMutation({
    mutationFn: ({ orderId, ...body }: LabReasonRequest & { orderId: number }) => productionApi.reportCannotProduce(orderId, body),
    onSuccess: invalidate,
  })
}

export function useCancelOrder() {
  const invalidate = useInvalidateOrders()
  return useMutation({
    mutationFn: ({ orderId, ...body }: LabReasonRequest & { orderId: number }) => productionApi.cancel(orderId, body),
    onSuccess: invalidate,
  })
}

export function useRestoreOrder() {
  const invalidate = useInvalidateOrders()
  return useMutation({
    mutationFn: (orderId: number) => productionApi.restore(orderId),
    onSuccess: invalidate,
  })
}
