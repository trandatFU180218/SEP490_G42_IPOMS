import { Alert, Button } from '@heroui/react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate, useParams } from 'react-router'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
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
import { APPROVAL_REASON_MAX, RECENT_REQUESTS, canDecideApproval, decisionError } from '@/domains/finance/constants/approvalPolicy'
import { useApprovalRequest, useApprovalRequests, useDecideApproval } from '@/domains/finance/hooks/useApprovalRequests'
import { ApprovalValue, WaitingTime } from '../components/ApprovalValues'

type Decision = 'APPROVE' | 'REJECT'
interface CompareRow { key: string; label: string; requested: ReactNode; standard: ReactNode }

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
          message: stillHeld ? t('approvals.stillHeldCredit', { order: result.order?.orderCode }) : t(decision === 'APPROVE' ? 'approvals.approved' : 'approvals.rejected', { code: row.requestCode }) })
        setDecision(null)
      },
      onError: () => setDecision(null),
    })
  }

  const percent = (value: number | null) => <span className="tabular-nums">{formatPercent(value, 2)}</span>
  const money = (value: number | null) => <span className="tabular-nums">{value === null ? '-' : formatCurrency(value)}</span>
  const compare: CompareRow[] = row.type === 'WARRANTY_PRICE' && row.warranty ? [
    { key: 'eye', label: t('approvals.compare.pricePerEye'), requested: <ApprovalValue row={row} side="requested" />, standard: <ApprovalValue row={row} side="standard" /> },
    { key: 'total', label: t('approvals.compare.total', { count: row.warranty.eyes.length }), requested: money(row.warranty.requestedPrice * row.warranty.eyes.length), standard: money(row.warranty.standardPrice * row.warranty.eyes.length) },
  ] : [
    { key: 'discount', label: t(`approvals.compare.${row.type}`), requested: <ApprovalValue row={row} side="requested" />, standard: <ApprovalValue row={row} side="standard" /> },
    ...(row.type !== 'NEW_DEALER_TERMS' ? [{ key: 'max', label: t('approvals.compare.max'), requested: '-', standard: percent(row.maxDiscount) }] : []),
    ...(row.type === 'ORDER_DISCOUNT' ? [{ key: 'default', label: t('approvals.compare.dealerDefault'), requested: '-', standard: percent(row.currentDiscount) }] : []),
  ]
  const compareColumns: DataTableColumn<CompareRow>[] = [
    { key: 'label', header: t('approvals.compare.item'), cell: item => item.label },
    { key: 'requested', header: t('approvals.columns.requested'), className: 'text-right', cell: item => item.requested },
    { key: 'standard', header: t('approvals.columns.companyStandard'), className: 'text-right', cell: item => item.standard },
  ]
  const recentRows = (recent.data?.content ?? []).filter(item => item.id !== row.id).slice(0, RECENT_REQUESTS)
  const recentColumns: DataTableColumn<ApprovalRequestResponse>[] = [
    { key: 'code', header: t('requests.columns.code'), cell: item => <span className="order-code order-code--link tabular-nums">{item.requestCode}</span> },
    { key: 'type', header: t('requests.columns.type'), cell: item => t(`requestType.${item.type}`) },
    { key: 'requested', header: t('approvals.columns.requested'), className: 'text-right', cell: item => <ApprovalValue row={item} side="requested" /> },
    { key: 'at', header: t('approvals.columns.requestedAt'), cell: item => <span className="tabular-nums">{formatDateTime(item.requestedAt)}</span> },
    { key: 'status', header: t('columns.status'), cell: item => <ApprovalStatusBadge status={item.status} /> },
  ]
  const decided = row.status === 'APPROVED' || row.status === 'REJECTED'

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
        <DescriptionItem label={t('columns.dealer')}>{row.dealerName}<span className="block tabular-nums text-muted-foreground">{row.dealerCode}</span></DescriptionItem>
        <DescriptionItem label={t('approvals.columns.sales')}>{row.salesName ?? '-'}</DescriptionItem>
        <DescriptionItem label={t('requests.requestedBy')}>{row.requestedBy}<span className="block tabular-nums text-muted-foreground">{formatDateTime(row.requestedAt)}</span></DescriptionItem>
        {row.status === 'PENDING' && <DescriptionItem label={t('approvals.columns.waiting')}><WaitingTime requestedAt={row.requestedAt} /></DescriptionItem>}
        {row.order && <>
          <DescriptionItem label={t('requests.order')}><span className="order-code tabular-nums">{row.order.orderCode}</span>
            <span className="ml-2 inline-flex flex-wrap gap-1">
              {row.order.holdDiscount && <StatusBadge tone="warning">{t('approvals.holdDiscount')}</StatusBadge>}
              {row.order.holdCredit && <StatusBadge tone="warning">{t('approvals.holdCredit')}</StatusBadge>}
            </span></DescriptionItem>
          <DescriptionItem label={t('requests.orderTotal')}>{money(row.order.total)}</DescriptionItem>
        </>}
        {row.warranty && <>
          <DescriptionItem label={t('approvals.warranty.ticket')}><span className="tabular-nums">{row.warranty.ticketCode}</span></DescriptionItem>
          <DescriptionItem label={t('approvals.warranty.request')}><span className="tabular-nums">{row.warranty.warrantyRequestCode}</span></DescriptionItem>
          <DescriptionItem label={t('approvals.warranty.originalOrder')}><span className="order-code tabular-nums">{row.warranty.originalOrderCode}</span>
            <OrderFlags code={row.warranty.originalOrderCode} /></DescriptionItem>
          <DescriptionItem label={t('approvals.warranty.eyes')}>{row.warranty.eyes.map(eye => t(`approvals.eyes.${eye}`)).join(', ')}</DescriptionItem>
          <DescriptionItem label={t('approvals.warranty.qcResult')}>{t(`approvals.qcResult.${row.warranty.qcResult}`)}</DescriptionItem>
        </>}
      </DescriptionList>
    </Section>

    <Section title={t('approvals.compare.title')} description={t('approvals.compare.note')} flush>
      <DataTable columns={compareColumns} data={compare} getRowKey={item => item.key} label={t('approvals.compare.title')} />
    </Section>

    <Section title={t('requests.reason')}>
      <p className="whitespace-pre-line text-sm">{row.reason ?? '-'}</p>
    </Section>

    <Section title={t('approvals.recent', { count: RECENT_REQUESTS })} flush>
      <DataTable columns={recentColumns} data={recentRows} getRowKey={item => item.id} isLoading={recent.isLoading} label={t('approvals.recent', { count: RECENT_REQUESTS })}
        emptyText={t('approvals.noRecent')} onRowClick={item => navigate(generatePath(ROUTES.APPROVAL_REQUEST_DETAIL, { requestId: String(item.id) }))} />
    </Section>

    <ConfirmDialog open={decision !== null} title={t(decision === 'REJECT' ? 'approvals.rejectTitle' : 'approvals.approveTitle', { code: row.requestCode })}
      message={t(decision === 'REJECT' ? `approvals.rejectEffect.${row.type}` : `approvals.approveEffect.${row.type}`)}
      confirmLabel={t(decision === 'REJECT' ? 'approvals.reject' : 'approvals.approve')} cancelLabel={t('form.cancel')} tone={decision === 'REJECT' ? 'danger' : 'primary'}
      busy={decide.isPending} onConfirm={confirm} onClose={() => setDecision(null)}>
      <TextInput multiline label={t(decision === 'REJECT' ? 'approvals.reasonLabel' : 'approvals.noteLabel')} isRequired={decision === 'REJECT'} value={text} onChange={setText}
        maxLength={APPROVAL_REASON_MAX} error={error ? t(error, { max: APPROVAL_REASON_MAX }) : null} forceError={submitted} isDisabled={decide.isPending} />
    </ConfirmDialog>
  </>
}
