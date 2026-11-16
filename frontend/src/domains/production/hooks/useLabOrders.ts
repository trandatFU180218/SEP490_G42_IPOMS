import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { QUERY_KEYS } from '@/constants/queryKeys'
import { useDebounce } from '@/hooks/useDebounce'
import { usePagination } from '@/hooks/usePagination'
import type { LabOrderFilter, LabOrderStatus } from '@/types/production'
import { orderApi } from '@/domains/order/api/orderApi'
import { labOrderFilter, mapPage, toLabOrderSummary } from '../mappers/orderMapper'

/** Lab review queue, released orders and the cancelled orders log all read the same order list. */
export function useLabOrders(filter: LabOrderFilter) {
  return useQuery({
    queryKey: QUERY_KEYS.production.labOrders(filter),
    queryFn: async () => mapPage(await orderApi.getOrders(labOrderFilter(filter)), toLabOrderSummary),
    placeholderData: keepPreviousData,
  })
}

/** Keyword search + pagination around useLabOrders for one tab. */
export function useLabOrderList(statusCodes: LabOrderStatus[], options: { onHold?: boolean; sort?: string } = {}) {
  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebounce(keyword)
  const { page, size, setPage, reset } = usePagination()
  const query = useLabOrders({ keyword: debouncedKeyword || undefined, statusCodes, onHold: options.onHold, page, size, sort: options.sort ?? 'dueDate,asc' })
  return { query, keyword, setKeyword: (value: string) => { setKeyword(value); reset() }, setPage }
}
