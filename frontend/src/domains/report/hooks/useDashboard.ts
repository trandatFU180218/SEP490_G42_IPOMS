import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { ProductAttribute } from '@/constants/dashboardRules'
import type { DashboardFilter, DashboardSourceFilter } from '@/types/dashboard'
import { dashboardApi } from '../api/dashboardApi'

/** Dashboard screens (UC-DR-01…04). `enabled`: false while the custom range is invalid (MSG-CM-39). */
const options = { placeholderData: keepPreviousData, staleTime: 60_000 }
export function useDashboardOverview(filter: DashboardFilter, enabled: boolean) {
  return useQuery({ queryKey: QUERY_KEYS.reports.dashboard('overview', filter), queryFn: () => dashboardApi.getOverview(filter), enabled, ...options })
}
export function useDashboardProducts(filter: DashboardFilter & { attribute: ProductAttribute; heatX: ProductAttribute; heatY: ProductAttribute }, enabled: boolean) {
  return useQuery({ queryKey: QUERY_KEYS.reports.dashboard('products', filter), queryFn: () => dashboardApi.getProducts(filter), enabled, ...options })
}
export function useDashboardBlanks(filter: DashboardFilter, enabled: boolean) {
  return useQuery({ queryKey: QUERY_KEYS.reports.dashboard('blanks', filter), queryFn: () => dashboardApi.getBlanks(filter), enabled, ...options })
}
export function useDashboardRxTechnical(filter: DashboardFilter, enabled: boolean) {
  return useQuery({ queryKey: QUERY_KEYS.reports.dashboard('rx-technical', filter), queryFn: () => dashboardApi.getRxTechnical(filter), enabled, ...options })
}
/** Drill-down page; null = closed. */
export function useDashboardSources(filter: DashboardSourceFilter | null) {
  return useQuery({ queryKey: QUERY_KEYS.reports.dashboard('sources', filter ?? {}), queryFn: () => dashboardApi.getSources(filter as DashboardSourceFilter),
    enabled: filter !== null, placeholderData: keepPreviousData })
}
