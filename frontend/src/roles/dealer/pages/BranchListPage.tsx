import { Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { EmptyState } from '@/components/common/EmptyState'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { SearchField } from '@/components/common/SearchField'
import { StatusBadge } from '@/components/common/StatusBadge'
import { FilterBar } from '@/components/common/Toolbar'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { BranchResponse, BranchStatus } from '@/types/dealer'
import { useBranches } from '@/domains/dealer/hooks/useDealerAccount'

const KEYWORD_MAX = 100
const ALL = 'ALL'

/**
 * Branch list (UC-DE-06), Head Office account only (GBR-DE-04): all branches of the dealer sorted by code; keyword on code
 * or name (≤ 100) AND status (GBR-DE-06). Read only: branches are created by the Sales in charge. A row opens the branch.
 */
export function BranchListPage() {
  const { t } = useTranslation('dealer')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const [keyword, setKeyword] = useState('')
  const [status, setStatus] = useState<BranchStatus | typeof ALL>(ALL)
  const [page, setPage] = useState(0)
  const filter = { keyword: keyword.trim() || undefined, status: status === ALL ? undefined : status, page, size: 20 }
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useBranches(filter)
  const changed = keyword !== '' || status !== ALL
  // GBR-DE-06 / flow 2.1: a dealer without any branch gets a hint to contact its Sales.
  const noBranch = !isLoading && !changed && data?.totalElements === 0

  const columns: DataTableColumn<BranchResponse>[] = [
    {
      key: 'code',
      header: t('branches.columns.code'),
      cell: row => <span className="order-code order-code--link tabular-nums">{row.branchCode}</span>,
    },
    {
      key: 'name',
      header: t('branches.columns.name'),
      cell: row => <span className="font-semibold text-foreground">{row.branchName}</span>,
    },
    { key: 'address', header: t('branches.columns.address'), wrap: true, cell: row => row.deliveryAddress },
    { key: 'receiver', header: t('branches.columns.receiver'), cell: row => row.receiverName ?? '-' },
    { key: 'phone', header: t('branches.columns.phone'), cell: row => <span className="tabular-nums">{row.phone ?? '-'}</span> },
    { key: 'email', header: t('branches.columns.email'), cell: row => row.email ?? '-' },
    {
      key: 'status',
      header: t('branches.columns.status'),
      cell: row => <StatusBadge tone={row.status === 'ACTIVE' ? 'success' : 'neutral'}>{t(`branches.status.${row.status}`)}</StatusBadge>,
    },
  ]

  return (
    <>
      <PageHeader title={t('branches.title')} description={t('branches.description')} />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      {noBranch ? (
        <EmptyState title={t('branches.noBranch')} description={t('branches.contactSales')} />
      ) : (
        <>
          <FilterBar label={t('branches.filters')}>
            <SearchField
              className="flex-1 basis-[240px]"
              label={t('branches.search')}
              maxLength={KEYWORD_MAX}
              value={keyword}
              onChange={event => {
                setKeyword(event.target.value)
                setPage(0)
              }}
            />
            <FilterSelect
              label={t('branches.columns.status')}
              value={status}
              onChange={value => {
                setStatus(value as BranchStatus | typeof ALL)
                setPage(0)
              }}
              options={[
                { id: ALL, label: t('branches.allStatuses') },
                { id: 'ACTIVE', label: t('branches.status.ACTIVE'), tone: 'success' },
                { id: 'INACTIVE', label: t('branches.status.INACTIVE'), tone: 'neutral' },
              ]}
            />
            {changed && (
              <Button
                variant="ghost"
                onPress={() => {
                  setKeyword('')
                  setStatus(ALL)
                  setPage(0)
                }}
              >
                {t('clear')}
              </Button>
            )}
          </FilterBar>
          <DataTable
            columns={columns}
            data={data?.content}
            getRowKey={row => row.id}
            isLoading={isLoading || isFetching}
            label={t('branches.title')}
            emptyText={t('noMatches')}
            onRowClick={row => navigate(generatePath(ROUTES.DEALER_BRANCH_DETAIL, { branchId: String(row.id) }))}
          />
          {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
        </>
      )}
    </>
  )
}
