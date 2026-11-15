import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { OrderFilter } from '@/types/order'
import { orderApi } from '../api/orderApi'

export function useOrders(filter: OrderFilter) {
  return useQuery({
    queryKey: QUERY_KEYS.orders.list(filter),
    queryFn: () => orderApi.getOrders(filter),
    // Keep the current page visible while the next one loads
    placeholderData: keepPreviousData,
  })
}

export function useOrder(id: number) {
  return useQuery({
    queryKey: QUERY_KEYS.orders.detail(id),
    queryFn: () => orderApi.getOrder(id),
    enabled: id > 0,
  })
}
