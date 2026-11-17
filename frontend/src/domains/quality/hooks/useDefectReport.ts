import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { ConfirmDefectRequest, DefectReportFilter, DefectReportRequest, DismissDefectRequest, DispositionRequest } from '@/types/quality'
import { accountApi } from '@/domains/account/api/accountApi'
import { defectApi } from '../api/defectApi'
import { toDefectReport, toDefectReportPage } from '../mappers/defectMapper'
import { PRODUCTION_EMPLOYEES, toProductionEmployees } from '../mappers/employeeMapper'

export function useDefectCodes(enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.quality.defectCodes, queryFn: () => defectApi.getDefectCodes(), staleTime: 10 * 60_000, enabled })
}

export function useProductionEmployees(enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.quality.productionEmployees, queryFn: async () => toProductionEmployees(await accountApi.getEmployees(PRODUCTION_EMPLOYEES)), staleTime: 10 * 60_000, enabled })
}

/** UC-WK-03: the JOB stops until QC confirms the report, so JOB lists are refreshed. */
export function useReportDefect() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ jobId, photos, ...body }: DefectReportRequest & { jobId: number; photos: File[] }) => defectApi.reportDefect(jobId, body, photos),
    onSuccess: () => Promise.all([
      queryClient.invalidateQueries({ queryKey: QUERY_KEYS.production.jobs }),
      queryClient.invalidateQueries({ queryKey: QUERY_KEYS.quality.defectReportsAll }),
    ]),
  })
}

export function useDefectReports(filter: DefectReportFilter) {
  return useQuery({ queryKey: QUERY_KEYS.quality.defectReports(filter), queryFn: async () => toDefectReportPage(await defectApi.getDefectReports(filter)), placeholderData: keepPreviousData })
}

/** UC-QC-02 confirm / dismiss of a worker self-check report; both change the JOB, so production lists are refreshed. */
export function useConfirmDefect() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ reportId, ...body }: ConfirmDefectRequest & { reportId: number }) => defectApi.confirm(reportId, body),
    onSettled: () => Promise.all([
      queryClient.invalidateQueries({ queryKey: QUERY_KEYS.quality.defectReportsAll }),
      queryClient.invalidateQueries({ queryKey: QUERY_KEYS.production.all }),
    ]),
  })
}

export function useDismissDefect() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ reportId, ...body }: DismissDefectRequest & { reportId: number }) => defectApi.dismiss(reportId, body),
    onSettled: () => Promise.all([
      queryClient.invalidateQueries({ queryKey: QUERY_KEYS.quality.defectReportsAll }),
      queryClient.invalidateQueries({ queryKey: QUERY_KEYS.production.all }),
    ]),
  })
}

/** A decision changes JOBs (new attempt, back to a stage, rejected), so production lists are refreshed too. */
export function useDecideDefect() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ reportId, ...body }: DispositionRequest & { reportId: number }) => toDefectReport(await defectApi.decide(reportId, body)),
    onSettled: () => Promise.all([
      queryClient.invalidateQueries({ queryKey: QUERY_KEYS.quality.defectReportsAll }),
      queryClient.invalidateQueries({ queryKey: QUERY_KEYS.production.all }),
    ]),
  })
}
