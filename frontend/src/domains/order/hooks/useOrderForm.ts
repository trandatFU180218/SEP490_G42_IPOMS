import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { OrderChangeRequest, SaveRxOrderRequest, SubmitRxOrderRequest } from '@/types/order'
import { orderApi } from '../api/orderApi'
import { orderFormApi } from '../api/orderFormApi'

const MASTER_DATA = { staleTime: 10 * 60_000 }

/** Header data of a dealer account (dealer, Sales in charge, branches); also feeds the branch filter of the list. */
export function useDealerContext(enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.orders.formData('dealer'), queryFn: () => orderFormApi.getDealerContext(), enabled, ...MASTER_DATA })
}

/** Everything the RX order form reads before it can be filled (UC-DE-01 steps 2–7). `dealerId`: the Sales' chosen dealer. */
export function useOrderFormData(dealerId?: number) {
  const lenses = useQuery({ queryKey: QUERY_KEYS.orders.formData('lenses'), queryFn: orderFormApi.getLenses, ...MASTER_DATA })
  const services = useQuery({ queryKey: QUERY_KEYS.orders.formData('services'), queryFn: orderFormApi.getAdditionalServices, ...MASTER_DATA })
  const limits = useQuery({ queryKey: QUERY_KEYS.orders.formData('limits'), queryFn: orderFormApi.getTechnicalLimits, ...MASTER_DATA })
  const priorities = useQuery({ queryKey: QUERY_KEYS.orders.formData('priorities'), queryFn: orderFormApi.getPriorities, ...MASTER_DATA })
  const dealer = useQuery({ queryKey: QUERY_KEYS.orders.formData(dealerId ? `dealer:${dealerId}` : 'dealer'), queryFn: () => orderFormApi.getDealerContext(dealerId), ...MASTER_DATA })
  const all = [lenses, services, limits, priorities, dealer]
  return {
    lenses: lenses.data, services: services.data, limits: limits.data, priorities: priorities.data, dealer: dealer.data,
    isLoading: all.some(query => query.isLoading),
    error: all.find(query => query.error)?.error ?? null,
    refetch: () => all.forEach(query => { if (query.error) void query.refetch() }),
  }
}

/** Save the draft: create it the first time, then replace its content (GBR-CM-18). */
export function useSaveDraft() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, body }: { id: number | null; body: SaveRxOrderRequest }) => id ? orderApi.updateDraft(id, body) : orderApi.createDraft(body),
    onSuccess: order => {
      queryClient.setQueryData(QUERY_KEYS.orders.detail(order.id), order)
      void queryClient.invalidateQueries({ queryKey: ['orders', 'list'] })
    },
  })
}

/** Save the latest form content as a draft, then submit it (the server re-validates everything). */
export function useSubmitOrder() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ id, body, submit }: { id: number | null; body: SaveRxOrderRequest; submit: SubmitRxOrderRequest }) => {
      const draft = id ? await orderApi.updateDraft(id, body) : await orderApi.createDraft(body)
      try {
        return await orderApi.submit(draft.id, submit)
      } catch (error) {
        // The draft exists now: keep its id so a retry or "save draft" does not create a second one.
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

/** Request Order Change: sends the proposal; the order detail reloads to show the pending request. */
export function useRequestOrderChange() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, body }: { id: number; body: OrderChangeRequest }) => orderApi.requestChange(id, body),
    onSuccess: (_request, { id }) => void queryClient.invalidateQueries({ queryKey: QUERY_KEYS.orders.detail(id) }),
  })
}

/** Lens catalog with retail prices (dealer catalog screen, order detail product attributes). */
export function useLensCatalog() {
  return useQuery({ queryKey: QUERY_KEYS.orders.formData('lenses'), queryFn: orderFormApi.getLenses, ...MASTER_DATA })
}
