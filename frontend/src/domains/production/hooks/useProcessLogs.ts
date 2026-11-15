import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { ProcessLogFilter } from '@/types/production'
import { productionApi } from '../api/productionApi'

/** Stage execution log; the Lab Leader reviews the fast-finish flags here (file 00 §3, DN A11). */
export function useProcessLogs(filter: ProcessLogFilter) {
  return useQuery({ queryKey: QUERY_KEYS.production.processLogs(filter), queryFn: () => productionApi.getProcessLogs(filter), placeholderData: keepPreviousData })
}
