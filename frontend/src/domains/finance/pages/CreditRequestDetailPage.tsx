import { Alert, Button } from '@heroui/react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, generatePath, useNavigate, useParams } from 'react-router'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { EmptyState } from '@/components/common/EmptyState'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { StatusBadge } from '@/components/common/StatusBadge'
import { creditLimitMax, creditLimitMin } from '@/constants/creditRules'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { showFeedback } from '@/services/feedbackStore'
import type { CreditRequestResponse } from '@/types/finance'
import { formatCurrency, formatDateTime, formatPercent } from '@/utils/format'
import { ApprovalStatusBadge } from '../components/FinanceStatusBadges'
import { WaitingTime } from '../components/WaitingTime'
import { APPROVAL_REASON_MAX, RECENT_REQUESTS, canDecideApproval, creditAmount, creditDecisionErrors } from '../constants/approvalPolicy'
import { useCreditRequest, useCreditRequests, useDealerCreditNow, useDecideCredit } from '../hooks/useApprovalRequests'

type Decision = 'APPROVE' | 'REJECT'
interface FigureRow { key: string; label: string; then: ReactNode; now: ReactNode }

/**
 * Credit Request Detail + Review Credit Request (AC-06 / AC-07 bản 15; UC-AC-07, UC-AC-08), Accountant or Director.
 * Request facts, the dealer's credit figures "When requested" (snapshot, never changed) and "Now", the held order (code,
 * branch, order date, total, pairs) or the current and proposed limit, the Sales reason and the dealer's 5 latest
 * credit requests. Approve (optional note; a raise sets the approved limit, default = proposed, MIN…MAX_CREDIT_LIMIT) or
 * reject (reason required ≤ 500; a release rejects the order). The first decision is final: a 409 shows the message and
 * the page reloads (already decided, or the order is no longer on hold → Closed).
 */
export function CreditRequestDetailPage() {
  const { t } = useTranslation('finance'); const errorMessage = useApiErrorMessage(); const navigate = useNavigate()
  const id = Number(useParams().requestId)
  const query = useCreditRequest(id)
  const row = query.data
  const now = useDealerCreditNow(row?.dealerId)
  const recent = useCreditRequests({ dealerId: row?.dealerId, page: 0, size: RECENT_REQUESTS + 1 }, !!row)
  const decide = useDecideCredit()
  const [decision, setDecision] = useState<Decision | null>(null)
  const [text, setText] = useState('')
  const [limit, setLimit] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const back = { to: ROUTES.CREDIT_REQUESTS, label: t('credit.back') }

  if (query.isLoading) return <PageHeader title={t('loading')} back={back} />
  if (query.error || !row) return <><PageHeader title={t('requests.detailTitle')} back={back} /><EmptyState title={t('notFound')} /></>

  const min = creditLimitMin(), max = creditLimitMax()
  const open = (next: Decision) => { setDecision(next); setText(''); setLimit(String(row.proposedLimit ?? '')); setSubmitted(false); decide.reset() }
  const errors = decision ? creditDecisionErrors({ decision, type: row.type, text, approvedLimit: limit, min, max }) : {}
  const confirm = () => {
    setSubmitted(true)
    if (!decision || errors.text || errors.approvedLimit) return
    const approve = decision === 'APPROVE'
    decide.mutate({ id: row.id, approve, text, approvedLimit: approve && row.type === 'RAISE_LIMIT' ? Number(limit) : undefined, version: row.version }, {
      onSuccess: result => {
        // MSG-AC-21: the release is approved but the order is still waiting for the Director's discount decision.
        const stillHeld = approve && result.type === 'RELEASE_HELD_ORDER' && result.heldOrder?.holdDiscount
        showFeedback({ key: `credit-${row.id}-${decision}`, status: 'success',
          message: stillHeld ? t('credit.stillHeldDiscount', { code: row.requestCode, order: result.heldOrder?.orderCode }) : t(approve ? 'credit.approved' : 'credit.rejected', { code: row.requestCode }) })
        setDecision(null)
      },
      onError: () => setDecision(null),
    })
  }

  const money = (value: number | null | undefined) => <span className="tabular-nums">{value === null || value === undefined ? '-' : formatCurrency(value)}</span>
  const used = (creditUsed: number, creditLimit: number) => <span className="tabular-nums">{creditLimit > 0 ? formatPercent((creditUsed / creditLimit) * 100, 1) : '-'}</span>
  const snap = row.snapshot, current = now.data
  const figures: FigureRow[] = [
    { key: 'limit', label: t('credit.figures.creditLimit'), then: money(snap.creditLimit), now: money(current?.creditLimit) },
    { key: 'debt', label: t('credit.figures.currentDebt'), then: money(snap.currentDebt), now: money(current?.currentDebt) },
    { key: 'open', label: t('credit.figures.openOrders'), then: money(snap.openOrders), now: money(current?.openOrders) },
    { key: 'used', label: t('credit.figures.creditUsed'), then: money(snap.creditUsed), now: money(current?.creditUsed) },
    { key: 'available', label: t('credit.figures.available'), then: money(snap.availableCredit), now: money(current?.availableCredit) },
    { key: 'usedPercent', label: t('credit.figures.usedPercent'), then: used(snap.creditUsed, snap.creditLimit), now: current ? used(current.creditUsed, current.creditLimit) : '-' },
    { key: 'overdue', label: t('credit.figures.overdue'), then: <span className="tabular-nums">{t('credit.figures.overdueValue', { count: snap.overdueCount, amount: formatCurrency(snap.overdueAmount) })}</span>,
      now: current ? <span className="tabular-nums">{t('credit.figures.overdueValue', { count: current.overdueCount, amount: formatCurrency(current.overdueAmount) })}</span> : '-' },
  ]
  const figureColumns: DataTableColumn<FigureRow>[] = [
    { key: 'label', header: t('credit.figures.item'), cell: item => item.label },
    { key: 'then', header: t('credit.figures.then'), className: 'text-right', cell: item => item.then },
    { key: 'now', header: t('credit.figures.now'), className: 'text-right', cell: item => item.now },
  ]
  const recentRows = (recent.data?.content ?? []).filter(item => item.id !== row.id).slice(0, RECENT_REQUESTS)
  const recentColumns: DataTableColumn<CreditRequestResponse>[] = [
    { key: 'code', header: t('requests.columns.code'), cell: item => <span className="order-code order-code--link tabular-nums">{item.requestCode}</span> },
    { key: 'type', header: t('requests.columns.type'), cell: item => t(`requestType.${item.type}`) },
    { key: 'amount', header: t('credit.columns.amount'), className: 'text-right', cell: item => money(creditAmount(item)) },
    { key: 'at', header: t('approvals.columns.requestedAt'), cell: item => <span className="tabular-nums">{formatDateTime(item.requestedAt)}</span> },
    { key: 'decision', header: t('credit.decision'), cell: item => item.decidedBy ? <span>{item.decidedBy}<small className="block tabular-nums">{formatDateTime(item.decidedAt)}</small></span> : '-' },
    { key: 'status', header: t('columns.status'), cell: item => <ApprovalStatusBadge status={item.status} /> },
  ]
  const decided = row.status === 'APPROVED' || row.status === 'REJECTED'
  const order = row.heldOrder
  const effect = decision === 'REJECT'
    ? t(`credit.rejectEffect.${row.type}`, { order: order?.orderCode, amount: formatCurrency(snap.creditLimit), dealer: row.dealerName })
    : t(`credit.approveEffect.${row.type}`, { order: order?.orderCode, amount: formatCurrency(Number(limit) || 0), dealer: row.dealerName })

  return <>
    <PageHeader title={t('requests.titleCode', { code: row.requestCode })} back={back} meta={<ApprovalStatusBadge status={row.status} />}
      actions={canDecideApproval(row) ? <div className="flex flex-wrap gap-2">
        <Button variant="outline" onPress={() => open('REJECT')}>{t('approvals.reject')}</Button>
        <Button variant="primary" onPress={() => open('APPROVE')}>{t('approvals.approve')}</Button>
      </div> : undefined} />
    {decide.error && <FeedbackNotice status="danger" message={errorMessage(decide.error)} eventKey={decide.failureCount} />}
    {decided && <div className="mb-5"><Alert status={row.status === 'APPROVED' ? 'success' : 'danger'}><Alert.Indicator /><Alert.Content>
      <Alert.Title>{t(row.status === 'APPROVED' ? 'requests.approvedBy' : 'requests.rejectedBy', { by: row.decidedBy ?? '-', at: formatDateTime(row.decidedAt) })}</Alert.Title>
      <Alert.Description>{row.decisionNote ?? '-'}</Alert.Description></Alert.Content></Alert></div>}
    {row.status === 'CLOSED' && <div className="mb-5"><Alert status="default"><Alert.Indicator /><Alert.Content>
      <Alert.Title>{t('requests.closed')}</Alert.Title><Alert.Description>{row.closedReason ?? '-'}</Alert.Description></Alert.Content></Alert></div>}

    <Section title={t('requests.info')}>
      <DescriptionList columns={4}>
        <DescriptionItem label={t('requests.columns.type')}>{t(`requestType.${row.type}`)}</DescriptionItem>
        <DescriptionItem label={t('columns.dealer')}>{row.dealerName}<span className="flex flex-wrap items-center gap-1">
          <span className="tabular-nums text-muted-foreground">{row.dealerCode}</span>{row.dealerOverdue && <StatusBadge tone="danger">{t('credit.overdue')}</StatusBadge>}</span></DescriptionItem>
        <DescriptionItem label={t('approvals.columns.sales')}>{row.salesName ?? '-'}</DescriptionItem>
        <DescriptionItem label={t('requests.requestedBy')}>{row.requestedBy || t('credit.system')}<span className="block tabular-nums text-muted-foreground">{formatDateTime(row.requestedAt)}</span></DescriptionItem>
        {row.status === 'PENDING' && <DescriptionItem label={t('approvals.columns.waiting')}><WaitingTime requestedAt={row.requestedAt} /></DescriptionItem>}
        {order && <>
          <DescriptionItem label={t('requests.order')}>
            <Link className="order-code order-code--link tabular-nums" to={generatePath(ROUTES.ORDER_DETAIL, { orderId: String(order.orderId) })}>{order.orderCode}</Link>
            <span className="ml-2 inline-flex flex-wrap gap-1">
              {order.holdCredit && <StatusBadge tone="warning">{t('approvals.holdCredit')}</StatusBadge>}
              {order.holdDiscount && <StatusBadge tone="warning">{t('approvals.holdDiscount')}</StatusBadge>}
            </span></DescriptionItem>
          <DescriptionItem label={t('credit.branch')}>{order.branchName ?? t('credit.headOffice')}</DescriptionItem>
          <DescriptionItem label={t('credit.orderDate')}><span className="tabular-nums">{formatDateTime(order.submittedAt)}</span></DescriptionItem>
          <DescriptionItem label={t('requests.orderTotal')}>{money(order.total)}</DescriptionItem>
          <DescriptionItem label={t('credit.pairs')}><span className="tabular-nums">{order.pairCount ?? '-'}</span></DescriptionItem>
        </>}
        {row.type === 'RAISE_LIMIT' && <>
          <DescriptionItem label={t('credit.currentLimit')}>{money(current?.creditLimit)}</DescriptionItem>
          <DescriptionItem label={t('credit.proposedLimit')}><span className="font-semibold text-foreground">{money(row.proposedLimit)}</span></DescriptionItem>
          {row.status === 'APPROVED' && <DescriptionItem label={t('credit.approvedLimit')}>{money(row.approvedLimit)}</DescriptionItem>}
        </>}
      </DescriptionList>
    </Section>

    <Section title={t('credit.figures.title')} description={t('credit.figures.note', { pending: formatCurrency(current?.pendingPayments ?? 0) })} flush>
      <DataTable columns={figureColumns} data={figures} getRowKey={item => item.key} isLoading={now.isLoading} label={t('credit.figures.title')} />
    </Section>

    <Section title={t('credit.reason')}>
      <p className="whitespace-pre-line text-sm">{row.reason ?? '-'}</p>
    </Section>

    <Section title={t('credit.recent', { count: RECENT_REQUESTS })} flush>
      <DataTable columns={recentColumns} data={recentRows} getRowKey={item => item.id} isLoading={recent.isLoading} label={t('credit.recent', { count: RECENT_REQUESTS })}
        emptyText={t('approvals.noRecent')} onRowClick={item => navigate(generatePath(ROUTES.CREDIT_REQUEST_DETAIL, { requestId: String(item.id) }))} />
    </Section>

    <ConfirmDialog open={decision !== null} title={t(decision === 'REJECT' ? 'credit.rejectTitle' : 'credit.approveTitle', { code: row.requestCode })}
      message={effect} confirmLabel={t(decision === 'REJECT' ? 'approvals.reject' : 'approvals.approve')} cancelLabel={t('form.cancel')}
      tone={decision === 'REJECT' ? 'danger' : 'primary'} busy={decide.isPending} onConfirm={confirm} onClose={() => setDecision(null)}>
      <div className="grid gap-4">
        {decision === 'APPROVE' && row.type === 'RAISE_LIMIT' && <TextInput label={t('credit.approvedLimit')} isRequired inputMode="numeric" value={limit} onChange={setLimit}
          maxLength={15} error={errors.approvedLimit ? t(errors.approvedLimit, { min: formatCurrency(min), max: formatCurrency(max) }) : null} forceError={submitted} isDisabled={decide.isPending} />}
        <TextInput multiline label={t(decision === 'REJECT' ? 'approvals.reasonLabel' : 'approvals.noteLabel')} isRequired={decision === 'REJECT'} value={text} onChange={setText}
          maxLength={APPROVAL_REASON_MAX} error={errors.text ? t(errors.text, { max: APPROVAL_REASON_MAX }) : null} forceError={submitted} isDisabled={decide.isPending} />
      </div>
    </ConfirmDialog>
  </>
}
