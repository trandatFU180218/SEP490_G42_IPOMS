import { useQuery } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { PackingOrderFilter } from '@/types/production'
import { orderApi } from '@/domains/order/api/orderApi'
import { mapPage, packingOrderFilter, toPackingOrder } from '../mappers/orderMapper'

/** UC-WK-05: In process orders with their JOB progress; canMarkReady comes from the server. */
export function usePackingOrders(filter: PackingOrderFilter) {
  return useQuery({
    queryKey: QUERY_KEYS.production.packing(filter),
    queryFn: async () => mapPage(await orderApi.getOrders(packingOrderFilter(filter)), toPackingOrder),
    placeholderData: previous => previous,
  })
}
