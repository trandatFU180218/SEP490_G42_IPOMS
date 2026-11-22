import type { FactoryBankAccount, PaymentRequestPageResponse, PaymentRequestResponse, PaymentRequestStatus } from '@/types/finance'

/**
 * PaymentRequestResponse of the BE (PaymentRequestController): same fields as the FE type; the detail carries the factory bank
 * account since develop 9cb3aa6 (null when the admin has not configured it).
 */
export type PaymentRequestDto = Omit<PaymentRequestResponse, 'bankAccount'> & { bankAccount?: FactoryBankAccount | null }
export type PaymentRequestPageDto = Omit<PaymentRequestPageResponse, 'content'> & { content: PaymentRequestDto[] }

/** POST /payment-requests answers with the new request only (the Sales screen reads id and requestCode). */
export interface PaymentRequestCreatedDto {
  id: number
  requestCode: string
  amount: number
  status: PaymentRequestStatus
  transferContent: string
  bankAccount: FactoryBankAccount | null
}

export const toPaymentRequest = (dto: PaymentRequestDto): PaymentRequestResponse => ({
  ...dto,
  bankAccount: dto.bankAccount ?? null,
  evidences: dto.evidences ?? [],
  allocations: dto.allocations ?? [],
})

export const toPaymentRequestPage = (page: PaymentRequestPageDto): PaymentRequestPageResponse =>
  ({ ...page, content: page.content.map(toPaymentRequest), summary: page.summary ?? [] })
