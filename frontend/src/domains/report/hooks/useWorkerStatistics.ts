import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { WorkerStatisticsFilter } from '@/types/report'
import { reportApi } from '../api/reportApi'

export function useWorkerStatistics(filter: WorkerStatisticsFilter, enabled: boolean) {
  return useQuery({
    queryKey: QUERY_KEYS.reports.workerStatistics(filter),
    queryFn: () => reportApi.getWorkerStatistics(filter),
    enabled,
    placeholderData: keepPreviousData,
  })
}
