import { Button } from '@heroui/react'
import { Ban, CircleCheck, CircleX, Clock3, Download, FileCheck2 } from 'lucide-react'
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
import { FilterBar } from '@/components/common/Toolbar'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useSearchForm } from '@/hooks/useSearchForm'
import { notify } from '@/services/feedbackStore'
import type { PaymentRequestResponse, PaymentRequestStatus } from '@/types/finance'
import { formatCurrency } from '@/utils/format'
import { useDealers } from '@/domains/dealer/hooks/useDealerAccount'
import { PaymentStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import { PAYMENT_KEYWORD_MAX, PAYMENT_REQUEST_STATUSES } from '@/domains/finance/constants/paymentPolicy'
import { useExportPaymentRequests, usePaymentRequests } from '@/domains/finance/hooks/usePaymentRequests'
import { DateTime } from '@/components/common/DateTime'

const ALL = 'ALL'
const STATUS_ICON = { WAITING_EVIDENCE: Clock3, EVIDENCE_SUBMITTED: FileCheck2, CONFIRMED: CircleCheck, REJECTED: CircleX, CANCELLED: Ban } as const

/**
 * View Payment Request List (AC-08 bản 15; GBR-AC-10), Accountant: every dealer. Default Evidence submitted, oldest
 * evidence first, 20 per page; count and total by status of the filtered rows above the list (a tile filters by its status).
 * Keyword on request code, transfer content, dealer code or name (≤ 100); filters dealer, Sales, status, evidence date from ≤ to.
 * Export Excel (AC-11): every request of the current keyword and filters; MSG-AC-30 / 31 / 32 from the server error.
 * `?dealerId=` (from the dealer detail): that dealer, every status.
 */
export function PaymentReviewListPage() {
  const { t } = useTranslation('finance'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage(); const navigate = useNavigate()
  const [params] = useSearchParams()
  const initialDealer = params.get('dealerId') ?? ALL
  const initialStatus: PaymentRequestStatus | typeof ALL = initialDealer === ALL ? 'EVIDENCE_SUBMITTED' : ALL
  // Filters apply on Search, from page 1 (UC-AC-08 step 4–5); a status tile applies at once.
  const form = useSearchForm({ keyword: '', dealerId: initialDealer, sales: ALL, status: initialStatus as PaymentRequestStatus | typeof ALL, from: '', to: '' },
    { key: 'evidenceSubmittedAt', direction: 'asc' })
  const { draft, applied, page, setPage } = form
  const dealers = useDealers({ sort: 'dealerCode', page: 0, size: 200 })
  const salesOptions = [...new Map((dealers.data?.content ?? []).filter(row => row.salesEmployeeId != null)
    .map(row => [String(row.salesEmployeeId), row.salesName ?? '-'])).entries()].map(([id, label]) => ({ id, label }))
  const rangeError = draft.from && draft.to && draft.from > draft.to ? t('rangeError') : undefined
  const filter = {
    keyword: applied.keyword.trim() || undefined, dealerId: applied.dealerId === ALL ? undefined : Number(applied.dealerId),
    salesEmployeeId: applied.sales === ALL ? undefined : Number(applied.sales),
    status: applied.status === ALL ? undefined : applied.status, fromDate: applied.from || undefined, toDate: applied.to || undefined,
  }
  const { data, isLoading, isFetching, error, errorUpdatedAt } = usePaymentRequests({ ...filter, sort: form.sortParam, page, size: 20 })
  const exportRequests = useExportPaymentRequests()
  // UC-AC-11: the export follows the keyword and filters of the list (the applied ones).
  const runExport = () => exportRequests.mutate(filter, { onError: failure => notify('danger', errorMessage(failure)) })
  const search = () => { if (!rangeError) form.search() }

  const columns: DataTableColumn<PaymentRequestResponse>[] = [
    { key: 'code', header: t('columns.code'), sortKey: 'requestCode', cell: row => <span className="order-code order-code--link tabular-nums">{row.requestCode}</span> },
    { key: 'dealer', header: t('columns.dealer'), sortKey: 'dealer.name', cell: row => <div className="grid"><span>{row.dealerName}</span><small className="tabular-nums">{row.dealerCode}</small></div> },
    { key: 'sales', header: t('columns.sales'), cell: row => row.salesName ?? '-' },
    { key: 'amount', header: t('columns.amount'), sortKey: 'requestAmount', className: 'text-right', cell: row => <span className="tabular-nums font-semibold text-foreground">{formatCurrency(row.amount)}</span> },
    { key: 'transfer', header: t('detail.transferContent'), sortKey: 'transferContent', cell: row => <span className="tabular-nums">{row.transferContent}</span> },
    { key: 'evidence', header: t('columns.evidenceAt'), sortKey: 'evidenceSubmittedAt', cell: row => <span className="tabular-nums"><DateTime value={row.evidenceSubmittedAt} /></span> },
    { key: 'status', header: t('columns.status'), sortKey: 'status', cell: row => <PaymentStatusBadge status={row.status} /> },
  ]

  return <>
    <PageHeader title={t('list.title')} description={t('reconcile.listDescription')} actions={<Button size="sm" variant="outline" isPending={exportRequests.isPending} onPress={runExport}><Download className="size-4" aria-hidden="true" />{t('reconcile.export')}</Button>} />
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
    <StatStrip label={t('list.summary')}>
      {PAYMENT_REQUEST_STATUSES.map(state => {
        const row = data?.summary.find(item => item.status === state)
        return <StatTile key={state} label={t(`status.${state}`)} value={row ? formatCurrency(row.amount) : undefined} icon={STATUS_ICON[state]}
          hint={row ? t('list.count', { count: row.count }) : undefined} selected={applied.status === state} onPress={() => form.applyNow({ status: applied.status === state ? ALL : state })} />
      })}
    </StatStrip>
    <FilterBar label={t('list.filters')} className="items-start">
      <SearchField className="flex-1 basis-[240px]" label={t('list.salesSearch')} maxLength={PAYMENT_KEYWORD_MAX} value={draft.keyword} onChange={event => form.set('keyword', event.target.value)} onKeyDown={event => { if (event.key === 'Enter') search() }} />
      <FilterSelect label={t('columns.dealer')} value={draft.dealerId} className="sm:w-56" onChange={value => form.set('dealerId', value)}
        options={[{ id: ALL, label: t('allDealers') }, ...(dealers.data?.content ?? []).map(row => ({ id: String(row.id), label: `${row.dealerCode} · ${row.dealerName}` }))]} />
      <FilterSelect label={t('columns.sales')} value={draft.sales} className="sm:w-48" onChange={value => form.set('sales', value)}
        options={[{ id: ALL, label: t('reconcile.allSales') }, ...salesOptions]} />
      <FilterSelect label={t('columns.status')} value={draft.status} onChange={value => form.set('status', value as PaymentRequestStatus | typeof ALL)}
        options={[{ id: ALL, label: t('allStatuses') }, ...PAYMENT_REQUEST_STATUSES.map(id => ({ id, label: t(`status.${id}`) }))]} />
      <DateInput compactLabel label={t('from')} value={draft.from} max={draft.to || undefined} onChange={value => form.set('from', value)} />
      <DateInput compactLabel label={t('to')} value={draft.to} min={draft.from || undefined} isInvalid={!!rangeError} errorMessage={rangeError} onChange={value => form.set('to', value)} />
      <Button variant="primary" isDisabled={!!rangeError} onPress={search}>{tc('search')}</Button>
      {form.changed && <Button variant="ghost" onPress={form.clear}>{t('clear')}</Button>}
    </FilterBar>
    <DataTable columns={columns} data={data?.content} getRowKey={row => row.id} isLoading={isLoading || isFetching} label={t('list.title')} sort={form.sort} onSortChange={form.setSort}
      emptyText={t('noMatches')} onRowClick={row => navigate(generatePath(ROUTES.PAYMENT_REQUEST_DETAIL, { requestId: String(row.id) }))} />
    {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
  </>
}
