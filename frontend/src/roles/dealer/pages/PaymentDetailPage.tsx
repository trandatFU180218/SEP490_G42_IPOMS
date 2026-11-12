import { Alert } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { useLocation, useParams } from 'react-router'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import { formatCurrency, formatDate } from '@/utils/format'
import { BankTransferInstructions } from '@/domains/finance/components/BankTransferInstructions'
import { PaymentStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import { usePaymentRequest } from '@/domains/finance/hooks/usePaymentRequests'
import { amountInWords } from '@/domains/finance/utils/amountInWords'

/**
 * Payment request detail of the dealer (UC-DE-10, CR-07), Head Office only, view only: code, status (dealer view,
 * GBR-DE-09), amount and amount in words, note, created date, Sales in charge with phone. By status:
 * Waiting for evidence = factory bank account + transfer content to copy (MSG-DE-10) + reminder to send the receipt to the
 * Sales (GBR-DE-10); Under review = "being checked by Accounting"; Confirmed = confirmed amount and receipt date;
 * Cancelled = contact the Sales. Evidence, rejection / cancellation reasons and internal notes are never shown.
 */
export function PaymentDetailPage() {
  const { t, i18n } = useTranslation('finance')
  const paymentId = Number(useParams().paymentId)
  const from = (useLocation().state as { from?: string } | null)?.from
  const back = { to: from ?? ROUTES.DEALER_PAYMENTS, label: t('detail.back') }
  const { data: request, isLoading, error } = usePaymentRequest(paymentId)

  if (isLoading) return <PageHeader title={t('loading')} back={back} />
  if (error || !request) return <><PageHeader title={t('detail.title')} back={back} /><EmptyState title={t('notFound')} /></>
  const status = request.dealerStatus
  const note = { UNDER_REVIEW: t('detail.dealerUnderReview'), CANCELLED: t('detail.dealerCancelled') }[status as 'UNDER_REVIEW' | 'CANCELLED']

  return <>
    <PageHeader title={t('detail.titleCode', { code: request.requestCode })} back={back} meta={<PaymentStatusBadge status={status} />} />
    {note && <div className="mb-5"><Alert status={status === 'CANCELLED' ? 'default' : 'accent'}><Alert.Indicator /><Alert.Content>
      <Alert.Description>{note}</Alert.Description></Alert.Content></Alert></div>}
    <Section title={t('detail.info')}>
      <DescriptionList columns={3}>
        <DescriptionItem label={t('columns.code')}><span className="font-semibold tabular-nums text-foreground">{request.requestCode}</span></DescriptionItem>
        <DescriptionItem label={t('columns.createdAt')}><span className="tabular-nums">{formatDate(request.createdAt)}</span></DescriptionItem>
        <DescriptionItem label={t('columns.sales')}>{request.salesName ?? '-'}{request.salesPhone && <span className="block tabular-nums text-muted-foreground">{request.salesPhone}</span>}</DescriptionItem>
        <DescriptionItem label={t('columns.amount')} wide>
          <strong className="text-lg tabular-nums text-foreground">{formatCurrency(request.amount)}</strong>
          <span className="block text-muted-foreground">{amountInWords(request.amount, i18n.language)}</span>
        </DescriptionItem>
        <DescriptionItem label={t('detail.note')}>{request.note ?? '-'}</DescriptionItem>
        {status === 'CONFIRMED' && <>
          <DescriptionItem label={t('columns.confirmedAmount')}><span className="font-semibold tabular-nums text-foreground">{formatCurrency(request.confirmedAmount)}</span></DescriptionItem>
          <DescriptionItem label={t('detail.receivedDate')}><span className="tabular-nums">{formatDate(request.receivedDate)}</span></DescriptionItem>
        </>}
      </DescriptionList>
    </Section>
    {status === 'WAITING_FOR_EVIDENCE' && <Section title={t('detail.howToPay')}>
      <BankTransferInstructions account={request.bankAccount} transferContent={request.transferContent} copiedMessage={t('detail.copiedDealer')} />
      <div className="mt-4"><Alert status="accent"><Alert.Indicator /><Alert.Content><Alert.Description>{t('detail.dealerReminder')}</Alert.Description></Alert.Content></Alert></div>
    </Section>}
  </>
}
