import { Button } from '@heroui/react'
import { Percent, ReceiptText, ShieldCheck, UserPlus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DateInput } from '@/components/common/DateInput'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { FilterBar } from '@/components/common/Toolbar'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { ApprovalRequestResponse, ApprovalRequestStatus, ApprovalRequestType } from '@/types/finance'
import { useDealers } from '@/domains/dealer/hooks/useDealerAccount'
import { ApprovalStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import { APPROVAL_STATUSES, APPROVAL_TYPES } from '@/domains/finance/constants/approvalPolicy'
import { useApprovalRequests } from '@/domains/finance/hooks/useApprovalRequests'
import { ApprovalValue, WaitingTime } from '../components/ApprovalValues'
import { APPROVAL_STATUS_TONE } from '@/domains/finance/constants/paymentPolicy'
import { DateTime } from '@/components/common/DateTime'

const ALL = 'ALL'
const TYPE_ICON = { NEW_DEALER_TERMS: UserPlus, DEALER_DISCOUNT: Percent, ORDER_DISCOUNT: ReceiptText, WARRANTY_PRICE: ShieldCheck } as const

/**
 * Approval Request List (Director): new dealer terms, dealer discount, order discount and warranty remake price in one
 * list. Default: Pending, oldest first, 20 per page, with the waiting time; a tile per type shows its pending count and
 * filters by it. Filters: type, status, Sales in charge, requested date range. A row opens the detail.
 */
export function ApprovalRequestListPage() {
  const { t } = useTranslation('finance'); const errorMessage = useApiErrorMessage(); const navigate = useNavigate()
  const [type, setType] = useState<ApprovalRequestType | typeof ALL>(ALL)
  const [status, setStatus] = useState<ApprovalRequestStatus | typeof ALL>('PENDING')
  const [sales, setSales] = useState(ALL)
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [page, setPage] = useState(0)
  const rangeError = from && to && from > to ? t('rangeError') : undefined
  const dealers = useDealers({ sort: 'dealerCode', page: 0, size: 200 })
  const salesOptions = [...new Map((dealers.data?.content ?? []).filter(row => row.salesEmployeeId !== null)
    .map(row => [String(row.salesEmployeeId), row.salesName ?? '-'])).entries()].map(([id, label]) => ({ id, label }))
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useApprovalRequests({
    type: type === ALL ? undefined : type, status: status === ALL ? undefined : status, salesEmployeeId: sales === ALL ? undefined : Number(sales),
    fromDate: from || undefined, toDate: to || undefined, sort: 'requestedAt,asc', page, size: 20,
  }, !rangeError)
  const reset = (apply: () => void) => { apply(); setPage(0) }
  const changed = type !== ALL || status !== 'PENDING' || sales !== ALL || from !== '' || to !== ''
  const clear = () => reset(() => { setType(ALL); setStatus('PENDING'); setSales(ALL); setFrom(''); setTo('') })

  const columns: DataTableColumn<ApprovalRequestResponse>[] = [
    { key: 'code', header: t('requests.columns.code'), cell: row => <span className="order-code order-code--link tabular-nums">{row.requestCode}</span> },
    { key: 'type', header: t('requests.columns.type'), cell: row => t(`requestType.${row.type}`) },
    { key: 'dealer', header: t('columns.dealer'), cell: row => <div className="grid"><span>{row.dealerName}</span><small className="tabular-nums">{row.dealerCode}</small></div> },
    { key: 'sales', header: t('approvals.columns.sales'), cell: row => row.salesName ?? '-' },
    { key: 'requested', header: t('approvals.columns.requested'), className: 'text-right', cell: row => <ApprovalValue row={row} side="requested" /> },
    { key: 'standard', header: t('approvals.columns.standard'), className: 'text-right', cell: row => <ApprovalValue row={row} side="standard" /> },
    { key: 'requestedAt', header: t('approvals.columns.requestedAt'), cell: row => <span className="tabular-nums"><DateTime value={row.requestedAt} /></span> },
    { key: 'waiting', header: t('approvals.columns.waiting'), cell: row => row.status === 'PENDING' ? <WaitingTime requestedAt={row.requestedAt} /> : '-' },
    { key: 'status', header: t('columns.status'), cell: row => <ApprovalStatusBadge status={row.status} /> },
  ]

  return <>
    <PageHeader title={t('approvals.title')} description={t('approvals.description')} />
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
    <StatStrip label={t('approvals.summary')}>
      {APPROVAL_TYPES.map(item => <StatTile key={item} label={t(`requestType.${item}`)} icon={TYPE_ICON[item]} hint={t('approvals.pendingHint')}
        value={data?.pendingByType.find(row => row.type === item)?.count} selected={type === item && status === 'PENDING'}
        onPress={() => reset(() => { setType(type === item ? ALL : item); setStatus('PENDING') })} />)}
    </StatStrip>
    <FilterBar label={t('approvals.filters')} className="items-start">
      <FilterSelect label={t('requests.columns.type')} value={type} className="sm:w-56" onChange={value => reset(() => setType(value as ApprovalRequestType | typeof ALL))}
        options={[{ id: ALL, label: t('approvals.allTypes') }, ...APPROVAL_TYPES.map(id => ({ id, label: t(`requestType.${id}`) }))]} />
      <FilterSelect label={t('columns.status')} value={status} onChange={value => reset(() => setStatus(value as ApprovalRequestStatus | typeof ALL))}
        options={[{ id: ALL, label: t('allStatuses') }, ...APPROVAL_STATUSES.map(id => ({ id, label: t(`approvalStatus.${id}`), tone: APPROVAL_STATUS_TONE[id] }))]} />
      <FilterSelect label={t('approvals.columns.sales')} value={sales} className="sm:w-56" onChange={value => reset(() => setSales(value))}
        options={[{ id: ALL, label: t('approvals.allSales') }, ...salesOptions]} />
      <DateInput compactLabel label={t('from')} value={from} max={to || undefined} onChange={value => reset(() => setFrom(value))} />
      <DateInput compactLabel label={t('to')} value={to} min={from || undefined} isInvalid={!!rangeError} errorMessage={rangeError} onChange={value => reset(() => setTo(value))} />
      {changed && <Button variant="ghost" onPress={clear}>{t('clear')}</Button>}
    </FilterBar>
    <DataTable columns={columns} data={rangeError ? [] : data?.content} getRowKey={row => row.id} isLoading={!rangeError && (isLoading || isFetching)} label={t('approvals.title')}
      emptyText={t('noMatches')} onRowClick={row => navigate(generatePath(ROUTES.APPROVAL_REQUEST_DETAIL, { requestId: String(row.id) }))} />
    {data && !rangeError && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
  </>
}
