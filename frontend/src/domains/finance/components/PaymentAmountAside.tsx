import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { DetailAside, SummaryRows, type SummaryRow } from '@/components/common/DetailLayout'
import type { PaymentRequestResponse } from '@/types/finance'
import { formatCurrency } from '@/utils/format'
import { amountInWords } from '../utils/amountInWords'

/**
 * Summary card of a payment request detail (Sales, Accountant, Dealer; user 19/11 redesign): the requested amount in large with
 * the amount in words, then the lines the role may see (debt when created, confirmed amount, received date…).
 */
export function PaymentAmountAside({ request, rows, children }: { request: PaymentRequestResponse; rows: (SummaryRow | false | null | undefined)[]; children?: ReactNode }) {
  const { t, i18n } = useTranslation('finance')
  return <DetailAside title={t('columns.amount')}>
    <div className="amount-hero">
      <strong className="tabular-nums">{formatCurrency(request.amount)}</strong>
      <span>{amountInWords(request.amount, i18n.language)}</span>
    </div>
    {rows.some(Boolean) && <SummaryRows rows={rows} divided />}
    {children}
  </DetailAside>
}
