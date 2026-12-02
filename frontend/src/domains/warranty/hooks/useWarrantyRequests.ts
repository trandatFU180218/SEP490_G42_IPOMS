import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type {
  CreateWarrantyOrderRequest,
  CreateWarrantyRequest,
  OldLensStep,
  QcVerificationRequest,
  ReleaseWarrantyRequest,
  UpdateWarrantyRequest,
  WarrantyRequestFilter,
} from '@/types/warranty'
import { warrantyApi } from '../api/warrantyApi'

export function useWarrantyRequests(filter: WarrantyRequestFilter, enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.warranty.requests(filter), queryFn: () => warrantyApi.getRequests(filter), placeholderData: keepPreviousData, enabled })
}

export function useWarrantyRequest(requestId: number | null) {
  return useQuery({
    queryKey: QUERY_KEYS.warranty.detail(requestId ?? 0),
    queryFn: () => warrantyApi.getRequest(requestId as number),
    enabled: requestId !== null,
  })
}

/**
 * Every warranty action refreshes all warranty queries (lists, details, tickets) after success and after a failure
 * too: a 409 means the request changed in the meantime, so the screen should show the current state.
 */
function useWarrantyAction<V, R>(action: (variables: V) => Promise<R>, alsoRefresh: readonly (readonly string[])[] = []) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: action,
    onSettled: () => Promise.all([QUERY_KEYS.warranty.all, ...alsoRefresh].map(queryKey => queryClient.invalidateQueries({ queryKey }))),
  })
}

type WithId<T = object> = T & { requestId: number }

export const useAcceptWarrantyRequest = () => useWarrantyAction(({ requestId }: WithId) => warrantyApi.accept(requestId))
export const useRejectWarrantyRequest = () => useWarrantyAction(({ requestId, reason }: WithId<{ reason: string }>) => warrantyApi.reject(requestId, reason))
export const useUpdateWarrantyRequest = () => useWarrantyAction(({ requestId, ...body }: WithId<UpdateWarrantyRequest>) => warrantyApi.update(requestId, body))
export const useUpdateOldLens = () => useWarrantyAction(({ requestId, status, version }: WithId<{ status: OldLensStep; version?: number }>) =>
  status === 'SENT_BACK' ? warrantyApi.markOldLensSentBack(requestId, version) : warrantyApi.markOldLensReceived(requestId, version))
/** UC-CS-14: the "-BH" order joins the ordinary order flow, so order lists are refreshed too. */
export const useCreateWarrantyOrder = () =>
  useWarrantyAction(({ requestId, ...body }: WithId<CreateWarrantyOrderRequest>) => warrantyApi.createWarrantyOrder(requestId, body), [QUERY_KEYS.orders.all])
export const useDeclineChargeable = () =>
  useWarrantyAction(({ requestId, version, reason }: WithId<{ version: number; reason: string }>) => warrantyApi.declineChargeable(requestId, { version, reason }), [QUERY_KEYS.orders.all])
export const useQcVerification = () => useWarrantyAction(({ requestId, ...body }: WithId<QcVerificationRequest>) => warrantyApi.verify(requestId, body))
export const useRequestPhysicalLens = () => useWarrantyAction(({ requestId, reason }: WithId<{ reason: string }>) => warrantyApi.requestPhysicalLens(requestId, reason))
/** Release creates a JOB (and maybe a new order), so production and order lists are refreshed too. */
export const useReleaseWarranty = () =>
  useWarrantyAction(({ requestId, ...body }: WithId<ReleaseWarrantyRequest>) => warrantyApi.release(requestId, body), [QUERY_KEYS.production.all, QUERY_KEYS.orders.all])
/** Requester (Sales / Dealer / Branch): submit from the order detail (UC-SL-11) and cancel while Submitted (UC-SL-16). */
export const useCreateWarrantyRequest = () => useWarrantyAction((body: CreateWarrantyRequest) => warrantyApi.createRequest(body))
export const useCancelWarrantyRequest = () => useWarrantyAction(({ requestId }: WithId) => warrantyApi.cancelRequest(requestId))
