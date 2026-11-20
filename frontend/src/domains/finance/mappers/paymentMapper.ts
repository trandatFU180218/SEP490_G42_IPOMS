import type { FactoryBankAccount, PaymentRequestPageResponse, PaymentRequestResponse, PaymentRequestStatus } from '@/types/finance'

/**
 * PaymentRequestResponse of the BE (develop 3abe8a3, PaymentRequestController): same fields as the FE type except the
 * factory bank account, which only POST /payment-requests returns (BE THIẾU FIELD bankAccount on the detail).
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
