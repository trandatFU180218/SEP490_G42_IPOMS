import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import { productionApi } from '@/domains/production/api/productionApi'
import type { BlankFilter, LensProductFilter } from '@/types/catalog'
import { catalogApi } from '../api/catalogApi'

/** Lookup of finished lenses and blanks (UC-DR-09). Filter values come from the catalog attributes (master data). */
export function useLookupAttributes() {
  return useQuery({ queryKey: QUERY_KEYS.catalog.attributes, queryFn: catalogApi.getAttributes, staleTime: 10 * 60_000 })
}
/** Finished lenses: GET /catalog/lens-products with the lookup filters, without includeUnavailable (GBR-DR-12). */
export function useLookupLenses(filter: LensProductFilter) {
  return useQuery({ queryKey: QUERY_KEYS.catalog.lookupLenses(filter), queryFn: () => catalogApi.getLensProductsAdmin(filter), placeholderData: keepPreviousData })
}
/** Coded blanks of the current import version, one page (GET /blanks with a BlankFilter). */
export function useLookupBlanks(filter: BlankFilter) {
  return useQuery({ queryKey: QUERY_KEYS.catalog.lookupBlanks(filter), queryFn: () => productionApi.getBlanks(filter), placeholderData: keepPreviousData })
}
/** Blanks mapped to the selected finished lens in the current version of the conversion table (GBR-DR-12). */
export function useMappedBlanks(lensId: number | null) {
  return useQuery({ queryKey: QUERY_KEYS.catalog.mappedBlanks(lensId ?? 0), queryFn: () => productionApi.getBlanks(lensId as number), enabled: lensId != null })
}
