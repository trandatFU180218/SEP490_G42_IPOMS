import { Button } from '@heroui/react'
import { LockOpen, TrendingUp } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate, useSearchParams } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DateInput } from '@/components/common/DateInput'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { SearchField } from '@/components/common/SearchField'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { StatusBadge } from '@/components/common/StatusBadge'
import { FilterBar } from '@/components/common/Toolbar'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useSearchForm } from '@/hooks/useSearchForm'
import type { ApprovalRequestStatus, CreditRequestResponse, CreditRequestType } from '@/types/finance'
import { formatCurrency } from '@/utils/format'
import { ApprovalStatusBadge } from '../components/FinanceStatusBadges'
import { WaitingTime } from '../components/WaitingTime'
import { APPROVAL_STATUSES, CREDIT_KEYWORD_MAX, CREDIT_REQUEST_TYPES, creditAmount } from '../constants/approvalPolicy'
import { useCreditDealers, useCreditRequests } from '../hooks/useApprovalRequests'
import { APPROVAL_STATUS_TONE } from '../constants/paymentPolicy'
import { DateTime } from '@/components/common/DateTime'

const ALL = 'ALL'
const TYPE_ICON = { RELEASE_HELD_ORDER: LockOpen, RAISE_LIMIT: TrendingUp } as const

/**
 * Credit Request List (View Credit Request List, UC-AC-05 bản 15), shared by the Accountant and the Director.
 * "Release held order" (created by the system when an order is held On Hold – Credit) and "Raise credit limit" (Sales,
 * UC-SL-12) in one list. Default: Pending, oldest first, 20 per page, waiting time; a tile per type shows its pending
 * count. Filters: keyword, type, status, dealer, Sales, requested date range. `?dealerId=` (from the dealer detail) shows
 * that dealer, all statuses. Dealers with an overdue order get the tag "Overdue" (no "Overdue > 3 months", file 00 §6).
 */
export function CreditRequestListPage() {
  const { t } = useTranslation('finance'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage(); const navigate = useNavigate()
  const [params] = useSearchParams()
  const fromDealer = params.get('dealerId')
  const defaultStatus: ApprovalRequestStatus | typeof ALL = fromDealer ? ALL : 'PENDING', defaultDealer = fromDealer ?? ALL
  // Filters apply on Search, from page 1 (UC-AC-05 step 4–5); a type tile applies at once.
  const form = useSearchForm({ keyword: '', type: ALL as CreditRequestType | typeof ALL, status: defaultStatus as ApprovalRequestStatus | typeof ALL, dealer: defaultDealer,
    sales: ALL, from: '', to: '' }, { key: 'requestedAt', direction: 'asc' })
  const { draft, applied, page, setPage } = form
  const rangeError = draft.from && draft.to && draft.from > draft.to ? t('rangeError') : undefined
  const dealers = useCreditDealers()
  const dealerOptions = (dealers.data?.content ?? []).map(row => ({ id: String(row.id), label: `${row.dealerCode} – ${row.name}` }))
  const salesOptions = [...new Map((dealers.data?.content ?? []).filter(row => row.salesEmployeeId != null)
    .map(row => [String(row.salesEmployeeId), row.salesName ?? '-'])).entries()].map(([id, label]) => ({ id, label }))
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useCreditRequests({
    keyword: applied.keyword.trim() || undefined, type: applied.type === ALL ? undefined : applied.type,
    status: applied.status === ALL ? undefined : applied.status, dealerId: applied.dealer === ALL ? undefined : Number(applied.dealer),
    salesEmployeeId: applied.sales === ALL ? undefined : Number(applied.sales),
    fromDate: applied.from || undefined, toDate: applied.to || undefined, sort: form.sortParam, page, size: 20,
  })
  const search = () => { if (!rangeError) form.search() }

  const columns: DataTableColumn<CreditRequestResponse>[] = [
    { key: 'code', header: t('requests.columns.code'), sortKey: 'requestCode', cell: row => <span className="order-code order-code--link tabular-nums">{row.requestCode}</span> },
    { key: 'type', header: t('requests.columns.type'), sortKey: 'requestType', cell: row => t(`requestType.${row.type}`) },
    { key: 'dealer', header: t('columns.dealer'), sortKey: 'dealer.name', cell: row => <div className="grid gap-1"><span>{row.dealerName}</span>
      <span className="flex flex-wrap items-center gap-1"><small className="tabular-nums">{row.dealerCode}</small>{row.dealerOverdue && <StatusBadge tone="danger">{t('credit.overdue')}</StatusBadge>}</span></div> },
    { key: 'sales', header: t('approvals.columns.sales'), cell: row => row.salesName ?? '-' },
    { key: 'order', header: t('requests.order'), cell: row => row.heldOrder ? <span className="order-code tabular-nums">{row.heldOrder.orderCode}</span> : '-' },
    { key: 'amount', header: t('credit.columns.amount'), className: 'text-right', cell: row => { const value = creditAmount(row); return <span className="tabular-nums">{value === null ? '-' : formatCurrency(value)}</span> } },
    { key: 'requestedBy', header: t('requests.requestedBy'), cell: row => row.requestedBy || t('credit.system') },
    { key: 'requestedAt', header: t('approvals.columns.requestedAt'), sortKey: 'requestedAt', cell: row => <span className="tabular-nums"><DateTime value={row.requestedAt} /></span> },
    { key: 'waiting', header: t('approvals.columns.waiting'), cell: row => row.status === 'PENDING' ? <WaitingTime requestedAt={row.requestedAt} /> : '-' },
    { key: 'status', header: t('columns.status'), sortKey: 'status', cell: row => <ApprovalStatusBadge status={row.status} /> },
  ]

  return <>
    <PageHeader title={t('credit.title')} description={t('credit.description')} />
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
    <StatStrip label={t('credit.summary')}>
      {CREDIT_REQUEST_TYPES.map(item => <StatTile key={item} label={t(`requestType.${item}`)} icon={TYPE_ICON[item]} hint={t('approvals.pendingHint')}
        value={data?.pendingByType.find(row => row.type === item)?.count} selected={applied.type === item && applied.status === 'PENDING'}
        onPress={() => form.applyNow({ type: applied.type === item ? ALL : item, status: 'PENDING' })} />)}
    </StatStrip>
    <FilterBar label={t('credit.filters')} className="items-start">
      <SearchField className="flex-1 basis-[240px]" label={t('credit.search')} maxLength={CREDIT_KEYWORD_MAX} value={draft.keyword}
        onChange={event => form.set('keyword', event.target.value)} onKeyDown={event => { if (event.key === 'Enter') search() }} />
      <FilterSelect label={t('requests.columns.type')} value={draft.type} className="sm:w-48" onChange={value => form.set('type', value as CreditRequestType | typeof ALL)}
        options={[{ id: ALL, label: t('approvals.allTypes') }, ...CREDIT_REQUEST_TYPES.map(id => ({ id, label: t(`requestType.${id}`) }))]} />
      <FilterSelect label={t('columns.status')} value={draft.status} onChange={value => form.set('status', value as ApprovalRequestStatus | typeof ALL)}
        options={[{ id: ALL, label: t('allStatuses') }, ...APPROVAL_STATUSES.map(id => ({ id, label: t(`approvalStatus.${id}`), tone: APPROVAL_STATUS_TONE[id] }))]} />
      <FilterSelect label={t('columns.dealer')} value={draft.dealer} className="sm:w-60" onChange={value => form.set('dealer', value)}
        options={[{ id: ALL, label: t('allDealers') }, ...dealerOptions]} />
      <FilterSelect label={t('approvals.columns.sales')} value={draft.sales} className="sm:w-52" onChange={value => form.set('sales', value)}
        options={[{ id: ALL, label: t('approvals.allSales') }, ...salesOptions]} />
      <DateInput compactLabel label={t('from')} value={draft.from} max={draft.to || undefined} onChange={value => form.set('from', value)} />
      <DateInput compactLabel label={t('to')} value={draft.to} min={draft.from || undefined} isInvalid={!!rangeError} errorMessage={rangeError} onChange={value => form.set('to', value)} />
      <Button variant="primary" isDisabled={!!rangeError} onPress={search}>{tc('search')}</Button>
      {form.changed && <Button variant="ghost" onPress={form.clear}>{t('clear')}</Button>}
    </FilterBar>
    <DataTable columns={columns} data={data?.content} getRowKey={row => row.id} isLoading={isLoading || isFetching} label={t('credit.title')} sort={form.sort} onSortChange={form.setSort}
      emptyText={t('noMatches')} onRowClick={row => navigate(generatePath(ROUTES.CREDIT_REQUEST_DETAIL, { requestId: String(row.id) }))} />
    {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
  </>
}
