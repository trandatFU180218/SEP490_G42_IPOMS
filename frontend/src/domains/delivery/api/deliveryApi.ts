import { http } from '@/services/apiClient'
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
  // GET /api/v1/employees/lookup | KHỚP BE | UC-CS-08
  getSalesStaff: () => http.get<{ id: number; employeeCode: string; fullName: string; role: 'SALES' }[]>('/employees/lookup'),
}
