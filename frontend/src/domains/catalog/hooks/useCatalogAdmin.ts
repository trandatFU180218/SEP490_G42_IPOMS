import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type {
  AdditionalServiceFilter, CatalogImportType, LensProductFilter, PriceListFilter, SaveAdditionalServiceRequest, SaveLensProductRequest, SavePriceListRequest,
  SaveTechnicalLimitRequest, TechnicalLimitFilter,
} from '@/types/catalog'
import { saveBlob } from '@/utils/download'
import { catalogApi } from '../api/catalogApi'

export function useCatalogAttributes() {
  return useQuery({ queryKey: QUERY_KEYS.catalog.attributes, queryFn: catalogApi.getAttributes, staleTime: 10 * 60_000 })
}
export function useLensProducts(filter: LensProductFilter) {
  return useQuery({ queryKey: QUERY_KEYS.catalog.lenses(filter), queryFn: () => catalogApi.getLensProductsAdmin({ ...filter, includeUnavailable: true }), placeholderData: keepPreviousData })
}
export function useCatalogImports(type: 'LENS' | 'BLANK') {
  return useQuery({ queryKey: QUERY_KEYS.catalog.imports(type), queryFn: () => catalogApi.getImports(type) })
}
export function useBlankImport(id: number | null) {
  return useQuery({ queryKey: QUERY_KEYS.catalog.blankImport(id ?? 0), queryFn: () => catalogApi.getBlankImport(id as number), enabled: !!id })
}
export function usePriceLists(filter: PriceListFilter) {
  return useQuery({ queryKey: QUERY_KEYS.catalog.priceLists(filter), queryFn: () => catalogApi.getPriceLists(filter), placeholderData: keepPreviousData })
}
export function usePriceList(id: number | null) {
  return useQuery({ queryKey: QUERY_KEYS.catalog.priceList(id ?? 0), queryFn: () => catalogApi.getPriceList(id as number), enabled: !!id, staleTime: 0 })
}
export function useTechnicalLimits(filter: TechnicalLimitFilter) {
  return useQuery({ queryKey: QUERY_KEYS.catalog.technicalLimits(filter), queryFn: () => catalogApi.getTechnicalLimits(filter), placeholderData: keepPreviousData })
}
export function useAdditionalServices(filter: AdditionalServiceFilter) {
  return useQuery({ queryKey: QUERY_KEYS.catalog.services(filter), queryFn: () => catalogApi.getServicesAdmin(filter), placeholderData: keepPreviousData })
}

/** A catalog change also refreshes the order form master data (lenses, services, limits) and the Lab blank suggestions. */
function useInvalidate() {
  const client = useQueryClient()
  return () => Promise.all([client.invalidateQueries({ queryKey: QUERY_KEYS.catalog.all }), client.invalidateQueries({ queryKey: ['orders', 'form-data'] }),
    client.invalidateQueries({ queryKey: QUERY_KEYS.production.all })])
}

export function useSaveLensProduct() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ id, body }: { id?: number; body: SaveLensProductRequest }) => (id ? catalogApi.updateLensProduct(id, body) : catalogApi.createLensProduct(body)), onSuccess: invalidate })
}
/** UC-SA-12: downloads the FILE-01 template and lets the browser save it. */
export function useLensTemplateDownload() {
  return useMutation({ mutationFn: async () => { const { blob, fileName } = await catalogApi.downloadLensTemplate(); saveBlob(blob, fileName) } })
}

export function useCatalogImport(type: CatalogImportType) {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ file, dryRun }: { file: File; dryRun: boolean }) => catalogApi.importFile(type, file, dryRun),
    onSuccess: (_result, { dryRun }) => (dryRun ? undefined : invalidate()) })
}
export function useSavePriceList() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ id, body }: { id?: number; body: SavePriceListRequest }) => (id ? catalogApi.updatePriceList(id, body) : catalogApi.createPriceList(body)), onSuccess: invalidate })
}
export function usePublishPriceList() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ id, version }: { id: number; version: number }) => catalogApi.publishPriceList(id, version), onSuccess: invalidate })
}
export function useSaveTechnicalLimit() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ id, body }: { id?: number; body: SaveTechnicalLimitRequest }) => (id ? catalogApi.updateTechnicalLimit(id, body) : catalogApi.createTechnicalLimit(body)), onSuccess: invalidate })
}
export function useDeleteTechnicalLimit() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: (id: number) => catalogApi.deleteTechnicalLimit(id), onSuccess: invalidate })
}
export function useSaveService() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ id, body }: { id?: number; body: SaveAdditionalServiceRequest }) => (id ? catalogApi.updateService(id, body) : catalogApi.createService(body)), onSuccess: invalidate })
}
export function useDeleteService() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: (id: number) => catalogApi.deleteService(id), onSuccess: invalidate })
}
