import { useMutation, useQuery } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { JobResponse } from '@/types/production'
import { jobApi } from '../api/jobApi'
import { productionApi } from '../api/productionApi'
import { IDLE_DEFAULT_MINUTES, IDLE_PARAM_KEY } from '../constants/workerPolicy'

/** Live data of the JOBs in the station list; refreshed so another worker's Start or a QC result shows up. */
export function useJobsByIds(ids: readonly number[]) {
  return useQuery({
    queryKey: QUERY_KEYS.production.jobsByIds(ids),
    queryFn: async () => (await jobApi.getJobs({ ids: [...ids], size: ids.length })).content,
    enabled: ids.length > 0,
    refetchInterval: 30_000,
    placeholderData: previous => previous,
  })
}

/** Looks a ticket up by its exact JOB number; resolves to null when nothing matches. */
export function useScanJob() {
  return useMutation({
    mutationFn: async (code: string): Promise<JobResponse | null> => (await jobApi.getJobs({ code, size: 1 })).content[0] ?? null,
  })
}

// PENDING: chờ DN chốt – xem workerPolicy.ts (IDLE_PARAM_KEY / IDLE_DEFAULT_MINUTES)
export function useStationIdleMinutes(): number {
  const { data } = useQuery({
    queryKey: QUERY_KEYS.production.parameter(IDLE_PARAM_KEY),
    queryFn: () => productionApi.getSystemParameter(IDLE_PARAM_KEY),
    staleTime: 10 * 60_000,
    retry: false,
  })
  const value = Number(data?.value)
  return Number.isFinite(value) && value > 0 ? value : IDLE_DEFAULT_MINUTES
}
