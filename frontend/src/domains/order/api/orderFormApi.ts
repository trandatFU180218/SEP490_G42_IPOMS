import { http } from '@/services/apiClient'
import type { PriorityResponse } from '@/types/order'

/**
 * Order-form data with no other home. Lenses, services and technical limits come from catalogApi (domains/catalog), the
 * dealer header from dealerApi (domains/dealer): one function per endpoint (docs/api-wiring-guide.md).
 */
export const orderFormApi = {
  // GET /api/v1/catalog/order-priorities | BE-MISSING | chưa tìm thấy nguồn (DB V11 chỉ có rx_order.is_urgent, gap B3)
  /** TODO(BE-V11): DB V11 has rx_order.is_urgent only, no priority catalogue (gap B3). */
  getPriorities: () => http.get<PriorityResponse[]>('/catalog/order-priorities'),
}
