import { keepPreviousData, useMutation, useQueries, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { OrderFilter, OrderPhoto, RejectOrderRequest } from '@/types/order'
import { saveBlob } from '@/utils/download'
import { orderApi } from '../api/orderApi'

export function useOrders(filter: OrderFilter, enabled = true) {
  return useQuery({
    queryKey: QUERY_KEYS.orders.list(filter),
    queryFn: () => orderApi.getOrders(filter),
    // Keep the current page visible while the next one loads
    placeholderData: keepPreviousData,
    enabled,
  })
}

/** Status history of an order (staff roles only: the endpoint refuses dealer / Sales accounts). */
export function useOrderHistory(id: number, enabled: boolean) {
  return useQuery({ queryKey: [...QUERY_KEYS.orders.detail(id), 'history'], queryFn: () => orderApi.getHistory(id), enabled: enabled && id > 0, retry: false })
}

export function useOrder(id: number) {
  return useQuery({
    queryKey: QUERY_KEYS.orders.detail(id),
    queryFn: () => orderApi.getOrder(id),
    enabled: id > 0,
  })
}

/** A CS decision changes the order lists, the Lab queue (received / rejected orders) and the debt figures. */
function useInvalidateOrders() {
  const client = useQueryClient()
  return () => Promise.all([client.invalidateQueries({ queryKey: QUERY_KEYS.orders.all }), client.invalidateQueries({ queryKey: QUERY_KEYS.production.all }),
    client.invalidateQueries({ queryKey: QUERY_KEYS.dealer.all })])
}

export type CsOrderAction =
  | { kind: 'receive' }
  | { kind: 'return'; reason: string }
  | { kind: 'reject'; body: RejectOrderRequest }
  | { kind: 'approveRecall'; requestId: number }
  | { kind: 'declineRecall'; requestId: number; note: string }

/** CS actions on one order (UC-CS-01, UC-CS-02 recall, UC-CS-12). */
export function useCsOrderAction(orderId: number) {
  const invalidate = useInvalidateOrders()
  return useMutation({
    mutationFn: (action: CsOrderAction): Promise<unknown> => {
      switch (action.kind) {
        case 'receive': return orderApi.receive(orderId)
        case 'return': return orderApi.returnOrder(orderId, action.reason)
        case 'reject': return orderApi.reject(orderId, action.body)
        // BE 3abe8a3 decides by the request id and keeps no decline note (BE THIẾU FIELD); the note stays in the dialog only.
        case 'approveRecall': return orderApi.decideRecall(action.requestId, true)
        case 'declineRecall': return orderApi.decideRecall(action.requestId, false, action.note)
      }
    },
    // Refresh on failure too: a 409 means the order moved meanwhile and the screen shows its new state (MSG-CS-04).
    onSettled: invalidate,
  })
}

/** UC-CS-13 Export: downloads the file of the current filter. */
export function useExportOrders() {
  return useMutation({
    mutationFn: async (filter: Omit<OrderFilter, 'page' | 'size'>) => {
      const { blob, fileName } = await orderApi.exportOrders(filter)
      saveBlob(blob, fileName)
      return fileName
    },
  })
}

/** Object URLs of the saved photos of an order (GET /rx-orders/{id}/photos/{photoId}, read with the token); file name → URL. */
/** Object URLs of the proof photos of one delivery (UC-DE-02, UC-CS-03), by file name; a photo that fails to load is left out. */
export function useDeliveryPhotoUrls(orderId: number, deliveryId: number, photos: readonly { id: number; fileName: string }[] | undefined) {
  const results = useQueries({
    queries: (photos ?? []).map(photo => ({
      queryKey: ['orders', 'delivery-photo', orderId, deliveryId, photo.id], staleTime: Infinity, retry: false,
      queryFn: async () => URL.createObjectURL(await orderApi.getDeliveryPhoto(orderId, deliveryId, photo.id)),
    })),
  })
  return Object.fromEntries((photos ?? []).flatMap((photo, index) => results[index]?.data ? [[photo.fileName, results[index].data as string]] : []))
}

export function useOrderPhotoUrls(orderId: number | null | undefined, photos: readonly OrderPhoto[] | undefined) {
  const results = useQueries({
    queries: (photos ?? []).map(photo => ({
      queryKey: ['orders', 'photo', orderId, photo.id], enabled: !!orderId, staleTime: Infinity,
      queryFn: async () => URL.createObjectURL(await orderApi.getPhoto(orderId as number, photo.id)),
    })),
  })
  return Object.fromEntries((photos ?? []).flatMap((photo, index) => results[index]?.data ? [[photo.fileName, results[index].data as string]] : []))
}
