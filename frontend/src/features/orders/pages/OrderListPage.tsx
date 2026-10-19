import { Search } from 'lucide-react'
import { useState } from 'react'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { Input } from '@/components/ui/input'
import { useDebounce } from '@/hooks/useDebounce'
import { usePagination } from '@/hooks/usePagination'
import type { OrderResponse } from '@/types/order'
import { formatCurrency, formatDateTime } from '@/utils/format'
import { OrderStatusBadge } from '../components/OrderStatusBadge'
import { useOrders } from '../hooks/useOrders'

const COLUMNS: DataTableColumn<OrderResponse>[] = [
  { key: 'orderCode', header: 'Mã đơn', cell: (o) => <span className="font-medium">{o.orderCode}</span> },
  { key: 'orderType', header: 'Loại', cell: (o) => (o.orderType === 'RX' ? 'Tròng RX' : 'Tròng có sẵn') },
  { key: 'dealerName', header: 'Đại lý', cell: (o) => o.dealerName },
  { key: 'status', header: 'Trạng thái', cell: (o) => <OrderStatusBadge status={o.status} /> },
  { key: 'totalAmount', header: 'Tổng tiền', cell: (o) => formatCurrency(o.totalAmount), className: 'text-right' },
  { key: 'createdAt', header: 'Ngày tạo', cell: (o) => formatDateTime(o.createdAt) },
]

export function OrderListPage() {
  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebounce(keyword)
  const { page, size, setPage, reset } = usePagination()

  const { data, isLoading, isFetching, error } = useOrders({
    keyword: debouncedKeyword || undefined,
    page,
    size,
    sort: 'createdAt,desc',
  })

  return (
    <>
      <PageHeader title="Đơn hàng" description="Theo dõi đơn tròng thương mại và tròng RX" />

      <div className="relative mb-4 max-w-sm">
        <Search className="absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
        <Input
          className="pl-9"
          placeholder="Tìm theo mã đơn, đại lý..."
          value={keyword}
          onChange={(e) => {
            setKeyword(e.target.value)
            reset()
          }}
        />
      </div>

      {error && <p className="mb-4 text-sm text-destructive">{error.message}</p>}

      <DataTable
        columns={COLUMNS}
        data={data?.content}
        getRowKey={(o) => o.id}
        isLoading={isLoading || isFetching}
        emptyText="Chưa có đơn hàng nào"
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
