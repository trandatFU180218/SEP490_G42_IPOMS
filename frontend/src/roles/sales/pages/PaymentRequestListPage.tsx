import { Button } from '@heroui/react'
import { Ban, CircleCheck, CircleX, Clock3, FileCheck2, Plus } from 'lucide-react'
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
import type { PaymentRequestResponse, PaymentRequestStatus } from '@/types/finance'
import { formatCurrency, formatDate } from '@/utils/format'
import { useDealers } from '@/domains/dealer/hooks/useDealerAccount'
import { PaymentStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import { PAYMENT_KEYWORD_MAX, PAYMENT_REQUEST_STATUSES, PAYMENT_STATUS_TONE } from '@/domains/finance/constants/paymentPolicy'
import { usePaymentRequests } from '@/domains/finance/hooks/usePaymentRequests'
import { currentMonthRange } from '@/domains/finance/utils/paymentDates'
import { DateTime } from '@/components/common/DateTime'

const ALL = 'ALL'
const STATUS_ICON = {
  WAITING_EVIDENCE: Clock3,
  EVIDENCE_SUBMITTED: FileCheck2,
  CONFIRMED: CircleCheck,
  REJECTED: CircleX,
  CANCELLED: Ban,
} as const

/**
 * Payment requests of the assigned dealers (UC-SL-08, CR-07). Default: created in the current month, all statuses, newest
 * first, 20 per page (GBR-SL-18); count and total by status above the list, a tile filters by its status (flow 3.2).
 * Keyword on request code, transfer content, dealer code or name (≤ 100); filters dealer (assigned only), status,
 * created from ≤ to (GBR-SL-19). Opened from a dealer (`?dealerId=`, flow 1.1): that dealer, all dates.
 */
export function PaymentRequestListPage() {
  const { t } = useTranslation('finance')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const initialDealer = params.get('dealerId') ?? ALL
  const month = currentMonthRange()
  const defaults = initialDealer === ALL ? month : { from: '', to: '' }
  const [keyword, setKeyword] = useState('')
  const [dealerId, setDealerId] = useState(initialDealer)
  const [status, setStatus] = useState<PaymentRequestStatus | typeof ALL>(ALL)
  const [from, setFrom] = useState(defaults.from)
  const [to, setTo] = useState(defaults.to)
  const [page, setPage] = useState(0)
  const search = useDebounce(keyword.trim())
  const dealers = useDealers({ sort: 'dealerCode', page: 0, size: 200 })
  const rangeError = from && to && from > to ? t('rangeError') : undefined
  const { data, isLoading, isFetching, error, errorUpdatedAt } = usePaymentRequests(
    {
      keyword: search || undefined,
      dealerId: dealerId === ALL ? undefined : Number(dealerId),
      status: status === ALL ? undefined : status,
      fromDate: from || undefined,
      toDate: to || undefined,
      page,
      size: 20,
    },
    !rangeError,
  )
  const changed = keyword !== '' || dealerId !== ALL || status !== ALL || from !== month.from || to !== month.to
  const clear = () => {
    setKeyword('')
    setDealerId(ALL)
    setStatus(ALL)
    setFrom(month.from)
    setTo(month.to)
    setPage(0)
  }
  const reset = (apply: () => void) => {
    apply()
    setPage(0)
  }

  const columns: DataTableColumn<PaymentRequestResponse>[] = [
    {
      key: 'code',
      header: t('columns.code'),
      cell: row => <span className="order-code order-code--link tabular-nums">{row.requestCode}</span>,
    },
    {
      key: 'dealer',
      header: t('columns.dealer'),
      cell: row => (
        <div className="grid">
          <span>{row.dealerName}</span>
          <small className="tabular-nums">{row.dealerCode}</small>
        </div>
      ),
    },
    {
      key: 'amount',
      header: t('columns.amount'),
      className: 'text-right',
      cell: row => <span className="tabular-nums font-semibold text-foreground">{formatCurrency(row.amount)}</span>,
    },
    { key: 'created', header: t('columns.createdAt'), cell: row => <span className="tabular-nums">{formatDate(row.createdAt)}</span> },
    { key: 'status', header: t('columns.status'), cell: row => <PaymentStatusBadge status={row.status} /> },
    {
      key: 'evidence',
      header: t('columns.evidenceAt'),
      cell: row => (
        <span className="tabular-nums">
          <DateTime value={row.evidenceSubmittedAt} />
        </span>
      ),
    },
    {
      key: 'confirmed',
      header: t('columns.confirmedAmount'),
      className: 'text-right',
      cell: row => (row.status === 'CONFIRMED' ? <span className="tabular-nums">{formatCurrency(row.confirmedAmount)}</span> : '-'),
    },
  ]

  return (
    <>
      <PageHeader
        title={t('list.title')}
        description={t('list.salesDescription')}
        actions={
          <Button
            variant="primary"
            onPress={() =>
              navigate(dealerId === ALL ? ROUTES.PAYMENT_REQUEST_CREATE : `${ROUTES.PAYMENT_REQUEST_CREATE}?dealerId=${dealerId}`)
            }
          >
            <Plus size={15} aria-hidden="true" />
            {t('create.title')}
          </Button>
        }
      />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      <StatStrip label={t('list.summary')}>
        {PAYMENT_REQUEST_STATUSES.map(state => {
          const row = data?.summary.find(item => item.status === state)
          return (
            <StatTile
              key={state}
              label={t(`status.${state}`)}
              value={row ? formatCurrency(row.amount) : undefined}
              icon={STATUS_ICON[state]}
              hint={row ? t('list.count', { count: row.count }) : undefined}
              selected={status === state}
              onPress={() => reset(() => setStatus(status === state ? ALL : state))}
            />
          )
        })}
      </StatStrip>
      <FilterBar label={t('list.filters')} className="items-start">
        <SearchField
          className="flex-1 basis-[240px]"
          label={t('list.salesSearch')}
          maxLength={PAYMENT_KEYWORD_MAX}
          value={keyword}
          onChange={event => reset(() => setKeyword(event.target.value))}
        />
        <FilterSelect
          label={t('columns.dealer')}
          value={dealerId}
          className="sm:w-56"
          onChange={value => reset(() => setDealerId(value))}
          options={[
            { id: ALL, label: t('allDealers') },
            ...(dealers.data?.content ?? []).map(row => ({ id: String(row.id), label: `${row.dealerCode} · ${row.dealerName}` })),
          ]}
        />
        <FilterSelect
          label={t('columns.status')}
          value={status}
          onChange={value => reset(() => setStatus(value as PaymentRequestStatus | typeof ALL))}
          options={[
            { id: ALL, label: t('allStatuses') },
            ...PAYMENT_REQUEST_STATUSES.map(id => ({ id, label: t(`status.${id}`), tone: PAYMENT_STATUS_TONE[id] })),
          ]}
        />
        <DateInput compactLabel label={t('from')} value={from} max={to || undefined} onChange={value => reset(() => setFrom(value))} />
        <DateInput
          compactLabel
          label={t('to')}
          value={to}
          min={from || undefined}
          isInvalid={!!rangeError}
          errorMessage={rangeError}
          onChange={value => reset(() => setTo(value))}
        />
        {changed && (
          <Button variant="ghost" onPress={clear}>
            {t('clear')}
          </Button>
        )}
      </FilterBar>
      <DataTable
        columns={columns}
        data={rangeError ? [] : data?.content}
        getRowKey={row => row.id}
        isLoading={!rangeError && (isLoading || isFetching)}
        label={t('list.title')}
        emptyText={t('noMatches')}
        onRowClick={row => navigate(generatePath(ROUTES.PAYMENT_REQUEST_DETAIL, { requestId: String(row.id) }))}
      />
      {data && !rangeError && (
        <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />
      )}
    </>
  )
}
