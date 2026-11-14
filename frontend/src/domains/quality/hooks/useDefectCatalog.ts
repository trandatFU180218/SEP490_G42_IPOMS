import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { SaveDefectCodeRequest } from '@/types/quality'
import { defectApi } from '../api/defectApi'

/** Defect code catalogue (UC-SA-16) for the System Admin and the Lab Leader: every code with its status and usage. */
export function useDefectCodeCatalog() {
  return useQuery({ queryKey: QUERY_KEYS.quality.defectCodesAdmin, queryFn: () => defectApi.getDefectCodes({ includeInactive: true }) })
}
export function useDefectGroups() {
  return useQuery({ queryKey: QUERY_KEYS.quality.defectGroups, queryFn: defectApi.getDefectGroups })
}

/** The QC / worker forms read the active codes under the same key prefix: they refresh too. */
function useInvalidate() {
  const client = useQueryClient()
  return () => Promise.all([client.invalidateQueries({ queryKey: QUERY_KEYS.quality.defectCodes }), client.invalidateQueries({ queryKey: QUERY_KEYS.quality.defectGroups })])
}

export function useSaveDefectCode() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ id, body }: { id?: number; body: SaveDefectCodeRequest }) => (id ? defectApi.updateDefectCode(id, body) : defectApi.createDefectCode(body)), onSuccess: invalidate })
}
export function useSetDefectCodeActive() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ id, active, version }: { id: number; active: boolean; version: number }) => defectApi.setDefectCodeActive(id, active, version), onSuccess: invalidate })
}
export function useRenameDefectGroup() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ id, name, version }: { id: number; name: string; version: number }) => defectApi.renameDefectGroup(id, name, version), onSuccess: invalidate })
}
