import { useMutation, useQueries, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { CreateRecallRequest, SaveRxOrderRequest, SubmitRxOrderRequest } from '@/types/order'
import { catalogApi } from '@/domains/catalog/api/catalogApi'
import { dealerApi } from '@/domains/dealer/api/dealerApi'
import { tokenStorage } from '@/services/tokenStorage'
import { orderApi } from '../api/orderApi'
import { toDealerContext, toFormService, toLensCatalogItem } from '../mappers/catalogMapper'

const MASTER_DATA = { staleTime: 10 * 60_000 }

/**
 * Order header (GBR-CM-11). Dealer account: GET /dealers/me; Sales: the chosen assigned dealer (GET /dealers/{id},
 * BE-MISSING). Branches: GET /dealers/{id}/branches (a Branch account gets its own only).
 */
async function loadDealerContext(dealerId?: number) {
  const dealer = dealerId ? await dealerApi.getDealer(dealerId) : await dealerApi.getMyDealer()
  const branches = await dealerApi.getDealerBranches(dealer.id)
  return toDealerContext(dealer, branches, dealerId ? null : tokenStorage.getUser()?.branchId ?? null)
}
const loadLenses = async () => (await catalogApi.getLensProducts()).map(toLensCatalogItem)
/** Every ACTIVE service (GET /additional-services without lensProductId); lensProductId = only those that fit that lens line. */
const loadServices = async (lensProductId?: number) => (await catalogApi.getServices(lensProductId)).map(toFormService)

/** Header data of a dealer account (dealer, Sales in charge, branches); also feeds the branch filter of the list. */
export function useDealerContext(enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.orders.formData('dealer'), queryFn: () => loadDealerContext(), enabled, ...MASTER_DATA })
}

/** Header of a Sales order whose dealer is not chosen yet (code typed in step 1): every dealer field empty. */
const NO_DEALER = { dealerId: 0, dealerCode: '', dealerName: '', taxCode: null, salesName: null, salesEmployeeCode: null, branchId: null, branches: [] }

/**
 * Everything the RX order form reads before it can be filled (UC-DE-01 steps 2–7). `dealerId`: the Sales' chosen dealer;
 * `null` = a Sales who has not chosen the dealer yet (no dealer request, empty header).
 */
export function useOrderFormData(dealerId?: number | null) {
  const lenses = useQuery({ queryKey: QUERY_KEYS.orders.formData('lenses'), queryFn: loadLenses, ...MASTER_DATA })
  const services = useQuery({ queryKey: QUERY_KEYS.orders.formData('services'), queryFn: () => loadServices(), ...MASTER_DATA })
  const limits = useQuery({ queryKey: QUERY_KEYS.orders.formData('limits'), queryFn: () => catalogApi.getTechnicalLimits(), ...MASTER_DATA })
  const dealer = useQuery({ queryKey: QUERY_KEYS.orders.formData(dealerId ? `dealer:${dealerId}` : 'dealer'), queryFn: () => loadDealerContext(dealerId ?? undefined), enabled: dealerId !== null, ...MASTER_DATA })
  const all = dealerId === null ? [lenses, services, limits] : [lenses, services, limits, dealer]
  return {
    lenses: lenses.data, services: services.data, limits: limits.data, dealer: dealerId === null ? NO_DEALER : dealer.data,
    isLoading: all.some(query => query.isLoading),
    error: all.find(query => query.error)?.error ?? null,
    refetch: () => all.forEach(query => { if (query.error) void query.refetch() }),
  }
}

/**
 * Sales picking the dealer in step 1: load that dealer's header before switching to it, so the open form takes the dealer
 * fields in place (no loading screen, nothing typed is lost).
 */
export function usePrefetchOrderDealer() {
  const queryClient = useQueryClient()
  return (dealerId: number) =>
    queryClient.fetchQuery({ queryKey: QUERY_KEYS.orders.formData(`dealer:${dealerId}`), queryFn: () => loadDealerContext(dealerId), ...MASTER_DATA })
}

// User 19/11: "Lưu nháp" keeps the form in the browser session (utils/sessionDraft). BE 3abe8a3 has no draft at all: an order is
// created by its submission, with its product photos in the same multipart request.

/**
 * Submit the form content and the photos picked (UC-DE-01): POST /rx-orders/submit. The server re-validates everything; a 422
 * asking for a confirmation saves nothing, the form asks the user and sends the same content again with the answer.
 */
export function useSubmitOrder() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ body, submit, photos }: { body: SaveRxOrderRequest; submit: SubmitRxOrderRequest; photos?: File[] }) => orderApi.submit(body, submit, photos),
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ['orders', 'list'] }),
  })
}

/** UC-DE-13: resubmit a returned order with its corrections; refreshes the order and the lists. */
export function useResubmitOrder() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, body }: { id: number; body: SaveRxOrderRequest & SubmitRxOrderRequest }) => orderApi.resubmit(id, body),
    onSuccess: order => { queryClient.setQueryData(QUERY_KEYS.orders.detail(order.id), order) },
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ['orders', 'list'] }),
  })
}

/** UC-DE-13: withdraw a returned order. A failure reloads the order too: a 409 means it changed meanwhile. */
export function useWithdrawOrder() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, reason, version }: { id: number; reason: string; version?: number }) => orderApi.withdraw(id, { reason, version }),
    onSuccess: order => { queryClient.setQueryData(QUERY_KEYS.orders.detail(order.id), order) },
    // A withdrawn "-BH" order frees its warranty request for the next one (UC-CS-14 step 1.1).
    onSettled: () => Promise.all([['orders', 'list'], QUERY_KEYS.warranty.all].map(queryKey => queryClient.invalidateQueries({ queryKey }))),
  })
}

/** Recall Order (UC-DE-03): sends the reason; the order detail reloads to show the pending recall. */
export function useRequestRecall() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, body }: { id: number; body: CreateRecallRequest }) => orderApi.requestRecall(id, body),
    onSuccess: (_request, { id }) => void queryClient.invalidateQueries({ queryKey: QUERY_KEYS.orders.detail(id) }),
  })
}

/** Lens catalog with retail prices (dealer catalog screen, order detail product attributes). */
export function useLensCatalog() {
  return useQuery({ queryKey: QUERY_KEYS.orders.formData('lenses'), queryFn: loadLenses, ...MASTER_DATA })
}

/**
 * Services that fit each lens line (GET /additional-services?lensProductId= once per distinct lens; BE applies the
 * service rules and drops the mandatory over-limit service). Result: lens id → services of that line.
 * TODO(CHECK): the RX form (OrderForm) still shows the whole ACTIVE list (services are chosen per order) and the server
 * re-checks at submit; use this map in OrderForm when its component may change (decision 16/11: filter per lens line).
 */
export function useServicesByLens(lensProductIds: readonly number[]) {
  const ids = [...new Set(lensProductIds)].sort((a, b) => a - b)
  const results = useQueries({
    queries: ids.map(id => ({ queryKey: QUERY_KEYS.orders.formData(`services:${id}`), queryFn: () => loadServices(id), ...MASTER_DATA })),
  })
  const byLens = new Map(ids.map((id, index) => [id, results[index]?.data ?? []] as const))
  return { byLens, isLoading: results.some(result => result.isLoading), error: results.find(result => result.error)?.error ?? null }
}
