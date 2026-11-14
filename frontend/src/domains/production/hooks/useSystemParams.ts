import { useQuery } from '@tanstack/react-query'
import { setSystemParams } from '@/constants/systemParams'
import { productionApi } from '../api/productionApi'

/**
 * Loads system_parameter once per session into constants/systemParams.ts, where the rules read it (DB V11). Mounted by
 * app/SessionFrame for signed-in users; on failure the seed values stay.
 * TODO(BE-V11): the resource lives in productionApi until a settings domain exists.
 */
export function useSystemParams(enabled: boolean) {
  return useQuery({
    queryKey: ['system-parameters'] as const,
    queryFn: async () => {
      const rows = await productionApi.getSystemParameters()
      setSystemParams(rows)
      return rows
    },
    enabled,
    staleTime: 30 * 60_000,
    retry: false,
  })
}
