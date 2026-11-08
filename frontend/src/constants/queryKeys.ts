import type { OrderFilter } from '@/types/order'
import type { LabOrderFilter, PackingOrderFilter } from '@/types/production'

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
  production: {
    all: ['production'] as const,
    labOrders: (filter: LabOrderFilter) => ['production', 'lab-orders', filter] as const,
    setup: (orderId: number) => ['production', 'setup', orderId] as const,
    blanks: (lensId: number) => ['production', 'blanks', lensId] as const,
    stages: ['production', 'stages'] as const,
    parameter: (key: string) => ['production', 'parameter', key] as const,
    jobs: ['production', 'jobs'] as const,
    jobsByIds: (ids: readonly number[]) => ['production', 'jobs', 'ids', ids] as const,
    packing: (filter: PackingOrderFilter) => ['production', 'packing', filter] as const,
  },
  quality: {
    defectCodes: ['quality', 'defect-codes'] as const,
    productionEmployees: ['quality', 'production-employees'] as const,
  },
} as const
