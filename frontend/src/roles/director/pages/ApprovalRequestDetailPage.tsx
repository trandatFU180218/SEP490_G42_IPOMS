import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate, useParams } from 'react-router'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DetailGroup, DetailGroups, DetailRow } from '@/components/common/DetailGroups'
import { KeyFigure, KeyFigures, ReasonBlock } from '@/components/common/DetailLayout'
import { EmptyState } from '@/components/common/EmptyState'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { TextInput } from '@/components/common/FormFields'
import { OrderFlags } from '@/components/common/OrderCodeLabel'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { StatusBadge } from '@/components/common/StatusBadge'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { showFeedback } from '@/services/feedbackStore'
import type { ApprovalRequestResponse } from '@/types/finance'
import { formatCurrency, formatDateTime, formatPercent } from '@/utils/format'
import { ApprovalStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import { APPROVAL_REASON_MAX, RECENT_REQUESTS, canDecideApproval, decisionError, requestedVsStandard } from '@/domains/finance/constants/approvalPolicy'
import { useApprovalRequest, useApprovalRequests, useDecideApproval } from '@/domains/finance/hooks/useApprovalRequests'
import { ApprovalValue, WaitingTime } from '../components/ApprovalValues'
import { DateTime } from '@/components/common/DateTime'

type Decision = 'APPROVE' | 'REJECT'

/**
 * Approval Request Detail + Review Approval Request (Director). Requested terms next to the company standard (discount
 * in %, warranty remake price per eye), the order / warranty facts, the reason and the dealer's 5 latest requests.
 * Approve (optional note) or reject (reason required, ≤ 500); the first decision is final, a 409 shows the message and
 * reloads. An approved order discount may leave the order held for credit: the result says so.
 */
export function ApprovalRequestDetailPage() {
  const { t } = useTranslation('finance'); const errorMessage = useApiErrorMessage(); const navigate = useNavigate()
  const id = Number(useParams().requestId)
  const query = useApprovalRequest(id)
  const row = query.data
  const recent = useApprovalRequests({ dealerId: row?.dealerId, page: 0, size: RECENT_REQUESTS + 1 }, !!row)
  const decide = useDecideApproval()
  const [decision, setDecision] = useState<Decision | null>(null)
  const [text, setText] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const back = { to: ROUTES.APPROVAL_REQUESTS, label: t('approvals.back') }

  if (query.isLoading) return <PageHeader title={t('loading')} back={back} />
  if (query.error || !row) return <><PageHeader title={t('requests.detailTitle')} back={back} /><EmptyState title={t('notFound')} /></>

  const open = (next: Decision) => { setDecision(next); setText(''); setSubmitted(false); decide.reset() }
  const error = decision ? decisionError(decision, text) : null
  const confirm = () => {
    setSubmitted(true)
    if (!decision || error) return
    decide.mutate({ id: row.id, approve: decision === 'APPROVE', text, version: row.version }, {
      onSuccess: result => {
        const stillHeld = result.type === 'ORDER_DISCOUNT' && result.status === 'APPROVED' && result.order?.holdCredit
        // PENDING(notification): thêm "đã thông báo Sales và Kế toán" khi server gửi thông báo thật.
        showFeedback({ key: `approval-${row.id}-${decision}`, status: 'success',
          message: stillHeld ? t('approvals.stillHeldCredit', { order: result.order?.orderCode }) : (decision === 'APPROVE' ? t('approvals.approved', { code: row.requestCode }) : t('approvals.rejected', { code: row.requestCode })) })
        setDecision(null)
      },
      onError: () => setDecision(null),
    })
  }

  const money = (value: number | null) => <span className="tabular-nums">{value === null ? '-' : formatCurrency(value)}</span>
  // Requested value against the company standard (approvalPolicy), the same rule as ApprovalValue for "above the maximum".
  const values = requestedVsStandard(row)
  const valueText = (value: number | null) => value === null ? '-' : values.unit === 'PERCENT' ? formatPercent(value, 2) : t('approvals.perEye', { amount: formatCurrency(value) })
  const above = values.unit === 'PERCENT' && values.requested !== null && values.requested > row.maxDiscount
  const recentRows = (recent.data?.content ?? []).filter(item => item.id !== row.id).slice(0, RECENT_REQUESTS)
  const recentColumns: DataTableColumn<ApprovalRequestResponse>[] = [
    { key: 'code', header: t('requests.columns.code'), cell: item => <span className="order-code order-code--link tabular-nums">{item.requestCode}</span> },
    { key: 'type', header: t('requests.columns.type'), cell: item => t(`requestType.${item.type}`) },
    { key: 'requested', header: t('approvals.columns.requested'), className: 'text-right', cell: item => <ApprovalValue row={item} side="requested" /> },
    { key: 'at', header: t('approvals.columns.requestedAt'), cell: item => <span className="tabular-nums"><DateTime value={item.requestedAt} /></span> },
    { key: 'status', header: t('columns.status'), cell: item => <ApprovalStatusBadge status={item.status} /> },
  ]
  const decided = row.status === 'APPROVED' || row.status === 'REJECTED'

  return <>
    <PageHeader title={t('requests.titleCode', { code: row.requestCode })} back={back} meta={<ApprovalStatusBadge status={row.status} />}
      actions={canDecideApproval(row) ? <div className="flex flex-wrap gap-2">
        <Button variant="outline" onPress={() => open('REJECT')}>{t('approvals.reject')}</Button>
        <Button variant="primary" className="button--success" onPress={() => open('APPROVE')}>{t('approvals.approve')}</Button>
      </div> : undefined} />
    {decide.error && <FeedbackNotice status="danger" message={errorMessage(decide.error)} eventKey={decide.failureCount} />}
    {decided && <div className="mb-5"><Alert status={row.status === 'APPROVED' ? 'success' : 'danger'}><Alert.Indicator /><Alert.Content>
      <Alert.Title>{row.status === 'APPROVED' ? t('requests.approvedBy', { by: row.decidedBy ?? '-', at: formatDateTime(row.decidedAt) }) : t('requests.rejectedBy', { by: row.decidedBy ?? '-', at: formatDateTime(row.decidedAt) })}</Alert.Title>
      <Alert.Description>{row.decisionNote ?? '-'}</Alert.Description></Alert.Content></Alert></div>}
    {row.status === 'CLOSED' && <div className="mb-5"><Alert status="default"><Alert.Indicator /><Alert.Content>
      <Alert.Title>{t('requests.closed')}</Alert.Title><Alert.Description>{row.closedReason ?? '-'}</Alert.Description></Alert.Content></Alert></div>}

    {/* User 19/11 redesign (bento): requested value against the company standard and the figures around it as tiles on the
        page, then the grouped facts, the reason as a quote and the dealer's latest requests. */}
    <div className="detail-layout grid gap-5">
      <KeyFigures label={t('approvals.compare.title')}>
        <KeyFigure wide tone={above ? 'danger' : 'accent'} label={`${t('approvals.figures.requested')} · ${row.type === 'WARRANTY_PRICE' ? t('approvals.compare.pricePerEye') : t(`approvals.compare.${row.type}`)}`}
          value={valueText(values.requested)} hint={t('approvals.figures.standard', { value: valueText(values.standard) })} />
        {row.type !== 'NEW_DEALER_TERMS' && row.type !== 'WARRANTY_PRICE' && <KeyFigure label={t('approvals.compare.max')} value={formatPercent(row.maxDiscount, 2)} />}
        {row.type === 'ORDER_DISCOUNT' && <KeyFigure label={t('approvals.compare.dealerDefault')} value={formatPercent(row.currentDiscount, 2)} />}
        {row.order && <KeyFigure label={t('requests.orderTotal')} value={row.order.total === null ? '-' : formatCurrency(row.order.total)} hint={row.order.orderCode} />}
        {row.warranty && <KeyFigure label={t('approvals.compare.total', { count: row.warranty.eyes.length })} value={formatCurrency(row.warranty.requestedPrice * row.warranty.eyes.length)}
          hint={t('approvals.figures.standard', { value: formatCurrency(row.warranty.standardPrice * row.warranty.eyes.length) })} />}
        {row.status === 'PENDING' && <KeyFigure label={t('approvals.figures.waiting')} value={<WaitingTime requestedAt={row.requestedAt} />} />}
      </KeyFigures>

      <Section title={t('requests.info')}>
        <DetailGroups>
          <DetailGroup title={t('requests.groups.request')}>
            <DetailRow label={t('requests.columns.type')}>{t(`requestType.${row.type}`)}</DetailRow>
            <DetailRow label={t('requests.requestedBy')}>{row.requestedBy}<span className="block tabular-nums text-muted-foreground"><DateTime value={row.requestedAt} /></span></DetailRow>
          </DetailGroup>
          <DetailGroup title={t('requests.groups.dealer')}>
            <DetailRow label={t('columns.dealer')}>{row.dealerName}<span className="block tabular-nums text-muted-foreground">{row.dealerCode}</span></DetailRow>
            <DetailRow label={t('approvals.columns.sales')}>{row.salesName}</DetailRow>
          </DetailGroup>
          {row.order && <DetailGroup title={t('requests.groups.order')}>
            <DetailRow label={t('requests.order')}><span className="order-code tabular-nums">{row.order.orderCode}</span>
              <span className="mt-1 flex flex-wrap gap-1">
                {row.order.holdDiscount && <StatusBadge tone="warning">{t('approvals.holdDiscount')}</StatusBadge>}
                {row.order.holdCredit && <StatusBadge tone="warning">{t('approvals.holdCredit')}</StatusBadge>}
              </span></DetailRow>
            <DetailRow label={t('requests.orderTotal')}>{money(row.order.total)}</DetailRow>
          </DetailGroup>}
          {row.warranty && <DetailGroup title={t('requests.groups.warranty')}>
            <DetailRow label={t('approvals.warranty.ticket')} numeric>{row.warranty.ticketCode}</DetailRow>
            <DetailRow label={t('approvals.warranty.request')} numeric>{row.warranty.warrantyRequestCode}</DetailRow>
            <DetailRow label={t('approvals.warranty.originalOrder')}><span className="order-code tabular-nums">{row.warranty.originalOrderCode}</span>
              <OrderFlags code={row.warranty.originalOrderCode} /></DetailRow>
            <DetailRow label={t('approvals.warranty.eyes')}>{row.warranty.eyes.map(eye => t(`approvals.eyes.${eye}`)).join(', ')}</DetailRow>
            <DetailRow label={t('approvals.warranty.qcResult')}>{t(`approvals.qcResult.${row.warranty.qcResult}`)}</DetailRow>
          </DetailGroup>}
        </DetailGroups>
      </Section>

      <Section title={t('requests.reason')}>
        <ReasonBlock empty={t('requests.noReason')} author={<>{row.requestedBy} · <DateTime value={row.requestedAt} /></>}>{row.reason}</ReasonBlock>
      </Section>

      <Section title={t('approvals.recent', { count: RECENT_REQUESTS })} flush>
        <DataTable columns={recentColumns} data={recentRows} getRowKey={item => item.id} isLoading={recent.isLoading} label={t('approvals.recent', { count: RECENT_REQUESTS })}
          emptyText={t('approvals.noRecent')} onRowClick={item => navigate(generatePath(ROUTES.APPROVAL_REQUEST_DETAIL, { requestId: String(item.id) }))} />
      </Section>
    </div>

    <ConfirmDialog open={decision !== null} title={decision === 'REJECT' ? t('approvals.rejectTitle', { code: row.requestCode }) : t('approvals.approveTitle', { code: row.requestCode })}
      message={t(decision === 'REJECT' ? `approvals.rejectEffect.${row.type}` : `approvals.approveEffect.${row.type}`)}
      confirmLabel={decision === 'REJECT' ? t('approvals.reject') : t('approvals.approve')} cancelLabel={t('form.cancel')} tone={decision === 'REJECT' ? 'danger' : 'success'}
      busy={decide.isPending} onConfirm={confirm} onClose={() => setDecision(null)}>
      <TextInput multiline label={decision === 'REJECT' ? t('approvals.reasonLabel') : t('approvals.noteLabel')} isRequired={decision === 'REJECT'} value={text} onChange={setText}
        maxLength={APPROVAL_REASON_MAX} error={error ? t(error, { max: APPROVAL_REASON_MAX }) : null} forceError={submitted} isDisabled={decide.isPending} />
    </ConfirmDialog>
  </>
}
