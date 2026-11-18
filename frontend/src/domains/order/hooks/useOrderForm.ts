import { useMutation, useQueries, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { CreateRecallRequest, OrderPhotoChanges, SaveRxOrderRequest, SubmitRxOrderRequest } from '@/types/order'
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

/** Everything the RX order form reads before it can be filled (UC-DE-01 steps 2–7). `dealerId`: the Sales' chosen dealer. */
export function useOrderFormData(dealerId?: number) {
  const lenses = useQuery({ queryKey: QUERY_KEYS.orders.formData('lenses'), queryFn: loadLenses, ...MASTER_DATA })
  const services = useQuery({ queryKey: QUERY_KEYS.orders.formData('services'), queryFn: () => loadServices(), ...MASTER_DATA })
  const limits = useQuery({ queryKey: QUERY_KEYS.orders.formData('limits'), queryFn: () => catalogApi.getTechnicalLimits(), ...MASTER_DATA })
  const dealer = useQuery({ queryKey: QUERY_KEYS.orders.formData(dealerId ? `dealer:${dealerId}` : 'dealer'), queryFn: () => loadDealerContext(dealerId), ...MASTER_DATA })
  const all = [lenses, services, limits, dealer]
  return {
    lenses: lenses.data, services: services.data, limits: limits.data, dealer: dealer.data,
    isLoading: all.some(query => query.isLoading),
    error: all.find(query => query.error)?.error ?? null,
    refetch: () => all.forEach(query => { if (query.error) void query.refetch() }),
  }
}

/** Uploads the new photos of a draft and removes the deleted ones (BE: drafts only). */
async function syncPhotos(id: number, photos?: OrderPhotoChanges) {
  if (!photos) return
  for (const photoId of photos.remove) await orderApi.deletePhoto(id, photoId)
  if (photos.add.length) await orderApi.uploadPhotos(id, photos.add)
}
const hasPhotoChanges = (photos?: OrderPhotoChanges) => !!photos && (photos.add.length > 0 || photos.remove.length > 0)

/** Save the draft: create it the first time, then replace its content (GBR-CM-18), then its photos. */
export function useSaveDraft() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ id, body, photos }: { id: number | null; body: SaveRxOrderRequest; photos?: OrderPhotoChanges }) => {
      const saved = id ? await orderApi.updateDraft(id, body) : await orderApi.createDraft(body)
      await syncPhotos(saved.id, photos)
      return saved
    },
    // The backend answers with the code and amounts only (SubmitRxOrderResponse): the detail is read again when opened.
    onSuccess: order => {
      void queryClient.invalidateQueries({ queryKey: QUERY_KEYS.orders.detail(order.id) })
      void queryClient.invalidateQueries({ queryKey: ['orders', 'list'] })
    },
  })
}

/**
 * Submit the form content (UC-DE-01): a saved draft through POST /rx-orders/{id}/submit, a new order through POST
 * /rx-orders/submit. The server re-validates everything; a 422 asking for a confirmation saves nothing, the form asks the
 * user and sends the same content again with the answer.
 */
export function useSubmitOrder() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ id, body, submit, photos }: { id: number | null; body: SaveRxOrderRequest; submit: SubmitRxOrderRequest; photos?: OrderPhotoChanges }) => {
      if (!hasPhotoChanges(photos)) return id ? orderApi.submit(id, body, submit) : orderApi.submitNew(body, submit)
      // Photos are only accepted on a draft: save the draft, send the photos, then submit it.
      const draft = id ? await orderApi.updateDraft(id, body) : await orderApi.createDraft(body)
      await syncPhotos(draft.id, photos)
      try {
        return await orderApi.submit(draft.id, body, submit)
      } catch (error) {
        // The draft and its photos exist now: the form keeps this id so a retry does not create a second one.
        throw Object.assign(error as object, { draftId: draft.id })
      }
    },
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
