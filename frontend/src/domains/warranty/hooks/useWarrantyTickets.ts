import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { WarrantyTicketFilter } from '@/types/warranty'
import { warrantyTicketApi } from '../api/warrantyApi'

export function useWarrantyTickets(filter: WarrantyTicketFilter) {
  return useQuery({ queryKey: QUERY_KEYS.warranty.tickets(filter), queryFn: () => warrantyTicketApi.getTickets(filter), placeholderData: keepPreviousData })
}

export function useWarrantyTicket(ticketId: number) {
  return useQuery({ queryKey: QUERY_KEYS.warranty.ticket(ticketId), queryFn: () => warrantyTicketApi.getTicket(ticketId), enabled: ticketId > 0 })
}

export function useCreateWarrantyTicket() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (orderId: number) => warrantyTicketApi.create(orderId),
    onSettled: () => queryClient.invalidateQueries({ queryKey: QUERY_KEYS.warranty.all }),
  })
}

export function useDeleteWarrantyTicket() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ ticketId, reason }: { ticketId: number; reason: string }) => warrantyTicketApi.remove(ticketId, reason),
    onSettled: () => queryClient.invalidateQueries({ queryKey: QUERY_KEYS.warranty.all }),
  })
}
