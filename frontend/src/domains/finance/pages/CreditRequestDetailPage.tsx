import { Alert, Button } from '@heroui/react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, generatePath, useNavigate, useParams } from 'react-router'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DetailGroup, DetailGroups, DetailRow } from '@/components/common/DetailGroups'
import { KeyFigure, KeyFigures, ReasonBlock, ShareBar } from '@/components/common/DetailLayout'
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
import { approvalRequestApi } from '../api/approvalRequestApi'
import { DateTime } from '@/components/common/DateTime'

type Decision = 'APPROVE' | 'REJECT'
interface FigureRow { key: string; label: string; then: ReactNode; now: ReactNode }

/**
 * Credit Request Detail + Review Credit Request (UC-AC-06 / UC-AC-07 bản 15), Accountant or Director.
 * Request facts, the dealer's credit figures "When requested" (snapshot, never changed) and "Now", the held order (code,
 * branch, order date, total, pairs) or the current and proposed limit, the Sales reason and the dealer's 5 latest
 * credit requests. Approve (optional note; a raise sets the approved limit, default = proposed, MIN…MAX_CREDIT_LIMIT) or
 * reject (reason required ≤ 500; a release rejects the order). The first decision is final: a 409 shows the message and
 * the page reloads (already decided, or the order is no longer on hold → Closed).
 */
export function CreditRequestDetailPage() {
  const { t } = useTranslation('finance'); const errorMessage = useApiErrorMessage(); const navigate = useNavigate()
  const { t: tc } = useTranslation()
  // UC-AC-07 Exc 5.1: a request changed since the screen opened (409 STALE_DATA) was decided by someone else → MSG-AC-22.
  const decisionError = (error: Error & { code?: string }) => error.code === 'STALE_DATA' || error.code === 'OPTIMISTIC_LOCK'
    ? tc('errors.CREDIT_REQUEST_ALREADY_DECIDED') : errorMessage(error)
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
  // UC-AC-07 step 4: after the form, MSG-AC-18 / MSG-AC-19 is asked; closing it returns to the form with the data kept.
  const [confirmStep, setConfirmStep] = useState(false)
  const back = { to: ROUTES.CREDIT_REQUESTS, label: t('credit.back') }
  const openAttachment = (fileId: number) => {
    // Open the tab first (popup blockers), then point it at the file once read with the token.
    const tab = window.open('', '_blank')
    approvalRequestApi.getCreditAttachment(id, fileId)
      .then(blob => { if (tab) tab.location.href = URL.createObjectURL(blob) })
      .catch(() => { tab?.close(); showFeedback({ key: `attachment:${id}:${fileId}:${Date.now()}`, status: 'danger', message: t('evidence.fileError') }) })
  }

  if (query.isLoading) return <PageHeader title={t('loading')} back={back} />
  if (query.error || !row) return <><PageHeader title={t('requests.detailTitle')} back={back} /><EmptyState title={t('notFound')} /></>

  const min = creditLimitMin(), max = creditLimitMax()
  const open = (next: Decision) => { setDecision(next); setText(''); setLimit(String(row.proposedLimit ?? '')); setSubmitted(false); setConfirmStep(false); decide.reset() }
  const errors = decision ? creditDecisionErrors({ decision, type: row.type, text, approvedLimit: limit, min, max }) : {}
  const review = () => {
    setSubmitted(true)
    if (!decision || errors.text || errors.approvedLimit) return
    setConfirmStep(true)
  }
  const confirm = () => {
    if (!decision) return
    const approve = decision === 'APPROVE'
    decide.mutate({ id: row.id, approve, text, approvedLimit: approve && row.type === 'RAISE_LIMIT' ? Number(limit) : undefined, version: row.version }, {
      onSuccess: result => {
        // MSG-AC-21: the release is approved but the order is still waiting for the Director's discount decision.
        const stillHeld = approve && result.type === 'RELEASE_HELD_ORDER' && result.heldOrder?.holdDiscount
        const released = result.releasedOrderCodes ?? []
        // MSG-AC-20 / MSG-AC-21, plus MSG-AC-42 when the new limit released held orders (GBR-AC-16).
        const message = [stillHeld ? t('credit.stillHeldDiscount', { code: row.requestCode, order: result.heldOrder?.orderCode })
          : (approve ? t('credit.approved', { code: row.requestCode }) : t('credit.rejected', { code: row.requestCode })),
        released.length > 0 ? t('reconcile.heldOrdersReleased', { count: released.length, dealer: row.dealerName, codes: released.join(', ') }) : null]
          .filter(Boolean).join(' ')
        showFeedback({ key: `credit-${row.id}-${decision}`, status: 'success', message })
        setDecision(null)
        // UC-AC-07 step 8: back to the Credit Request List with its default view.
        navigate(ROUTES.CREDIT_REQUESTS)
      },
      onError: () => setDecision(null),
    })
  }

  const money = (value: number | null | undefined) => <span className="tabular-nums">{value === null || value === undefined ? '-' : formatCurrency(value)}</span>
  const used = (creditUsed: number, creditLimit: number) => <span className="tabular-nums">{creditLimit > 0 ? formatPercent((creditUsed / creditLimit) * 100, 1) : '-'}</span>
  const snap = row.snapshot, current = now.data
  // Share of the limit used: a fact of the figures (used > 100 % = over the limit), not a threshold of the screen.
  const share = (creditUsed: number, creditLimit: number) => creditLimit > 0 ? (creditUsed / creditLimit) * 100 : 0
  const usedThen = share(snap.creditUsed, snap.creditLimit), usedNow = current ? share(current.creditUsed, current.creditLimit) : 0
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
    { key: 'at', header: t('approvals.columns.requestedAt'), cell: item => <span className="tabular-nums"><DateTime value={item.requestedAt} /></span> },
    { key: 'decision', header: t('credit.decision'), cell: item => item.decidedBy ? <span>{item.decidedBy}<small className="block tabular-nums"><DateTime value={item.decidedAt} /></small></span> : '-' },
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
        <Button variant="primary" className="button--success" onPress={() => open('APPROVE')}>{t('approvals.approve')}</Button>
      </div> : undefined} />
    {decide.error && <FeedbackNotice status="danger" message={decisionError(decide.error)} eventKey={decide.failureCount} />}
    {decided && <div className="mb-5"><Alert status={row.status === 'APPROVED' ? 'success' : 'danger'}><Alert.Indicator /><Alert.Content>
      <Alert.Title>{row.status === 'APPROVED' ? t('requests.approvedBy', { by: row.decidedBy ?? '-', at: formatDateTime(row.decidedAt) }) : t('requests.rejectedBy', { by: row.decidedBy ?? '-', at: formatDateTime(row.decidedAt) })}</Alert.Title>
      <Alert.Description>{row.decisionNote ?? '-'}</Alert.Description></Alert.Content></Alert></div>}
    {row.status === 'CLOSED' && <div className="mb-5"><Alert status="default"><Alert.Indicator /><Alert.Content>
      <Alert.Title>{t('requests.closed')}</Alert.Title><Alert.Description>{row.closedReason ?? '-'}</Alert.Description></Alert.Content></Alert></div>}

    {/* User 19/11 redesign (bento): the figures the decision depends on as tiles on the page, then the grouped facts, the
        Sales reason as a quote, the credit table "when requested / now" and the dealer's latest requests. */}
    <div className="detail-layout grid gap-5">
      <KeyFigures label={t('credit.figures.title')}>
        {order
          ? <KeyFigure wide tone="accent" label={t('requests.orderTotal')} value={formatCurrency(order.total)}
            hint={t('requests.orderHint', { code: order.orderCode, pairs: order.pairCount ?? '-' })} />
          : <KeyFigure wide tone="accent" label={t('credit.proposedLimit')} value={row.proposedLimit == null ? '-' : formatCurrency(row.proposedLimit)}
            hint={t('requests.atNow', { value: current ? formatCurrency(current.creditLimit) : '-', label: t('credit.currentLimit') })} />}
        <KeyFigure label={t('credit.figures.available')} tone={(current?.availableCredit ?? 0) < 0 ? 'danger' : 'default'}
          value={current ? formatCurrency(current.availableCredit) : '-'} hint={t('requests.atRequest', { value: formatCurrency(snap.availableCredit) })} />
        <KeyFigure label={t('credit.figures.usedPercent')} tone={usedNow > 100 ? 'danger' : 'default'} value={current ? formatPercent(usedNow, 1) : '-'}
          hint={t('requests.atRequest', { value: formatPercent(usedThen, 1) })}>
          <ShareBar percent={usedNow} tone={usedNow > 100 ? 'danger' : 'default'} label={t('credit.figures.usedPercent')} />
        </KeyFigure>
      </KeyFigures>

      <Section title={t('requests.info')}>
        <DetailGroups>
          <DetailGroup title={t('requests.groups.request')}>
            <DetailRow label={t('requests.columns.type')}>{t(`requestType.${row.type}`)}</DetailRow>
            <DetailRow label={t('requests.requestedBy')}>{row.requestedBy || t('credit.system')}<span className="block tabular-nums text-muted-foreground"><DateTime value={row.requestedAt} /></span></DetailRow>
            {row.status === 'PENDING' && <DetailRow label={t('approvals.columns.waiting')}><WaitingTime requestedAt={row.requestedAt} /></DetailRow>}
          </DetailGroup>
          <DetailGroup title={t('requests.groups.dealer')}>
            <DetailRow label={t('columns.dealer')}>{row.dealerName}<span className="flex flex-wrap items-center gap-1">
              <span className="tabular-nums text-muted-foreground">{row.dealerCode}</span>{row.dealerOverdue && <StatusBadge tone="danger">{t('credit.overdue')}</StatusBadge>}</span></DetailRow>
            <DetailRow label={t('approvals.columns.sales')}>{row.salesName}</DetailRow>
          </DetailGroup>
          {order && <DetailGroup title={t('requests.groups.order')}>
            <DetailRow label={t('requests.order')}>
              <Link className="order-code order-code--link tabular-nums" to={generatePath(ROUTES.ORDER_DETAIL, { orderId: String(order.orderId) })}>{order.orderCode}</Link>
              <span className="mt-1 flex flex-wrap gap-1">
                {order.holdCredit && <StatusBadge tone="warning">{t('approvals.holdCredit')}</StatusBadge>}
                {order.holdDiscount && <StatusBadge tone="warning">{t('approvals.holdDiscount')}</StatusBadge>}
              </span></DetailRow>
            <DetailRow label={t('credit.branch')}>{order.branchName ?? t('credit.headOffice')}</DetailRow>
            <DetailRow label={t('credit.orderDate')} numeric><DateTime value={order.submittedAt} /></DetailRow>
            <DetailRow label={t('credit.pairs')} numeric>{order.pairCount}</DetailRow>
          </DetailGroup>}
          {row.type === 'RAISE_LIMIT' && <DetailGroup title={t('requests.groups.limit')}>
            <DetailRow label={t('credit.currentLimit')}>{money(current?.creditLimit)}</DetailRow>
            <DetailRow label={t('credit.proposedLimit')}><span className="font-semibold">{money(row.proposedLimit)}</span></DetailRow>
            {row.status === 'APPROVED' && <DetailRow label={t('credit.approvedLimit')}>{money(row.approvedLimit)}</DetailRow>}
          </DetailGroup>}
        </DetailGroups>
      </Section>

      <Section title={t('credit.reason')}>
        <ReasonBlock empty={t('requests.noReason')} author={<>{row.requestedBy || t('credit.system')} · <DateTime value={row.requestedAt} /></>}>{row.reason}</ReasonBlock>
        {/* UC-AC-06: attached files, read with the token and opened in a new tab (PDF / image) */}
        {(row.attachments?.length ?? 0) > 0 && <div className="mt-4">
          <p className="mb-2 text-sm font-semibold">{t('credit.attachments')}</p>
          <ul className="grid gap-1">{row.attachments?.map(file => <li key={file.id}>
            <Button variant="ghost" size="sm" onPress={() => openAttachment(file.id)}>{file.name}</Button>
          </li>)}</ul>
        </div>}
      </Section>

      <Section title={t('credit.figures.title')} description={t('credit.figures.note', { pending: formatCurrency(current?.pendingPayments ?? 0) })} flush>
        <DataTable columns={figureColumns} data={figures} getRowKey={item => item.key} isLoading={now.isLoading} label={t('credit.figures.title')} />
      </Section>
      <Section title={t('credit.recent', { count: RECENT_REQUESTS })} flush>
        <DataTable columns={recentColumns} data={recentRows} getRowKey={item => item.id} isLoading={recent.isLoading} label={t('credit.recent', { count: RECENT_REQUESTS })}
          emptyText={t('approvals.noRecent')} onRowClick={item => navigate(generatePath(ROUTES.CREDIT_REQUEST_DETAIL, { requestId: String(item.id) }))} />
      </Section>
    </div>

    {confirmStep ? <ConfirmDialog open={decision !== null} title={t('credit.confirmTitle')}
      message={t(decision === 'REJECT' ? 'credit.rejectConfirm' : 'credit.approveConfirm', { code: row.requestCode, effect })}
      confirmLabel={decision === 'REJECT' ? t('approvals.reject') : t('approvals.approve')} cancelLabel={tc('back')}
      tone={decision === 'REJECT' ? 'danger' : 'success'} busy={decide.isPending} onConfirm={confirm} onClose={() => setConfirmStep(false)} />
    : <ConfirmDialog open={decision !== null} title={decision === 'REJECT' ? t('credit.rejectTitle', { code: row.requestCode }) : t('credit.approveTitle', { code: row.requestCode })}
      message={effect} confirmLabel={decision === 'REJECT' ? t('approvals.reject') : t('approvals.approve')} cancelLabel={t('form.cancel')}
      tone={decision === 'REJECT' ? 'danger' : 'success'} onConfirm={review} onClose={() => setDecision(null)}>
      <div className="grid gap-4">
        {decision === 'APPROVE' && row.type === 'RAISE_LIMIT' && <TextInput label={t('credit.approvedLimit')} isRequired inputMode="numeric" value={limit} onChange={setLimit}
          maxLength={15} error={errors.approvedLimit ? t(errors.approvedLimit, { min: formatCurrency(min), max: formatCurrency(max) }) : null} forceError={submitted} />}
        <TextInput multiline label={decision === 'REJECT' ? t('approvals.reasonLabel') : t('approvals.noteLabel')} isRequired={decision === 'REJECT'} value={text} onChange={setText}
          maxLength={APPROVAL_REASON_MAX} error={errors.text ? t(errors.text, { max: APPROVAL_REASON_MAX }) : null} forceError={submitted} />
      </div>
    </ConfirmDialog>}
  </>
}
