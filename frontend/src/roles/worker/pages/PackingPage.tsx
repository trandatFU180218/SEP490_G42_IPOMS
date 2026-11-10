import { Button } from '@heroui/react'
import { PackageCheck } from 'lucide-react'
import { OrderCodeLabel } from '@/components/common/OrderCodeLabel'
import { SearchField } from '@/components/common/SearchField'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useDebounce } from '@/hooks/useDebounce'
import type { PackingOrderResponse } from '@/types/production'
import { formatDate } from '@/utils/format'
import { LabOrderStatusChip } from '@/domains/production/components/LabOrderStatusChip'
import { ReadyToDeliveryDialog } from '@/domains/production/components/ReadyToDeliveryDialog'
import { usePackingOrders } from '@/domains/production/hooks/usePackingOrders'
import { WorkerWorklist } from '../components/WorkerWorklist'

const PAGE_SIZE = 20

/** UC-WK-05: In process orders; "Record ready to delivery" is enabled once every active JOB is finished. */
export function PackingPage() {
  const { t } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const [keyword, setKeyword] = useState('')
  const [page, setPage] = useState(0)
  const search = useDebounce(keyword.trim(), 300)
  const query = usePackingOrders({ keyword: search || undefined, page, size: PAGE_SIZE, sort: 'dueDate,asc' })
  const [target, setTarget] = useState<PackingOrderResponse | null>(null)
  const [feedback, setFeedback] = useState<{ message: string; key: number } | null>(null)

  const columns: DataTableColumn<PackingOrderResponse>[] = [
    { key: 'orderCode', header: t('columns.orderCode'), cell: order => <OrderCodeLabel code={order.orderCode} priority={order.priority} dueDate={order.dueDate} /> },
    {
      key: 'progress', header: t('packing.columns.progress'), cell: order => <div className="worker-packing-progress">
        <span className="tabular-nums">{t('packing.progress', { done: order.finishedJobCount, total: order.jobCount })}</span>
        <progress aria-hidden="true" max={Math.max(1, order.jobCount)} value={order.finishedJobCount}
          data-complete={order.canMarkReady} />
      </div>,
    },
    { key: 'status', header: t('columns.status'), cell: order => <LabOrderStatusChip status={order.status} /> },
    { key: 'dueDate', header: t('columns.dueDate'), cell: order => formatDate(order.dueDate) },
    {
      key: 'actions', header: t('columns.actions'), cell: order => <Button size="sm" variant="primary" isDisabled={!order.canMarkReady}
        aria-label={t('packing.markReadyFor', { code: order.orderCode })} onPress={() => setTarget(order)}>
        <PackageCheck size={14} aria-hidden="true" />{t('packing.markReady')}
      </Button>,
    },
  ]

  return <>
    <PageHeader title={t('packing.title')} description={t('packing.description')} />
    {feedback && <FeedbackNotice status="success" message={feedback.message} eventKey={feedback.key} />}
    <section className="station-worklist" aria-labelledby="packing-orders-heading">
      <div className="station-list-heading">
        <div className="flex items-center gap-3">
          <PackageCheck size={19} className="text-brand" aria-hidden="true" />
          <h2 id="packing-orders-heading" className="text-base">{t('packing.listTitle')}</h2>
        </div>
        {query.data && <span className="station-count tabular-nums">{query.data.totalElements}</span>}
      </div>
      <div className="station-list-filters">
        <SearchField label={t('packing.search')} maxLength={60}
          value={keyword} onChange={event => { setKeyword(event.target.value); setPage(0) }} />
      </div>
      <div className="station-job-table">
        <WorkerWorklist columns={columns} rows={query.data?.content ?? []} rowKey={order => order.id}
          isLoading={query.isLoading || query.isFetching} emptyText={t(search ? 'packing.noMatches' : 'packing.empty')} />
      </div>
    </section>
    {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} eventKey={query.errorUpdatedAt} />}
    {query.data && <Pagination page={query.data.page} totalPages={query.data.totalPages} totalElements={query.data.totalElements} onPageChange={setPage} />}
    <ReadyToDeliveryDialog order={target} onClose={() => setTarget(null)} onSuccess={message => setFeedback({ message, key: Date.now() })} />
  </>
}
