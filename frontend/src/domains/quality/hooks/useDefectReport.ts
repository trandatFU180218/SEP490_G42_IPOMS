import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { DefectReportRequest } from '@/types/quality'
import { defectApi } from '../api/defectApi'

export function useDefectCodes(enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.quality.defectCodes, queryFn: defectApi.getDefectCodes, staleTime: 10 * 60_000, enabled })
}

export function useProductionEmployees(enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.quality.productionEmployees, queryFn: defectApi.getProductionEmployees, staleTime: 10 * 60_000, enabled })
}

/** UC-WK-03: the JOB stops until QC confirms the report, so JOB lists are refreshed. */
export function useReportDefect() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ jobId, ...body }: DefectReportRequest & { jobId: number }) => defectApi.reportDefect(jobId, body),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: QUERY_KEYS.production.jobs }),
  })
}
