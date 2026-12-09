import { Button } from '@heroui/react'
import { Ban, CircleCheck, Clock3, SearchCheck } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useLocation, useNavigate } from 'react-router'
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
import type { DealerPaymentStatus, PaymentRequestResponse } from '@/types/finance'
import { formatCurrency, formatDate } from '@/utils/format'
import { PaymentStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import {
  DEALER_FILTERABLE_PAYMENT_STATUSES, DEALER_PAYMENT_STATUSES, PAYMENT_KEYWORD_MAX, PAYMENT_STATUS_TONE, toDealerPaymentSummary,
} from '@/domains/finance/constants/paymentPolicy'
import { usePaymentRequests } from '@/domains/finance/hooks/usePaymentRequests'
import { currentMonthRange } from '@/domains/finance/utils/paymentDates'

const ALL = 'ALL'
/** Under review cannot be filtered yet (BE takes one stored status, DEALER_FILTERABLE_PAYMENT_STATUSES). // PENDING */
type FilterStatus = (typeof DEALER_FILTERABLE_PAYMENT_STATUSES)[number] | typeof ALL
const isFilterable = (state: DealerPaymentStatus): state is Exclude<FilterStatus, typeof ALL> => state !== 'UNDER_REVIEW'
const STATUS_ICON = { WAITING_EVIDENCE: Clock3, UNDER_REVIEW: SearchCheck, CONFIRMED: CircleCheck, CANCELLED: Ban } as const

/**
 * Payment request list of the dealer (UC-DE-09, CR-07), Head Office only (GBR-DE-04): requests the Sales created for the
 * dealer, view only. Default = created in the current month, newest first, 20 per page; keyword on request code or transfer
 * content (≤ 100), status, from ≤ to (GBR-DE-08). Statuses in the dealer's view (GBR-DE-09): Under review covers evidence
 * submitted and rejected. Opened from the credit status (flow 1.1) it shows the requests waiting for evidence, all dates.
 */
export function PaymentListPage() {
  const { t } = useTranslation('finance')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const fromCredit = (useLocation().state as { waiting?: boolean } | null)?.waiting === true
  const month = currentMonthRange()
  const initial = fromCredit
    ? { from: '', to: '', status: 'WAITING_EVIDENCE' as FilterStatus }
    : { from: month.from, to: month.to, status: ALL as FilterStatus }
  const [keyword, setKeyword] = useState('')
  const [status, setStatus] = useState<FilterStatus>(initial.status)
  const [from, setFrom] = useState(initial.from)
  const [to, setTo] = useState(initial.to)
  const [page, setPage] = useState(0)
  const rangeError = from && to && from > to ? t('rangeError') : undefined
  const filter = {
    keyword: keyword.trim() || undefined,
    status: status === ALL ? undefined : status,
    fromDate: from || undefined,
    toDate: to || undefined,
    page,
    size: 20,
  }
  const { data, isLoading, isFetching, error, errorUpdatedAt } = usePaymentRequests(filter, !rangeError)
  const summary = data && toDealerPaymentSummary(data.summary)
  const changed = keyword !== '' || status !== ALL || from !== month.from || to !== month.to
  const clear = () => {
    setKeyword('')
    setStatus(ALL)
    setFrom(month.from)
    setTo(month.to)
    setPage(0)
  }

  const columns: DataTableColumn<PaymentRequestResponse>[] = [
    {
      key: 'code',
      header: t('columns.code'),
      cell: row => <span className="order-code order-code--link tabular-nums">{row.requestCode}</span>,
    },
    {
      key: 'amount',
      header: t('columns.amount'),
      className: 'text-right',
      cell: row => <span className="tabular-nums font-semibold text-foreground">{formatCurrency(row.amount)}</span>,
    },
    { key: 'created', header: t('columns.createdAt'), cell: row => <span className="tabular-nums">{formatDate(row.createdAt)}</span> },
    { key: 'sales', header: t('columns.sales'), className: 'whitespace-nowrap', cell: row => row.salesName ?? '-' },
    { key: 'status', header: t('columns.status'), cell: row => <PaymentStatusBadge status={row.dealerStatus} /> },
    {
      key: 'confirmed',
      header: t('columns.confirmedAmount'),
      className: 'text-right',
      cell: row => (row.dealerStatus === 'CONFIRMED' ? <span className="tabular-nums">{formatCurrency(row.confirmedAmount)}</span> : '-'),
    },
  ]

  return (
    <>
      <PageHeader title={t('list.title')} description={t('list.dealerDescription')} />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      <StatStrip label={t('list.summary')}>
        {DEALER_PAYMENT_STATUSES.map(state => {
          const row = summary?.find(item => item.status === state)
          return (
            <StatTile
              key={state}
              label={t(`status.${state}`)}
              value={row ? formatCurrency(row.amount) : undefined}
              icon={STATUS_ICON[state]}
              hint={row ? t('list.count', { count: row.count }) : undefined}
              selected={status === state}
              onPress={isFilterable(state) ? () => {
                setStatus(status === state ? ALL : state)
                setPage(0)
              } : undefined}
            />
          )
        })}
      </StatStrip>
      <FilterBar label={t('list.filters')} className="items-start">
        <SearchField
          className="flex-1 basis-[240px]"
          label={t('list.dealerSearch')}
          maxLength={PAYMENT_KEYWORD_MAX}
          value={keyword}
          onChange={event => {
            setKeyword(event.target.value)
            setPage(0)
          }}
        />
        <FilterSelect
          label={t('columns.status')}
          value={status}
          onChange={value => {
            setStatus(value as FilterStatus)
            setPage(0)
          }}
          options={[
            { id: ALL, label: t('allStatuses') },
            ...DEALER_FILTERABLE_PAYMENT_STATUSES.map(id => ({ id, label: t(`status.${id}`), tone: PAYMENT_STATUS_TONE[id] })),
          ]}
        />
        <DateInput
          compactLabel
          label={t('from')}
          value={from}
          max={to || undefined}
          onChange={value => {
            setFrom(value)
            setPage(0)
          }}
        />
        <DateInput
          compactLabel
          label={t('to')}
          value={to}
          min={from || undefined}
          isInvalid={!!rangeError}
          errorMessage={rangeError}
          onChange={value => {
            setTo(value)
            setPage(0)
          }}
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
        onRowClick={row => navigate(generatePath(ROUTES.DEALER_PAYMENT_DETAIL, { paymentId: String(row.id) }))}
      />
      {data && !rangeError && (
        <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />
      )}
    </>
  )
}
