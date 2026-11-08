import { useQuery } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import { productionApi } from '../api/productionApi'
import { DIA_MAX_DEFAULT, DIA_MAX_PARAM_KEY, REASON_CATEGORY_GROUPS, type ReasonCategoryGroup } from '../constants/labLeaderPolicy'

export function useOrderSetup(orderId: number) {
  return useQuery({
    queryKey: QUERY_KEYS.production.setup(orderId),
    queryFn: () => productionApi.getSetup(orderId),
    enabled: orderId > 0,
  })
}

/** Only blanks with a code that the conversion table maps to the lens. */
export function useBlankSuggestions(lensId: number) {
  return useQuery({
    queryKey: QUERY_KEYS.production.blanks(lensId),
    queryFn: () => productionApi.getBlankSuggestions(lensId),
    staleTime: 5 * 60_000,
  })
}

/** Reason categories of one group from master data; no group → no picker. */
export function useReasonCategories(group: ReasonCategoryGroup | undefined) {
  return useQuery({
    queryKey: QUERY_KEYS.production.reasonCategories(group ?? ''),
    queryFn: () => productionApi.getReasonCategories(REASON_CATEGORY_GROUPS[group as ReasonCategoryGroup]),
    enabled: !!group,
    staleTime: 10 * 60_000,
  })
}

export function useProductionStages() {
  return useQuery({
    queryKey: QUERY_KEYS.production.stages,
    queryFn: productionApi.getStages,
    staleTime: Infinity,
  })
}

// PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B5: DIA_MAX from system parameters, default when unavailable)
export function useDiaMax(): number {
  const { data } = useQuery({
    queryKey: QUERY_KEYS.production.parameter(DIA_MAX_PARAM_KEY),
    queryFn: () => productionApi.getSystemParameter(DIA_MAX_PARAM_KEY),
    staleTime: 10 * 60_000,
    retry: false,
  })
  const value = Number(data?.value)
  return Number.isInteger(value) && value > 0 ? value : DIA_MAX_DEFAULT
}
