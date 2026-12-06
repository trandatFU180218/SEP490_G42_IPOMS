import { Button } from '@heroui/react'
import { Plus, TriangleAlert } from 'lucide-react'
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
import { useDebounce } from '@/hooks/useDebounce'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { CreditStatus, DealerAccountStatus, DealerSummaryResponse } from '@/types/dealer'
import { CreditStatusBadge, DealerStatusBadge } from '@/domains/dealer/components/DealerBadges'
import {
  CREDIT_STATUSES,
  DEALER_KEYWORD_MAX,
  DEALER_STATUSES,
  CREDIT_STATUS_TONE,
  DEALER_STATUS_TONE,
} from '@/domains/dealer/constants/dealerPolicy'
import { useDealers } from '@/domains/dealer/hooks/useDealerAccount'

const ALL = 'ALL'

/**
 * Assigned dealers (UC-SL-01): the dealers currently assigned to the Sales (GBR-SL-01), sorted by code, 20 per page.
 * Keyword on code, name, tax code or phone (≤ 100); filters account status and credit status. Dealers with a debt warning
 * are marked. A row opens the dealer detail (UC-SL-02); "Create dealer account" opens UC-SL-03 (also offered when the
 * Sales has no dealer yet, flow 3.1).
 */
export function SalesDealerListPage() {
  const { t } = useTranslation('dealer')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const [keyword, setKeyword] = useState('')
  const [status, setStatus] = useState<DealerAccountStatus | typeof ALL>(ALL)
  const [creditStatus, setCreditStatus] = useState<CreditStatus | typeof ALL>(ALL)
  const [page, setPage] = useState(0)
  const search = useDebounce(keyword.trim())
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useDealers({
    keyword: search || undefined,
    status: status === ALL ? undefined : status,
    creditStatus: creditStatus === ALL ? undefined : creditStatus,
    sort: 'dealerCode',
    page,
    size: 20,
  })
  const changed = keyword !== '' || status !== ALL || creditStatus !== ALL
  const clear = () => {
    setKeyword('')
    setStatus(ALL)
    setCreditStatus(ALL)
    setPage(0)
  }
  const create = (
    <Button variant="primary" onPress={() => navigate(ROUTES.SALES_DEALER_CREATE)}>
      <Plus size={15} aria-hidden="true" />
      {t('sales.create')}
    </Button>
  )

  const columns: DataTableColumn<DealerSummaryResponse>[] = [
    {
      key: 'dealer',
      header: t('sales.columns.dealer'),
      cell: row => (
        <div className="grid">
          <span className="flex items-center gap-1.5 font-semibold text-link">
            {row.dealerName}
            {/* PENDING(minhpd): the debt warning is now "has overdue orders" (file 00 §6). */}
            {row.overdueCount > 0 && <TriangleAlert size={14} className="text-warning" aria-label={t('sales.debtWarning')} />}
          </span>
          <small className="tabular-nums">
            {row.dealerCode}
            {row.codeStatus === 'TO_VERIFY' && ` · ${t('sales.provisional')}`}
          </small>
        </div>
      ),
    },
    { key: 'tax', header: t('sales.columns.taxCode'), cell: row => <span className="tabular-nums">{row.taxCode || '-'}</span> },
    {
      key: 'contact',
      header: t('sales.columns.contact'),
      cell: row => (
        <div className="grid">
          <span>{row.contactPerson ?? '-'}</span>
          {row.phone && <small className="tabular-nums">{row.phone}</small>}
        </div>
      ),
    },
    {
      key: 'branches',
      header: t('sales.columns.branches'),
      className: 'text-right',
      cell: row => <span className="tabular-nums">{row.branchCount}</span>,
    },
    { key: 'status', header: t('sales.columns.status'), cell: row => <DealerStatusBadge status={row.status} /> },
    { key: 'credit', header: t('sales.columns.credit'), cell: row => <CreditStatusBadge status={row.creditStatus} /> },
  ]

  return (
    <>
      <PageHeader title={t('sales.title')} description={t('sales.description')} actions={create} />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      <FilterBar label={t('sales.filters')}>
        <SearchField
          className="flex-1 basis-[260px]"
          label={t('sales.search')}
          maxLength={DEALER_KEYWORD_MAX}
          value={keyword}
          onChange={event => {
            setKeyword(event.target.value)
            setPage(0)
          }}
        />
        <FilterSelect
          label={t('sales.columns.status')}
          value={status}
          onChange={value => {
            setStatus(value as DealerAccountStatus | typeof ALL)
            setPage(0)
          }}
          options={[
            { id: ALL, label: t('sales.allStatuses') },
            ...DEALER_STATUSES.map(id => ({ id, label: t(`accountStatus.${id}`), tone: DEALER_STATUS_TONE[id] })),
          ]}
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
        label={t('sales.title')}
        emptyText={changed ? t('noMatches') : t('sales.none')}
        onRowClick={row => navigate(generatePath(ROUTES.SALES_DEALER_DETAIL, { dealerId: String(row.id) }))}
      />
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
    </>
  )
}
