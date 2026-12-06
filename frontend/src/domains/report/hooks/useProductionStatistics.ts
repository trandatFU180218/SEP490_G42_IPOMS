import { keepPreviousData, useMutation, useQuery } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import { saveBlob } from '@/utils/download'
import { productionApi } from '@/domains/production/api/productionApi'
import type { ProductionSourceFilter, ProductionStatisticsExportFilter, ProductionStatisticsFilter } from '@/types/report'
import { reportApi } from '../api/reportApi'

/** AC-13: statistics of the applied filters (period + comparison). */
export function useProductionStatistics(filter: ProductionStatisticsFilter, enabled: boolean) {
  return useQuery({
    queryKey: QUERY_KEYS.reports.productionStatistics(filter),
    queryFn: () => reportApi.getProductionStatistics(filter),
    enabled,
    placeholderData: keepPreviousData,
  })
}

/** AC-13 step 6.1: source records of the clicked figure; null = closed. */
export function useProductionSources(filter: ProductionSourceFilter | null) {
  return useQuery({
    queryKey: QUERY_KEYS.reports.productionSources(filter ?? {}),
    queryFn: () => reportApi.getProductionSources(filter as ProductionSourceFilter),
    enabled: !!filter,
    placeholderData: keepPreviousData,
  })
}

/** AC-12: downloads the statistics of the applied filters as Excel. */
export function useExportProductionStatistics() {
  return useMutation({
    mutationFn: async (filter: ProductionStatisticsExportFilter) => {
      const { blob, fileName } = await reportApi.exportProductionStatistics(filter)
      saveBlob(blob, fileName)
      return fileName
    },
  })
}

/** Stage filter options: the production stages of the catalog (the screen keeps the main ones). */
export function useStatisticsStages() {
  return useQuery({ queryKey: QUERY_KEYS.reports.stages, queryFn: () => productionApi.getStages(), staleTime: 5 * 60_000 })
}
