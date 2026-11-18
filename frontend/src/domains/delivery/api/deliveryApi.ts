import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { CreateDeliveryRequest, DeliveryFailRequest, DeliverySuccessRequest, OrderDeliveryResponse } from '@/types/order'

/**
 * Deliveries of an order (UC-CS-08 Record On Delivering, UC-CS-03 Record Delivery Result; docs/api-catalog.md § delivery).
 * The server sets the order status: On delivering on the first delivery, Success delivery when every pair is delivered
 * (warranty ticket created), Fail delivery on a failed result.
 */
export const deliveryApi = {
  create: (orderId: number, body: CreateDeliveryRequest) => http.post<OrderDeliveryResponse, CreateDeliveryRequest>(`/rx-orders/${orderId}/deliveries`, body),
  /** Multipart: "request" (JSON deliveredAt) + "files" (proof photos JPG / PNG / WEBP, ≥ 1, DR-14). */
  recordSuccess: (deliveryId: number, body: DeliverySuccessRequest, files: File[]) => {
    const form = new FormData()
    form.append('request', new Blob([JSON.stringify(body)], { type: 'application/json' }))
    files.forEach(file => form.append('files', file))
    return http.post<OrderDeliveryResponse, FormData>(`/deliveries/${deliveryId}/success`, form, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
  recordFail: (deliveryId: number, body: DeliveryFailRequest) => http.post<OrderDeliveryResponse, DeliveryFailRequest>(`/deliveries/${deliveryId}/fail`, body),
  /** Sales who can deliver in person: active Sales employees, from the employee list (account § GET /employees). */
  getSalesStaff: async () => {
    const page = await http.get<PageResponse<{ id: number; employeeCode: string; fullName: string }>>('/employees', { params: { department: 'SALES', status: 'ACTIVE', page: 0, size: 200 } })
    return page.content
  },
}
