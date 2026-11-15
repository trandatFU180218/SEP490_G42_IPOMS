import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { setSystemParams } from '@/constants/systemParams'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { SaveProductionRouteRequest, SaveProductionStepRequest, UpdateSystemParameterRequest } from '@/types/production'
import { productionApi } from '../api/productionApi'

/** Stages & Routes (UC-SA-15) for the System Admin and the Lab Leader. Stages come from useProductionStages (useOrderSetup). */
export function useProductionRoutes() {
  return useQuery({ queryKey: QUERY_KEYS.production.routes, queryFn: productionApi.getRoutes })
}

function useInvalidateProduction() {
  const client = useQueryClient()
  return () => client.invalidateQueries({ queryKey: QUERY_KEYS.production.all })
}

export function useSaveStep() {
  const invalidate = useInvalidateProduction()
  return useMutation({
    mutationFn: ({ id, stageId, body }: { id?: number; stageId: number; body: SaveProductionStepRequest }) => (id ? productionApi.updateStep(id, body) : productionApi.addStep(stageId, body)),
    onSuccess: invalidate,
  })
}
export function useSetStepActive() {
  const invalidate = useInvalidateProduction()
  return useMutation({ mutationFn: ({ id, active, version }: { id: number; active: boolean; version: number }) => productionApi.setStepActive(id, active, version), onSuccess: invalidate })
}
export function useSaveRoute() {
  const invalidate = useInvalidateProduction()
  return useMutation({ mutationFn: ({ id, body }: { id?: number; body: SaveProductionRouteRequest }) => (id ? productionApi.updateRoute(id, body) : productionApi.createRoute(body)), onSuccess: invalidate })
}
export function useSetRouteActive() {
  const invalidate = useInvalidateProduction()
  return useMutation({ mutationFn: ({ id, active, version }: { id: number; active: boolean; version: number }) => productionApi.setRouteActive(id, active, version), onSuccess: invalidate })
}

/**
 * System parameters with the admin fields (UC-SA-13). Same query key as the session cache (useSystemParams): after a
 * save the new value is applied to constants/systemParams at once and both refresh.
 */
export function useSystemParameterList() {
  return useQuery({ queryKey: [...QUERY_KEYS.systemParameters, 'admin'] as const, queryFn: productionApi.getSystemParameters })
}
export function useUpdateSystemParameter() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: ({ key, body }: { key: string; body: UpdateSystemParameterRequest }) => productionApi.updateSystemParameter(key, body),
    onSuccess: row => {
      setSystemParams([row])
      return Promise.all([client.invalidateQueries({ queryKey: QUERY_KEYS.systemParameters }), client.invalidateQueries({ queryKey: ['production', 'parameter'] })])
    },
  })
}
