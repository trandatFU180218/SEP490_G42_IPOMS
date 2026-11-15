import { useQuery } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { PackingOrderFilter } from '@/types/production'
import { productionApi } from '../api/productionApi'

/** UC-WK-05: In process orders with their JOB progress; canMarkReady comes from the server. */
export function usePackingOrders(filter: PackingOrderFilter) {
  return useQuery({
    queryKey: QUERY_KEYS.production.packing(filter),
    queryFn: () => productionApi.getPackingOrders(filter),
    placeholderData: previous => previous,
  })
}
