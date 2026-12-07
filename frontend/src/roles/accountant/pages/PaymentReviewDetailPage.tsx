import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, Link, useLocation, useNavigate, useParams } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DetailGroup, DetailGroups, DetailRow } from '@/components/common/DetailGroups'
import { DetailLayout, KeyFigure, KeyFigures } from '@/components/common/DetailLayout'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import type { PaymentAllocationRow, PaymentRequestResponse } from '@/types/finance'
import { formatCurrency, formatDate } from '@/utils/format'
import { CreditStatusBadge } from '@/domains/dealer/components/DealerBadges'
import { useCreditStatus } from '@/domains/dealer/hooks/useDealerAccount'
import { EvidenceBlock } from '@/domains/finance/components/EvidenceBlock'
import { PaymentStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import { PaymentAmountAside } from '@/domains/finance/components/PaymentAmountAside'
import { ConfirmPaymentDialog, RejectPaymentDialog } from '@/domains/finance/components/ReconcilePaymentDialogs'
import { usePaymentRequest } from '@/domains/finance/hooks/usePaymentRequests'
import { DateTime } from '@/components/common/DateTime'

interface HistoryRow { key: string; at: string; label: string; by: string | null; detail: string | null }

/**
 * Status history of a payment request built from its timestamps (payment_request has no history table, decision 16/11):
 * created, each evidence submission and its rejection, confirmation, cancellation; oldest first.
 */
function historyOf(request: PaymentRequestResponse, t: (key: string, options?: Record<string, unknown>) => string): HistoryRow[] {
  const rows: HistoryRow[] = [{ key: 'created', at: request.createdAt, label: t('reconcile.history.created'), by: request.createdBy, detail: null }]
  for (const evidence of [...request.evidences].reverse()) {
    rows.push({ key: `e${evidence.id}`, at: evidence.submittedAt, label: t('reconcile.history.evidence'), by: evidence.submittedBy, detail: evidence.bankReference })
    if (evidence.rejectedAt) rows.push({ key: `r${evidence.id}`, at: evidence.rejectedAt, label: t('reconcile.history.rejected'), by: evidence.rejectedBy, detail: evidence.rejectReason })
  }
  if (request.confirmedAt) rows.push({ key: 'confirmed', at: request.confirmedAt, label: t('reconcile.history.confirmed'), by: request.confirmedBy,
    detail: formatCurrency(request.confirmedAmount) })
  if (request.cancelledAt) rows.push({ key: 'cancelled', at: request.cancelledAt, label: t('reconcile.history.cancelled'), by: request.cancelledBy, detail: request.cancelReason })
  return rows.sort((a, b) => a.at.localeCompare(b.at))
}

/**
 * View Payment Request Detail (AC-09 bản 15) + Reconcile (AC-10), Accountant: request, debt at creation, evidence with its
 * files, status history; the dealer's current debt (GBR-AC-03, calculated). Evidence submitted → Confirm / Reject, unless
 * the server says the user may not (four-eyes, GBR-AC-09). Confirmed / Rejected / Cancelled are read only; a confirmed one
 * shows the stored allocation (payment_allocation).
 */
export function PaymentReviewDetailPage() {
  const { t } = useTranslation('finance'); const { t: td } = useTranslation('dealer'); const navigate = useNavigate()
  const requestId = Number(useParams().requestId)
  const from = (useLocation().state as { from?: string } | null)?.from
  const back = { to: from ?? ROUTES.PAYMENT_REQUESTS, label: t('detail.back') }
  const { data: request, isLoading, error } = usePaymentRequest(requestId)
  const credit = useCreditStatus(request?.dealerId)
  const [dialog, setDialog] = useState<null | 'confirm' | 'reject'>(null)

  if (isLoading) return <PageHeader title={t('loading')} back={back} />
  if (error || !request) return <><PageHeader title={t('detail.title')} back={back} /><EmptyState title={t('notFound')} /></>
  const submitted = request.status === 'EVIDENCE_SUBMITTED'
  const [current, ...history] = request.evidences
  const allocationColumns: DataTableColumn<PaymentAllocationRow>[] = [
    { key: 'order', header: t('reconcile.order'), cell: row => <span className="order-code tabular-nums">{row.orderCode ?? row.rxOrderId}</span> },
    { key: 'amount', header: t('reconcile.allocated'), className: 'text-right', cell: row => <span className="tabular-nums">{formatCurrency(row.amount)}</span> },
  ]
  const historyColumns: DataTableColumn<HistoryRow>[] = [
    { key: 'at', header: t('reconcile.history.at'), cell: row => <span className="tabular-nums"><DateTime value={row.at} /></span> },
    { key: 'label', header: t('reconcile.history.change'), cell: row => row.label },
    { key: 'by', header: t('reconcile.history.by'), cell: row => row.by ?? '-' },
    { key: 'detail', header: t('reconcile.history.detail'), wrap: true, cell: row => row.detail ?? '-' },
  ]
  const allocated = (request.allocations ?? []).reduce((sum, row) => sum + row.amount, 0)
  const figures = credit.data

  return <>
    <PageHeader title={t('detail.titleCode', { code: request.requestCode })} back={back} meta={<PaymentStatusBadge status={request.status} />}
      actions={submitted ? <>
        <Button variant="danger-soft" isDisabled={!request.canDecide} onPress={() => setDialog('reject')}>{t('reconcile.reject')}</Button>
        <Button variant="primary" className="button--success" isDisabled={!request.canDecide} onPress={() => setDialog('confirm')}>{t('reconcile.confirm')}</Button>
      </> : undefined} />
    {submitted && !request.canDecide && <div className="mb-5"><Alert status="warning"><Alert.Indicator /><Alert.Content>
      <Alert.Description>{t('reconcile.ownPayment')}</Alert.Description></Alert.Content></Alert></div>}
    {/* User 19/11 redesign: amount card on the right; on the left the request facts, the dealer's credit as tiles, the allocation,
        the evidences and the history. */}
    <DetailLayout aside={<PaymentAmountAside request={request} rows={[
      { label: t('detail.debtAtCreation'), value: formatCurrency(request.debtAtCreation) },
      request.status === 'CONFIRMED' && { label: t('columns.confirmedAmount'), value: formatCurrency(request.confirmedAmount), strong: true },
      request.status === 'CONFIRMED' && { label: t('detail.receivedDate'), value: formatDate(request.receivedDate) },
      request.status === 'CONFIRMED' && { label: t('reconcile.bankRef'), value: request.bankRef ?? current?.bankReference ?? '-' },
    ]} />}>
      <Section title={t('detail.info')}>
        <DetailGroups>
          <DetailGroup title={t('detail.groups.request')}>
            <DetailRow label={t('columns.code')}><span className="font-semibold tabular-nums">{request.requestCode}</span></DetailRow>
            <DetailRow label={t('detail.transferContent')} numeric>{request.transferContent}</DetailRow>
            <DetailRow label={t('detail.createdBy')}>{request.createdBy}<span className="block tabular-nums text-muted-foreground"><DateTime value={request.createdAt} /></span></DetailRow>
            <DetailRow label={t('detail.note')}>{request.note}</DetailRow>
          </DetailGroup>
          <DetailGroup title={t('detail.groups.dealer')}>
            <DetailRow label={t('columns.dealer')}>
              <Link className="order-code--link" to={generatePath(ROUTES.DEALER_DETAIL, { dealerId: String(request.dealerId) })}>{request.dealerName}</Link>
              <span className="block tabular-nums text-muted-foreground">{request.dealerCode}</span>
            </DetailRow>
            <DetailRow label={t('columns.sales')}>{request.salesName}</DetailRow>
            {request.status === 'CONFIRMED' && <DetailRow label={t('detail.confirmedBy')}>{request.confirmedBy}<span className="block tabular-nums text-muted-foreground"><DateTime value={request.confirmedAt} /></span></DetailRow>}
          </DetailGroup>
        </DetailGroups>
      </Section>
      <KeyFigures label={t('reconcile.dealerCredit')}>
        <KeyFigure label={td('credit.debt')} value={figures ? formatCurrency(figures.currentDebt) : '-'}>{figures && <span><CreditStatusBadge status={figures.status} /></span>}</KeyFigure>
        <KeyFigure label={td('staff.openOrdersLabel')} value={figures ? formatCurrency(figures.openOrders) : '-'} />
        <KeyFigure label={td('staff.creditUsed')} value={figures ? formatCurrency(figures.creditUsed) : '-'}
          hint={figures ? t('reconcile.limit', { limit: formatCurrency(figures.creditLimit) }) : undefined} />
        <KeyFigure label={td('credit.available')} value={figures ? formatCurrency(figures.availableCredit) : '-'} tone={figures && figures.availableCredit < 0 ? 'danger' : 'default'}
          hint={figures && figures.overdueCount > 0 ? td('staff.overdueNote', { count: figures.overdueCount, amount: formatCurrency(figures.overdueAmount) }) : undefined} />
      </KeyFigures>
      {request.status === 'CONFIRMED' && <Section title={t('reconcile.allocationTitle')} description={t('reconcile.allocationNote', { amount: formatCurrency((request.confirmedAmount ?? 0) - allocated) })} flush>
        <DataTable columns={allocationColumns} data={request.allocations ?? []} getRowKey={row => row.rxOrderId} label={t('reconcile.allocationTitle')} emptyText={t('reconcile.noAllocation')} />
      </Section>}
      {current && <Section title={t('evidence.current')}><EvidenceBlock evidence={current} /></Section>}
      {history.length > 0 && <Section title={t('evidence.history')} description={t('evidence.historyNote')}>
        <div className="grid gap-5">{history.map(item => <div key={item.id} className="border-t border-separator pt-5 first:border-0 first:pt-0"><EvidenceBlock evidence={item} /></div>)}</div>
      </Section>}
      <Section title={t('reconcile.historyTitle')} flush>
        <DataTable columns={historyColumns} data={historyOf(request, t)} getRowKey={row => row.key} label={t('reconcile.historyTitle')} />
      </Section>
    </DetailLayout>
    {/* UC-AC-10 step 9: a saved decision returns to the Payment Request List with its default view (MSG-AC-27). */}
    {dialog === 'confirm' && <ConfirmPaymentDialog request={request} onClose={() => setDialog(null)} onDone={() => navigate(ROUTES.PAYMENT_REQUESTS)} />}
    {dialog === 'reject' && <RejectPaymentDialog request={request} onClose={() => setDialog(null)} onDone={() => navigate(ROUTES.PAYMENT_REQUESTS)} />}
  </>
}
