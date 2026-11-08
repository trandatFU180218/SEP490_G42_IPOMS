import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useTranslation } from 'react-i18next'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { Search } from 'lucide-react'
import { useState } from 'react'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { PageHeader } from '@/components/common/PageHeader'
import { Toolbar } from '@/components/common/Toolbar'
import { Pagination } from '@/components/common/Pagination'
import { Input } from '@heroui/react'
import { useDebounce } from '@/hooks/useDebounce'
import { usePagination } from '@/hooks/usePagination'
import type { OrderResponse } from '@/types/order'
import { formatCurrency, formatDateTime } from '@/utils/format'
import { OrderStatusBadge } from '../components/OrderStatusBadge'
import { useOrders } from '../hooks/useOrders'


export function OrderListPage() {
  const { t } = useTranslation('orders')
  const errorMessage = useApiErrorMessage()
  const columns: DataTableColumn<OrderResponse>[] = [
    { key: 'orderCode', header: t('columns.code'), cell: (o) => <span className="font-medium tabular-nums">{o.orderCode}</span> },
    { key: 'orderType', header: t('columns.type'), cell: (o) => t(`types.${o.orderType}`) },
    { key: 'dealerName', header: t('columns.dealer'), cell: (o) => o.dealerName },
    { key: 'status', header: t('columns.status'), cell: (o) => <OrderStatusBadge status={o.status} /> },
    { key: 'totalAmount', header: t('columns.total'), cell: (o) => formatCurrency(o.totalAmount), className: 'text-right' },
    { key: 'createdAt', header: t('columns.created'), cell: (o) => formatDateTime(o.createdAt) },
  ]
  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebounce(keyword)
  const { page, size, setPage, reset } = usePagination()

  const { data, isLoading, isFetching, error, errorUpdatedAt } = useOrders({
    keyword: debouncedKeyword || undefined,
    page,
    size,
    sort: 'createdAt,desc',
  })

  return (
    <>
      <PageHeader title={t('title')} description={t('description')} />

      <Toolbar className="mb-4">
        <div className="relative min-w-0 w-full max-w-md">
        <Search className="absolute top-1/2 left-3 size-4 -translate-y-1/2 text-steel" />
        <Input
          className="w-full pl-9"
          placeholder={t('search')} aria-label={t('search')}
          value={keyword}
          onChange={(e) => {
            setKeyword(e.target.value)
            reset()
          }}
        />
        </div>
      </Toolbar>

      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}

      <DataTable
        columns={columns}
        data={data?.content}
        getRowKey={(o) => o.id}
        isLoading={isLoading || isFetching}
        emptyText={t('empty')}
      />

      {data && (
        <Pagination
          page={data.page}
          totalPages={data.totalPages}
          totalElements={data.totalElements}
          onPageChange={setPage}
        />
      )}
    </>
  )
}
