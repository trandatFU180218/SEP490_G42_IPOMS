import { http } from '@/services/apiClient'
import { isMockedDomain } from '@/constants/config'
import type { CreateDeliveryRequest, DeliveryFailRequest, DeliverySuccessRequest } from '@/types/order'

/**
 * Deliveries of an order (UC-CS-08 Record On Delivering, UC-CS-03 Record Delivery Result; docs/api-catalog.md § delivery).
 * The server sets the order status: On delivering on the first delivery, Success delivery when every pair is delivered
 * (warranty ticket created), Fail delivery on a failed result. The screens reload the order afterwards (its deliveries come
 * with the CS order detail, develop 6e8de22), so the answers are not read here.
 */
export const deliveryApi = {
  // POST /api/v1/deliveries | KHỚP BE (develop 6e8de22: {orderItemIds, deliveryMethod, shipperName, waybillNo}; BE THIẾU FIELD: salesEmployeeId; chưa có @PreAuthorize) | UC-CS-08
  /** The mock keeps the order path POST /rx-orders/{id}/deliveries with the FE body. */
  create: (orderId: number, body: CreateDeliveryRequest) => isMockedDomain('order')
    ? http.post<unknown, CreateDeliveryRequest>(`/rx-orders/${orderId}/deliveries`, body)
    : http.post<unknown>('/deliveries', { orderItemIds: body.itemIds, deliveryMethod: body.method, shipperName: body.carrier, waybillNo: body.trackingCode }),
  // POST /api/v1/deliveries/{id}/success | KHỚP BE (develop 20d264d: multipart "request" = {deliveredAt} + "files"; chỉ CS) | UC-CS-03
  recordSuccess: (deliveryId: number, body: DeliverySuccessRequest, files: File[]) => {
    const form = new FormData()
    form.append('request', new Blob([JSON.stringify(body)], { type: 'application/json' }))
    files.forEach(file => form.append('files', file))
    return http.post<unknown, FormData>(`/deliveries/${deliveryId}/success`, form, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
  // POST /api/v1/deliveries/{id}/fail | KHỚP BE (develop 20d264d: {reason}; chỉ CS) | UC-CS-03 7.1
  recordFail: (deliveryId: number, body: DeliveryFailRequest) => http.post<unknown, DeliveryFailRequest>(`/deliveries/${deliveryId}/fail`, body),
  // GET /api/v1/employees/lookup | KHỚP BE | UC-CS-08
  getSalesStaff: () => http.get<{ id: number; employeeCode: string; fullName: string; role: 'SALES' }[]>('/employees/lookup'),
}
