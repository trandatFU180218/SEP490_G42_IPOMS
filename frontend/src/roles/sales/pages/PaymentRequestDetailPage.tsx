import { Alert, Button } from '@heroui/react'
import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate, useParams } from 'react-router'
import { DetailGroup, DetailGroups, DetailRow } from '@/components/common/DetailGroups'
import { DetailLayout } from '@/components/common/DetailLayout'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import type { PaymentRequestResponse } from '@/types/finance'
import { formatCurrency, formatDate, formatDateTime } from '@/utils/format'
import { BankTransferInstructions } from '@/domains/finance/components/BankTransferInstructions'
import { EvidenceBlock } from '@/domains/finance/components/EvidenceBlock'
import { PaymentStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import { PAYMENT_ACTION_STATUSES } from '@/domains/finance/constants/paymentPolicy'
import { usePaymentRequest } from '@/domains/finance/hooks/usePaymentRequests'
import { PaymentAmountAside } from '@/domains/finance/components/PaymentAmountAside'
import { CancelPaymentRequestDialog } from '../components/CancelPaymentRequestDialog'
import { SubmitEvidenceDialog } from '../components/SubmitEvidenceDialog'
import { DateTime } from '@/components/common/DateTime'

/**
 * Payment request detail of the Sales (UC-SL-09, CR-07; GBR-SL-20): code, status, dealer, amount in figures and words,
 * note, transfer content + factory bank account (copy, MSG-SL-22), debt at creation, created by / at. By status:
 * Waiting for evidence = note that the debt changes only after Accounting confirms, Submit evidence, Cancel;
 * Evidence submitted = the evidence, "Waiting for Accounting confirmation", no action; Confirmed = evidence, confirmed by /
 * at, receipt date, confirmed amount; Rejected = evidence, rejected by / at, reason, Submit evidence, Cancel;
 * Cancelled = cancelled by / at, reason, "Create payment request" for the same dealer (UC-SL-17 flow 9.1).
 * Earlier evidence with its rejection reason is listed as history, newest first.
 */
export function PaymentRequestDetailPage() {
  const { t } = useTranslation('finance')
  const navigate = useNavigate()
  const requestId = Number(useParams().requestId)
  const from = (useLocation().state as { from?: string } | null)?.from
  const back = { to: from ?? ROUTES.PAYMENT_REQUESTS, label: t('detail.back') }
  const { data: request, isLoading, error } = usePaymentRequest(requestId)
  const [dialog, setDialog] = useState<null | 'evidence' | 'cancel'>(null)

  if (isLoading) return <PageHeader title={t('loading')} back={back} />
  if (error || !request)
    return (
      <>
        <PageHeader title={t('detail.title')} back={back} />
        <EmptyState title={t('notFound')} />
      </>
    )
  const actionable = PAYMENT_ACTION_STATUSES.includes(request.status)
  const [current, ...history] = request.evidences

  return (
    <>
      <PageHeader
        title={t('detail.titleCode', { code: request.requestCode })}
        back={back}
        meta={<PaymentStatusBadge status={request.status} />}
        actions={
          actionable ? (
            <>
              <Button variant="danger-soft" onPress={() => setDialog('cancel')}>
                {t('cancel.action')}
              </Button>
              <Button variant="primary" onPress={() => setDialog('evidence')}>
                {t('evidence.action')}
              </Button>
            </>
          ) : request.status === 'CANCELLED' ? (
            <Button variant="outline" onPress={() => navigate(`${ROUTES.PAYMENT_REQUEST_CREATE}?dealerId=${request.dealerId}`)}>
              <Plus size={15} aria-hidden="true" />
              {t('create.title')}
            </Button>
          ) : undefined
        }
      />
      <StatusNotice request={request} />
      {/* User 19/11 redesign: facts and the transfer / evidence on the left, the amount card on the right. */}
      <DetailLayout
        aside={
          <PaymentAmountAside
            request={request}
            rows={[
              { label: t('detail.debtAtCreation'), value: formatCurrency(request.debtAtCreation) },
              request.status === 'CONFIRMED' && {
                label: t('columns.confirmedAmount'),
                value: formatCurrency(request.confirmedAmount),
                strong: true,
              },
              request.status === 'CONFIRMED' && { label: t('detail.receivedDate'), value: formatDate(request.receivedDate) },
            ]}
          />
        }
      >
        <Section title={t('detail.info')}>
          <DetailGroups>
            <DetailGroup title={t('detail.groups.request')}>
              <DetailRow label={t('columns.code')}>
                <span className="font-semibold tabular-nums">{request.requestCode}</span>
              </DetailRow>
              <DetailRow label={t('detail.createdBy')}>
                {request.createdBy}
                <span className="block tabular-nums text-muted-foreground">
                  <DateTime value={request.createdAt} />
                </span>
              </DetailRow>
              <DetailRow label={t('detail.note')}>{request.note}</DetailRow>
            </DetailGroup>
            <DetailGroup title={t('detail.groups.dealer')}>
              <DetailRow label={t('columns.dealer')}>
                {request.dealerName}
                <span className="block tabular-nums text-muted-foreground">{request.dealerCode}</span>
              </DetailRow>
              {request.status === 'CONFIRMED' && (
                <DetailRow label={t('detail.confirmedBy')}>
                  {request.confirmedBy}
                  <span className="block tabular-nums text-muted-foreground">
                    <DateTime value={request.confirmedAt} />
                  </span>
                </DetailRow>
              )}
            </DetailGroup>
          </DetailGroups>
        </Section>
        {request.status !== 'CANCELLED' && (
          <Section title={t('detail.transfer')} description={t('detail.transferNote')}>
            <BankTransferInstructions
              account={request.bankAccount}
              transferContent={request.transferContent}
              copiedMessage={t('detail.copiedSales')}
            />
          </Section>
        )}
        {current && (
          <Section title={t('evidence.current')}>
            <EvidenceBlock evidence={current} showRejection={false} />
          </Section>
        )}
        {history.length > 0 && (
          <Section title={t('evidence.history')} description={t('evidence.historyNote')}>
            <div className="grid gap-5">
              {history.map(item => (
                <div key={item.id} className="border-t border-separator pt-5 first:border-0 first:pt-0">
                  <EvidenceBlock evidence={item} />
                </div>
              ))}
            </div>
          </Section>
        )}
      </DetailLayout>
      {dialog === 'evidence' && <SubmitEvidenceDialog request={request} onClose={() => setDialog(null)} />}
      {dialog === 'cancel' && <CancelPaymentRequestDialog request={request} onClose={() => setDialog(null)} />}
    </>
  )
}

/** Status line under the header (GBR-SL-20). */
function StatusNotice({ request }: { request: PaymentRequestResponse }) {
  const { t } = useTranslation('finance')
  const rejected = request.status === 'REJECTED' ? request.evidences[0] : undefined
  const notice = {
    WAITING_EVIDENCE: { status: 'accent' as const, title: undefined, text: t('detail.waitingNote') },
    EVIDENCE_SUBMITTED: { status: 'accent' as const, title: undefined, text: t('detail.waitingAccounting') },
    CONFIRMED: {
      status: 'success' as const,
      title: undefined,
      text: t('detail.confirmedNote', { amount: formatCurrency(request.confirmedAmount), date: formatDate(request.receivedDate) }),
    },
    REJECTED: {
      status: 'danger' as const,
      title: t('detail.rejectedTitle', { by: rejected?.rejectedBy ?? '-', at: formatDateTime(rejected?.rejectedAt) }),
      text: rejected?.rejectReason ?? '-',
    },
    CANCELLED: {
      status: 'default' as const,
      title: t('detail.cancelledTitle', { by: request.cancelledBy ?? '-', at: formatDateTime(request.cancelledAt) }),
      text: request.cancelReason ?? '-',
    },
  }[request.status]
  return (
    <div className="mb-5">
      <Alert status={notice.status}>
        <Alert.Indicator />
        <Alert.Content>
          {notice.title && <Alert.Title>{notice.title}</Alert.Title>}
          <Alert.Description>{notice.text}</Alert.Description>
        </Alert.Content>
      </Alert>
    </div>
  )
}
