import { Button } from '@heroui/react'
import { Ban, CircleCheck, CircleX, Clock3, Download, FileCheck2 } from 'lucide-react'
import { useState } from 'react'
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
import { useDebounce } from '@/hooks/useDebounce'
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
  const { t } = useTranslation('finance'); const errorMessage = useApiErrorMessage(); const navigate = useNavigate()
  const [params] = useSearchParams()
  const initialDealer = params.get('dealerId') ?? ALL
  const initialStatus: PaymentRequestStatus | typeof ALL = initialDealer === ALL ? 'EVIDENCE_SUBMITTED' : ALL
  const [keyword, setKeyword] = useState('')
  const [dealerId, setDealerId] = useState(initialDealer)
  const [sales, setSales] = useState(ALL)
  const [status, setStatus] = useState<PaymentRequestStatus | typeof ALL>(initialStatus)
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const [page, setPage] = useState(0)
  const search = useDebounce(keyword.trim())
  const dealers = useDealers({ sort: 'dealerCode', page: 0, size: 200 })
  const salesOptions = [...new Map((dealers.data?.content ?? []).filter(row => row.salesEmployeeId != null)
    .map(row => [String(row.salesEmployeeId), row.salesName ?? '-'])).entries()].map(([id, label]) => ({ id, label }))
  const rangeError = from && to && from > to ? t('rangeError') : undefined
  const filter = {
    keyword: search || undefined, dealerId: dealerId === ALL ? undefined : Number(dealerId), salesEmployeeId: sales === ALL ? undefined : Number(sales),
    status: status === ALL ? undefined : status, fromDate: from || undefined, toDate: to || undefined,
  }
  const { data, isLoading, isFetching, error, errorUpdatedAt } = usePaymentRequests({ ...filter, sort: 'evidenceSubmittedAt,asc', page, size: 20 }, !rangeError)
  const exportRequests = useExportPaymentRequests()
  const runExport = () => exportRequests.mutate(filter, { onError: failure => notify('danger', errorMessage(failure)) })
  const changed = keyword !== '' || dealerId !== initialDealer || sales !== ALL || status !== initialStatus || from !== '' || to !== ''
  const clear = () => { setKeyword(''); setDealerId(initialDealer); setSales(ALL); setStatus(initialStatus); setFrom(''); setTo(''); setPage(0) }
  const reset = (apply: () => void) => { apply(); setPage(0) }

  const columns: DataTableColumn<PaymentRequestResponse>[] = [
    { key: 'code', header: t('columns.code'), cell: row => <span className="order-code order-code--link tabular-nums">{row.requestCode}</span> },
    { key: 'dealer', header: t('columns.dealer'), cell: row => <div className="grid"><span>{row.dealerName}</span><small className="tabular-nums">{row.dealerCode}</small></div> },
    { key: 'sales', header: t('columns.sales'), cell: row => row.salesName ?? '-' },
    { key: 'amount', header: t('columns.amount'), className: 'text-right', cell: row => <span className="tabular-nums font-semibold text-foreground">{formatCurrency(row.amount)}</span> },
    { key: 'transfer', header: t('detail.transferContent'), cell: row => <span className="tabular-nums">{row.transferContent}</span> },
    { key: 'evidence', header: t('columns.evidenceAt'), cell: row => <span className="tabular-nums"><DateTime value={row.evidenceSubmittedAt} /></span> },
    { key: 'status', header: t('columns.status'), cell: row => <PaymentStatusBadge status={row.status} /> },
  ]

  return <>
    <PageHeader title={t('list.title')} description={t('reconcile.listDescription')} actions={<Button size="sm" variant="outline" isPending={exportRequests.isPending} isDisabled={!!rangeError} onPress={runExport}><Download className="size-4" aria-hidden="true" />{t('reconcile.export')}</Button>} />
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
    <StatStrip label={t('list.summary')}>
      {PAYMENT_REQUEST_STATUSES.map(state => {
        const row = data?.summary.find(item => item.status === state)
        return <StatTile key={state} label={t(`status.${state}`)} value={row ? formatCurrency(row.amount) : undefined} icon={STATUS_ICON[state]}
          hint={row ? t('list.count', { count: row.count }) : undefined} selected={status === state} onPress={() => reset(() => setStatus(status === state ? ALL : state))} />
      })}
    </StatStrip>
    <FilterBar label={t('list.filters')} className="items-start">
      <SearchField className="flex-1 basis-[240px]" label={t('list.salesSearch')} maxLength={PAYMENT_KEYWORD_MAX} value={keyword} onChange={event => reset(() => setKeyword(event.target.value))} />
      <FilterSelect label={t('columns.dealer')} value={dealerId} className="sm:w-56" onChange={value => reset(() => setDealerId(value))}
        options={[{ id: ALL, label: t('allDealers') }, ...(dealers.data?.content ?? []).map(row => ({ id: String(row.id), label: `${row.dealerCode} · ${row.dealerName}` }))]} />
      <FilterSelect label={t('columns.sales')} value={sales} className="sm:w-48" onChange={value => reset(() => setSales(value))}
        options={[{ id: ALL, label: t('reconcile.allSales') }, ...salesOptions]} />
      <FilterSelect label={t('columns.status')} value={status} onChange={value => reset(() => setStatus(value as PaymentRequestStatus | typeof ALL))}
        options={[{ id: ALL, label: t('allStatuses') }, ...PAYMENT_REQUEST_STATUSES.map(id => ({ id, label: t(`status.${id}`) }))]} />
      <DateInput compactLabel label={t('from')} value={from} max={to || undefined} onChange={value => reset(() => setFrom(value))} />
      <DateInput compactLabel label={t('to')} value={to} min={from || undefined} isInvalid={!!rangeError} errorMessage={rangeError} onChange={value => reset(() => setTo(value))} />
      {changed && <Button variant="ghost" onPress={clear}>{t('clear')}</Button>}
    </FilterBar>
    <DataTable columns={columns} data={rangeError ? [] : data?.content} getRowKey={row => row.id} isLoading={!rangeError && (isLoading || isFetching)} label={t('list.title')}
      emptyText={t('noMatches')} onRowClick={row => navigate(generatePath(ROUTES.PAYMENT_REQUEST_DETAIL, { requestId: String(row.id) }))} />
    {data && !rangeError && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
  </>
}
