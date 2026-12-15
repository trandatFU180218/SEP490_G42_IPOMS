import { apiClient, http } from '@/services/apiClient'
import type {
  ConfirmPaymentRequest, CreatePaymentRequest, FactoryBankAccount, PaymentAllocationPreview, PaymentRequestFilter, PaymentRequestPageResponse,
  PaymentRequestResponse, RejectPaymentRequest,
} from '@/types/finance'
import { fileNameOf } from '@/utils/download'
import { toPaymentRequest, toPaymentRequestPage, type PaymentRequestCreatedDto, type PaymentRequestDto, type PaymentRequestPageDto } from '../mappers/paymentMapper'

/**
 * Payment requests (Report 3 CR-07, docs/api-catalog.md § finance). The server scopes the rows: own dealer for a Head
 * Office account (dealer view of the status, no evidence, GBR-DE-09), assigned dealers for the Sales (GBR-SL-17).
 * The list carries the count / amount by status of the filtered rows (GBR-SL-18, GBR-DE-08).
 */
export const paymentApi = {
  // GET /api/v1/payment-requests | KHỚP BE (BE chưa đọc sort) | UC-SL-08, UC-DE-09, UC-AC-08 (salesEmployeeId, sort), GBR-SL-18, GBR-AC-10
  getRequests: async (filter: PaymentRequestFilter): Promise<PaymentRequestPageResponse> =>
    toPaymentRequestPage(await http.get<PaymentRequestPageDto>('/payment-requests', { params: filter })),
  // GET /api/v1/payment-requests/{id} | KHỚP BE (develop 9cb3aa6: có bankAccount) | UC-SL-09, UC-DE-10, UC-AC-09
  getRequest: async (id: number): Promise<PaymentRequestResponse> => toPaymentRequest(await http.get<PaymentRequestDto>(`/payment-requests/${id}`)),
  // POST /api/v1/payment-requests | KHỚP BE (BE trả bản rút gọn: id, requestCode, amount, status, transferContent, bankAccount) | UC-SL-07
  /** UC-SL-07: the server generates the code and the transfer content; status Waiting for evidence. */
  createRequest: (body: CreatePaymentRequest) => http.post<PaymentRequestCreatedDto, CreatePaymentRequest>('/payment-requests', body),
  // POST /api/v1/payment-requests/{id}/evidence | KHỚP BE (multipart "files"; SRS 23/11: chứng từ chỉ là file biên lai) | UC-SL-10
  /** UC-SL-10, multipart "files" (JPG / PNG / PDF, 1–5, ≤ 5 MB each); no other data is entered. */
  submitEvidence: (id: number, files: File[]) => {
    const form = new FormData()
    files.forEach(file => form.append('files', file))
    // The client default is JSON; axios would turn FormData into JSON unless told otherwise.
    return http.post<PaymentRequestDto, FormData>(`/payment-requests/${id}/evidence`, form, { headers: { 'Content-Type': 'multipart/form-data' } })
  },
  // POST /api/v1/payment-requests/{id}/cancel | KHỚP BE (develop 20d264d: CancelPaymentRequest {reason}; chỉ SALES) | UC-SL-17, GBR-SL-22
  /** UC-SL-17: only Waiting for evidence / Rejected; reason required (GBR-SL-22). */
  cancelRequest: async (id: number, reason: string): Promise<PaymentRequestResponse> =>
    toPaymentRequest(await http.post<PaymentRequestDto, { reason: string }>(`/payment-requests/${id}/cancel`, { reason })),
  // POST /api/v1/payment-requests/{id}/confirm | KHỚP BE | UC-AC-10, GBR-AC-09
  /** AC-10: Evidence submitted only; locks the request and stores payment_allocation (FIFO, earliest delivery first). */
  confirmRequest: async (id: number, body: ConfirmPaymentRequest): Promise<PaymentRequestResponse> =>
    toPaymentRequest(await http.post<PaymentRequestDto, ConfirmPaymentRequest>(`/payment-requests/${id}/confirm`, body)),
  // POST /api/v1/payment-requests/{id}/reject | KHỚP BE | UC-AC-10, GBR-AC-09
  /** AC-10: Evidence submitted only; reason ≤ 255; the debt does not change. */
  rejectRequest: async (id: number, body: RejectPaymentRequest): Promise<PaymentRequestResponse> =>
    toPaymentRequest(await http.post<PaymentRequestDto, RejectPaymentRequest>(`/payment-requests/${id}/reject`, body)),
  // GET /api/v1/payment-requests/{id}/evidence/{fileId} | KHỚP BE (stream qua BE, cùng phạm vi với GET /payment-requests/{id}; file không public) | UC-AC-09, UC-SL-09
  /** One receipt file, read with the bearer token (an <img> / new tab cannot send it). */
  getEvidenceFile: async (id: number, fileId: number): Promise<Blob> =>
    (await apiClient.get<Blob>(`/payment-requests/${id}/evidence/${fileId}`, { responseType: 'blob' })).data,
  // GET /api/v1/payment-requests/{id}/allocation-preview | KHỚP BE | UC-AC-10, GBR-AC-09
  /** AC-10: allocation of `actualAmount` on the current balance, shown before confirming; nothing is saved. */
  previewAllocation: (id: number, actualAmount: number) =>
    http.get<PaymentAllocationPreview>(`/payment-requests/${id}/allocation-preview`, { params: { actualAmount } }),
  // GET /api/v1/settings/factory-bank-account | KHỚP BE (Sales, Dealer, Accountant) | GBR-SL-14
  /** Factory bank account from the system settings (GBR-SL-14); null when not set up (MSG-SL-21). */
  getFactoryBankAccount: () => http.get<FactoryBankAccount | null>('/settings/factory-bank-account'),
  // GET /api/v1/payment-requests/export | KHỚP BE (Excel theo PaymentRequestFilter, ≤ 10 000 dòng; PAYMENT_EXPORT) | UC-AC-11, GBR-AC-11
  /** UC-AC-11: every request matching the filter (no page); a file, not the JSON envelope. 422 EXPORT_NO_DATA / EXPORT_LIMIT_EXCEEDED. */
  exportRequests: async (filter: Omit<PaymentRequestFilter, 'page' | 'size' | 'sort'>) => {
    const response = await apiClient.get<Blob>('/payment-requests/export', { params: filter, responseType: 'blob' })
    return { blob: response.data, fileName: fileNameOf(response.headers['content-disposition'], 'IPOMS_Payments.xlsx') }
  },
}
