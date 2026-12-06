import { Alert } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { useLocation, useParams } from 'react-router'
import { DetailRow, DetailRows } from '@/components/common/DetailGroups'
import { DetailLayout } from '@/components/common/DetailLayout'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import { formatCurrency, formatDate } from '@/utils/format'
import { BankTransferInstructions } from '@/domains/finance/components/BankTransferInstructions'
import { PaymentStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import { usePaymentRequest } from '@/domains/finance/hooks/usePaymentRequests'
import { PaymentAmountAside } from '@/domains/finance/components/PaymentAmountAside'

/**
 * Payment request detail of the dealer (UC-DE-10, CR-07), Head Office only, view only: code, status (dealer view,
 * GBR-DE-09), amount and amount in words, note, created date, Sales in charge with phone. By status:
 * Waiting for evidence = factory bank account + transfer content to copy (MSG-DE-10) + reminder to send the receipt to the
 * Sales (GBR-DE-10); Under review = "being checked by Accounting"; Confirmed = confirmed amount and receipt date;
 * Cancelled = contact the Sales. Evidence, rejection / cancellation reasons and internal notes are never shown.
 */
export function PaymentDetailPage() {
  const { t } = useTranslation('finance')
  const paymentId = Number(useParams().paymentId)
  const from = (useLocation().state as { from?: string } | null)?.from
  const back = { to: from ?? ROUTES.DEALER_PAYMENTS, label: t('detail.back') }
  const { data: request, isLoading, error } = usePaymentRequest(paymentId)

  if (isLoading) return <PageHeader title={t('loading')} back={back} />
  if (error || !request)
    return (
      <>
        <PageHeader title={t('detail.title')} back={back} />
        <EmptyState title={t('notFound')} />
      </>
    )
  const status = request.dealerStatus
  const note = { UNDER_REVIEW: t('detail.dealerUnderReview'), CANCELLED: t('detail.dealerCancelled') }[
    status as 'UNDER_REVIEW' | 'CANCELLED'
  ]

  return (
    <>
      <PageHeader title={t('detail.titleCode', { code: request.requestCode })} back={back} meta={<PaymentStatusBadge status={status} />} />
      {note && (
        <div className="mb-5">
          <Alert status={status === 'CANCELLED' ? 'default' : 'accent'}>
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>{note}</Alert.Description>
            </Alert.Content>
          </Alert>
        </div>
      )}
      {/* User 19/11 redesign: how to pay on the left (what the dealer has to do), the amount card on the right. */}
      <DetailLayout
        aside={
          <PaymentAmountAside
            request={request}
            rows={[
              status === 'CONFIRMED' && {
                label: t('columns.confirmedAmount'),
                value: formatCurrency(request.confirmedAmount),
                strong: true,
              },
              status === 'CONFIRMED' && { label: t('detail.receivedDate'), value: formatDate(request.receivedDate) },
            ]}
          />
        }
      >
        {status === 'WAITING_EVIDENCE' && (
          <Section title={t('detail.howToPay')}>
            <BankTransferInstructions
              account={request.bankAccount}
              transferContent={request.transferContent}
              copiedMessage={t('detail.copiedDealer')}
            />
            <div className="mt-4">
              <Alert status="accent">
                <Alert.Indicator />
                <Alert.Content>
                  <Alert.Description>{t('detail.dealerReminder')}</Alert.Description>
                </Alert.Content>
              </Alert>
            </div>
          </Section>
        )}
        <Section title={t('detail.info')}>
          <DetailRows>
            <DetailRow label={t('columns.code')}>
              <span className="font-semibold tabular-nums">{request.requestCode}</span>
            </DetailRow>
            <DetailRow label={t('columns.createdAt')} numeric>
              {formatDate(request.createdAt)}
            </DetailRow>
            <DetailRow label={t('columns.sales')}>
              {request.salesName}
              {request.salesPhone && <span className="block tabular-nums text-muted-foreground">{request.salesPhone}</span>}
            </DetailRow>
            <DetailRow label={t('detail.note')}>{request.note}</DetailRow>
          </DetailRows>
        </Section>
      </DetailLayout>
    </>
  )
}
