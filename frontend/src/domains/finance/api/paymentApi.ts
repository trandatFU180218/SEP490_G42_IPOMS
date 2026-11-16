import { http } from '@/services/apiClient'
import type {
  ConfirmPaymentRequest, CreatePaymentRequest, FactoryBankAccount, PaymentAllocationPreview, PaymentRequestFilter, PaymentRequestPageResponse,
  PaymentRequestResponse, RejectPaymentRequest, SubmitEvidenceRequest,
} from '@/types/finance'

/**
 * Payment requests (Report 3 CR-07, docs/api-catalog.md § finance). The server scopes the rows: own dealer for a Head
 * Office account (dealer view of the status, no evidence, GBR-DE-09), assigned dealers for the Sales (GBR-SL-17).
 * The list carries the count / amount by status of the filtered rows (GBR-SL-18, GBR-DE-08).
 */
export const paymentApi = {
  // GET /api/v1/payment-requests | BE-MISSING | UC-SL-08, UC-DE-09, AC-08 (salesEmployeeId, sort), GBR-SL-18, GBR-AC-10
  getRequests: (filter: PaymentRequestFilter) => http.get<PaymentRequestPageResponse>('/payment-requests', { params: filter }),
  // GET /api/v1/payment-requests/{id} | BE-MISSING | UC-SL-09, UC-DE-10
  getRequest: (id: number) => http.get<PaymentRequestResponse>(`/payment-requests/${id}`),
  // POST /api/v1/payment-requests | BE-MISSING | UC-SL-07
  /** UC-SL-07: the server generates the code and the transfer content; status Waiting for evidence. */
  createRequest: (body: CreatePaymentRequest) => http.post<PaymentRequestResponse, CreatePaymentRequest>('/payment-requests', body),
  // POST /api/v1/payment-requests/{id}/evidence | BE-MISSING | UC-SL-10
  /** UC-SL-10, multipart: "request" (JSON) + "files" (JPG / PNG / PDF, 1–5, ≤ 5 MB each). */
  submitEvidence: (id: number, body: SubmitEvidenceRequest, files: File[]) => {
    const form = new FormData()
    form.append('request', new Blob([JSON.stringify(body)], { type: 'application/json' }))
    files.forEach(file => form.append('files', file))
    // The client default is JSON; axios would turn FormData into JSON unless told otherwise.
    return http.post<PaymentRequestResponse, FormData>(`/payment-requests/${id}/evidence`, form, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
  // POST /api/v1/payment-requests/{id}/cancel | BE-MISSING | UC-SL-17, GBR-SL-22
  /** UC-SL-17: only Waiting for evidence / Rejected; reason required (GBR-SL-22). */
  cancelRequest: (id: number, reason: string) => http.post<PaymentRequestResponse>(`/payment-requests/${id}/cancel`, { reason }),
  // POST /api/v1/payment-requests/{id}/confirm | BE-MISSING | UC-AC-10, GBR-AC-09
  /** AC-10: Evidence submitted only; locks the request and stores payment_allocation (FIFO, oldest due date first). */
  confirmRequest: (id: number, body: ConfirmPaymentRequest) => http.post<PaymentRequestResponse, ConfirmPaymentRequest>(`/payment-requests/${id}/confirm`, body),
  // POST /api/v1/payment-requests/{id}/reject | BE-MISSING | UC-AC-10, GBR-AC-09
  /** AC-10: Evidence submitted only; reason ≤ 255; the debt does not change. */
  rejectRequest: (id: number, body: RejectPaymentRequest) => http.post<PaymentRequestResponse, RejectPaymentRequest>(`/payment-requests/${id}/reject`, body),
  // GET /api/v1/payment-requests/{id}/allocation-preview | BE-MISSING | UC-AC-10, GBR-AC-09
  /** AC-10: allocation of `actualAmount` on the current balance, shown before confirming; nothing is saved. */
  previewAllocation: (id: number, actualAmount: number) =>
    http.get<PaymentAllocationPreview>(`/payment-requests/${id}/allocation-preview`, { params: { actualAmount } }),
  // GET /api/v1/settings/factory-bank-account | BE-MISSING | GBR-SL-14
  /** Factory bank account from the system settings (GBR-SL-14); null when not set up (MSG-SL-21). */
  getFactoryBankAccount: () => http.get<FactoryBankAccount | null>('/settings/factory-bank-account'),
}
