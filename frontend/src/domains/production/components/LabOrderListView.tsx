import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import type { ReactNode } from 'react'
import { SearchField } from '@/components/common/SearchField'
import { useTranslation } from 'react-i18next'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { Pagination } from '@/components/common/Pagination'
import { Toolbar } from '@/components/common/Toolbar'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { LabOrderSummaryResponse } from '@/types/production'
import type { useLabOrderList } from '../hooks/useLabOrders'

interface LabOrderListViewProps {
  list: ReturnType<typeof useLabOrderList>
  columns: DataTableColumn<LabOrderSummaryResponse>[]
  emptyText: string
  /** Extra filter controls shown next to the search box. */
  filters?: ReactNode
  /** Opens the order when its row is pressed (buttons inside the row keep their own action). */
  onRowClick?: (order: LabOrderSummaryResponse) => void
}

/** Search box, table, pagination and global load-error notification for one Lab order tab. */
export function LabOrderListView({ list, columns, emptyText, filters, onRowClick }: LabOrderListViewProps) {
  const { t } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const { query } = list
  return <>
    <Toolbar className="mb-4">
      <SearchField label={t('search')} maxLength={100}
        value={list.keyword} onChange={event => list.setKeyword(event.target.value)} />
      {filters}
    </Toolbar>
    {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} eventKey={query.errorUpdatedAt} />}
    <DataTable columns={columns} data={query.data?.content} getRowKey={order => order.id}
      isLoading={query.isLoading || query.isFetching} emptyText={emptyText} onRowClick={onRowClick} />
    {query.data && <Pagination page={query.data.page} totalPages={query.data.totalPages} totalElements={query.data.totalElements} onPageChange={list.setPage} />}
  </>
}
