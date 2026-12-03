import { Button } from '@heroui/react'
import { TriangleAlert } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { SearchField } from '@/components/common/SearchField'
import { FilterBar } from '@/components/common/Toolbar'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useDebounce } from '@/hooks/useDebounce'
import type { CreditStatus, DealerSummaryResponse } from '@/types/dealer'
import { formatCurrency } from '@/utils/format'
import { CreditStatusBadge } from '@/domains/dealer/components/DealerBadges'
import { CREDIT_STATUSES, DEALER_KEYWORD_MAX, CREDIT_STATUS_TONE } from '@/domains/dealer/constants/dealerPolicy'
import { useDealers } from '@/domains/dealer/hooks/useDealerAccount'

const ALL = 'ALL'
const money = (value: number, danger = false) => (
  <span className={`tabular-nums ${danger ? 'font-semibold text-danger' : ''}`}>{formatCurrency(value)}</span>
)

/**
 * Dealer debt list (UC-SL-05): debt figures of the assigned dealers, calculated by the server at load time and read only
 * (GBR-SL-26). Default: all assigned dealers, lowest available credit first, 20 per page (GBR-SL-28). Keyword on code,
 * name or tax code. Credit status and overdue warnings can be filtered independently.
 * A row opens the debt detail (UC-SL-06).
 */
export function DebtListPage() {
  const { t } = useTranslation('dealer')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const [keyword, setKeyword] = useState('')
  const [creditStatus, setCreditStatus] = useState<CreditStatus | typeof ALL>(ALL)
  const [warning, setWarning] = useState<'all' | 'warning' | 'dueSoon'>('all')
  const [page, setPage] = useState(0)
  const search = useDebounce(keyword.trim())
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useDealers({
    keyword: search || undefined,
    creditStatus: creditStatus === ALL ? undefined : creditStatus,
    overdueOnly: warning === 'warning' || undefined,
    dueSoonOnly: warning === 'dueSoon' || undefined,
    sort: 'availableCredit',
    page,
    size: 20,
  })
  const changed = keyword !== '' || creditStatus !== ALL || warning !== 'all'
  const clear = () => {
    setKeyword('')
    setCreditStatus(ALL)
    setWarning('all')
    setPage(0)
  }

  const columns: DataTableColumn<DealerSummaryResponse>[] = [
    {
      key: 'dealer',
      header: t('sales.columns.dealer'),
      cell: row => (
        <div className="grid">
          <span className="flex items-center gap-1.5 font-semibold text-link">
            {row.dealerName}
            {row.overdueCount > 0 && <TriangleAlert size={14} className="text-warning" aria-label={t('sales.debtWarning')} />}
          </span>
          <small className="tabular-nums">{row.dealerCode}</small>
        </div>
      ),
    },
    { key: 'cutoff', header: t('debt.columns.cutoff'), cell: row => <span className="tabular-nums">{row.overdueCount}</span> },
    { key: 'debt', header: t('credit.debt'), className: 'text-right', cell: row => money(row.currentDebt) },
    { key: 'limit', header: t('credit.limit'), className: 'text-right', cell: row => money(row.creditLimit) },
    {
      key: 'available',
      header: t('credit.available'),
      className: 'text-right',
      cell: row => (
        <div>
          {money(Math.max(0, row.availableCredit))}
          {row.availableCredit < 0 && (
            <small className="block text-danger">{t('credit.overLimitBy', { amount: formatCurrency(-row.availableCredit) })}</small>
          )}
        </div>
      ),
    },
    {
      key: 'overdue',
      header: t('debt.columns.overdue'),
      className: 'text-right',
      cell: row => money(row.overdueAmount, row.overdueAmount > 0),
    },
    { key: 'pending', header: t('debt.columns.pending'), className: 'text-right', cell: row => money(row.pendingPayments) },
    { key: 'status', header: t('sales.columns.credit'), cell: row => <CreditStatusBadge status={row.creditStatus} /> },
  ]

  return (
    <>
      <PageHeader title={t('debt.title')} description={t('debt.description')} />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      <FilterBar label={t('debt.filters')}>
        <SearchField
          className="flex-1 basis-[260px]"
          label={t('debt.search')}
          maxLength={DEALER_KEYWORD_MAX}
          value={keyword}
          onChange={event => {
            setKeyword(event.target.value)
            setPage(0)
          }}
        />
        <FilterSelect
          label={t('sales.columns.credit')}
          value={creditStatus}
          onChange={value => {
            setCreditStatus(value as CreditStatus | typeof ALL)
            setPage(0)
          }}
          options={[
            { id: ALL, label: t('sales.allCredit') },
            ...CREDIT_STATUSES.map(id => ({ id, label: t(`credit.status.${id}`), tone: CREDIT_STATUS_TONE[id] })),
          ]}
        />
        <FilterSelect
          label={t('debt.warningFilter')}
          value={warning}
          onChange={value => {
            setWarning(value as typeof warning)
            setPage(0)
          }}
          options={[
            { id: 'all', label: t('debt.allDealers') },
            { id: 'warning', label: t('debt.warningOnly') },
            { id: 'dueSoon', label: t('debt.dueSoonOnly') },
          ]}
        />
        {changed && (
          <Button variant="ghost" onPress={clear}>
            {t('clear')}
          </Button>
        )}
      </FilterBar>
      <DataTable
        columns={columns}
        data={data?.content}
        getRowKey={row => row.id}
        isLoading={isLoading || isFetching}
        label={t('debt.title')}
        emptyText={t('noMatches')}
        onRowClick={row => navigate(generatePath(ROUTES.DEBT_DETAIL, { dealerId: String(row.id) }))}
      />
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
    </>
  )
}
