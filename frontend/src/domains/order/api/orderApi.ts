import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { OrderFilter, OrderResponse } from '@/types/order'

const BASE = '/rx-orders'

export const orderApi = {
  getOrders: (filter: OrderFilter) => http.get<PageResponse<OrderResponse>>(BASE, { params: filter }),
  getOrder: (id: number) => http.get<OrderResponse>(`${BASE}/${id}`),
}
