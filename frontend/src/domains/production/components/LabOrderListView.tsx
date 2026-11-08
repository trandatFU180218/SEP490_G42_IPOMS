import { Alert, Button, Input } from '@heroui/react'
import { Search } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { Pagination } from '@/components/common/Pagination'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { LabOrderSummaryResponse } from '@/types/production'
import type { useLabOrderList } from '../hooks/useLabOrders'

interface LabOrderListViewProps {
  list: ReturnType<typeof useLabOrderList>
  columns: DataTableColumn<LabOrderSummaryResponse>[]
  emptyText: string
}

/** Search box, table, pagination and load error with retry for one Lab order tab. */
export function LabOrderListView({ list, columns, emptyText }: LabOrderListViewProps) {
  const { t } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const { query } = list
  return <>
    <div className="mb-5 rounded-md border border-border bg-card p-4">
      <div className="relative max-w-sm">
        <Search className="absolute top-1/2 left-3 size-4 -translate-y-1/2 text-steel" aria-hidden="true" />
        <Input className="pl-9" placeholder={t('search')} aria-label={t('search')} maxLength={100}
          value={list.keyword} onChange={event => list.setKeyword(event.target.value)} />
      </div>
    </div>
    {query.error && <Alert status="danger" role="alert" className="mb-4"><Alert.Indicator /><Alert.Content>
      <Alert.Description>{errorMessage(query.error)}</Alert.Description>
      <Button className="mt-3" size="sm" variant="outline" isPending={query.isFetching} onPress={() => { void query.refetch() }}>{t('retry')}</Button>
    </Alert.Content></Alert>}
    <DataTable columns={columns} data={query.data?.content} getRowKey={order => order.id}
      isLoading={query.isLoading || query.isFetching} emptyText={emptyText} />
    {query.data && <Pagination page={query.data.page} totalPages={query.data.totalPages} totalElements={query.data.totalElements} onPageChange={list.setPage} />}
  </>
}
