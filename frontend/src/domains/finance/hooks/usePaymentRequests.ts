import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { CreatePaymentRequest, PaymentRequestFilter, SubmitEvidenceRequest } from '@/types/finance'
import { paymentApi } from '../api/paymentApi'

export function usePaymentRequests(filter: PaymentRequestFilter, enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.finance.paymentRequests(filter), queryFn: () => paymentApi.getRequests(filter), placeholderData: keepPreviousData, enabled })
}

export function usePaymentRequest(id: number) {
  return useQuery({ queryKey: QUERY_KEYS.finance.paymentRequest(id), queryFn: () => paymentApi.getRequest(id), enabled: id > 0, staleTime: 0 })
}

export function useFactoryBankAccount() {
  return useQuery({ queryKey: QUERY_KEYS.finance.bankAccount, queryFn: paymentApi.getFactoryBankAccount })
}

/** Every change also refreshes the dealer figures (pending payments, debt). */
function useInvalidate() {
  const client = useQueryClient()
  return () => Promise.all([client.invalidateQueries({ queryKey: QUERY_KEYS.finance.all }), client.invalidateQueries({ queryKey: QUERY_KEYS.dealer.all })])
}

export function useCreatePaymentRequest() {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: (body: CreatePaymentRequest) => paymentApi.createRequest(body), onSuccess: invalidate })
}

export function useSubmitEvidence(id: number) {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: ({ body, files }: { body: SubmitEvidenceRequest; files: File[] }) => paymentApi.submitEvidence(id, body, files), onSuccess: invalidate })
}

export function useCancelPaymentRequest(id: number) {
  const invalidate = useInvalidate()
  return useMutation({ mutationFn: (reason: string) => paymentApi.cancelRequest(id, reason), onSuccess: invalidate })
}
