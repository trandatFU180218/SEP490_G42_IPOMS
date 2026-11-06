import type { OrderFilter } from '@/types/order'

/**
 * TanStack Query keys, grouped per resource so a whole group can be invalidated,
 * e.g. queryClient.invalidateQueries({ queryKey: QUERY_KEYS.orders.all }).
 */
export const PERSONAL_PROFILE_KEY = (id?: number) => ['auth', 'personal-profile', id] as const

export const QUERY_KEYS = {
  auth: {
    me: ['auth', 'me'] as const,
  },
  orders: {
    all: ['orders'] as const,
    list: (filter: OrderFilter) => ['orders', 'list', filter] as const,
    detail: (id: number) => ['orders', 'detail', id] as const,
  },
} as const
