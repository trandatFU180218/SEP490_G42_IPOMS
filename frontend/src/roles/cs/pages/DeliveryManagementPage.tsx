import { Button } from '@heroui/react'
import { CircleCheck, CircleX, PackageCheck, Truck } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { RowActions } from '@/components/common/RowActions'
import { SearchField } from '@/components/common/SearchField'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { StatusBadge } from '@/components/common/StatusBadge'
import { FilterBar } from '@/components/common/Toolbar'
import { DISPATCH_STATUSES } from '@/constants/orderRules'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useDebounce } from '@/hooks/useDebounce'
import type { OrderStatus, RxOrderSummaryResponse } from '@/types/order'
import { DeliveryResultDialog, DispatchDialog } from '@/domains/delivery/components/DeliveryDialogs'
import { useOrder, useOrders } from '@/domains/order/hooks/useOrders'
import { DateTime } from '@/components/common/DateTime'

const STAGES = ['READY_TO_DELIVERY', 'ON_DELIVERING', 'SUCCESS_DELIVERY', 'FAIL_DELIVERY'] as const
const ICONS = { READY_TO_DELIVERY: PackageCheck, ON_DELIVERING: Truck, SUCCESS_DELIVERY: CircleCheck, FAIL_DELIVERY: CircleX }
const OPEN = 'OPEN'
const DELIVERY_TONE = { ON_DELIVERING: 'info', SUCCESS: 'success', FAILED: 'danger' } as const

/**
 * Delivery Management (UC-CS-08 / UC-CS-03; demo "Delivery Management"): orders Ready to delivery, On delivering, Success
 * and Fail delivery, with their latest delivery. CS records On delivering (pairs not sent yet) and the delivery result from
 * the row. Reads the order list (GET /rx-orders + statusCodes; there is no delivery list endpoint). The order detail shows every delivery.
 */
export function DeliveryManagementPage() {
  const { t } = useTranslation('orders')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const [keyword, setKeyword] = useState('')
  const [stage, setStage] = useState<string>(OPEN)
  const [page, setPage] = useState(0)
  const [action, setAction] = useState<{ kind: 'dispatch' | 'result'; orderId: number } | null>(null)
  const search = useDebounce(keyword.trim())
  const statusCodes = stage === OPEN ? DISPATCH_STATUSES.join(',') : stage
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useOrders({
    keyword: search || undefined,
    statusCodes,
    page,
    size: 20,
    sort: 'createdAt,desc',
  })
  const reset = (apply: () => void) => {
    apply()
    setPage(0)
  }

  const columns: DataTableColumn<RxOrderSummaryResponse>[] = [
    {
      key: 'code',
      header: t('columns.code'),
      cell: row => <span className="order-code order-code--link tabular-nums">{row.orderCode}</span>,
    },
    {
      key: 'dealer',
      header: t('columns.dealer'),
      cell: row => (
        <div className="grid">
          <span>{row.dealerName}</span>
          <small>{row.branchName ?? t('list.headOffice')}</small>
        </div>
      ),
    },
    {
      key: 'pairs',
      header: t('shipping.pairs'),
      className: 'text-right',
      cell: row => (
        <div className="grid tabular-nums">
          <span>{row.itemCount ?? row.lensNames?.length ?? 0}</span>
          {!!row.unsentItemCount && <small>{t('shipping.unsent', { count: row.unsentItemCount })}</small>}
        </div>
      ),
    },
    {
      key: 'delivery',
      header: t('shipping.lastDelivery'),
      wrap: true,
      cell: row =>
        row.lastDelivery ? (
          <div className="grid gap-1">
            <span className="tabular-nums">
              {row.lastDelivery.deliveryCode} · {t(`delivery.methods.${row.lastDelivery.method}`)}
              {row.lastDelivery.trackingCode
                ? `: ${row.lastDelivery.trackingCode}`
                : row.lastDelivery.salesName
                  ? `: ${row.lastDelivery.salesName}`
                  : ''}
            </span>
            <span className="flex items-center gap-2">
              <StatusBadge tone={DELIVERY_TONE[row.lastDelivery.status]}>{t(`delivery.statuses.${row.lastDelivery.status}`)}</StatusBadge>
              <small className="tabular-nums">
                <DateTime value={row.lastDelivery.deliveredAt ?? row.lastDelivery.dispatchedAt} />
              </small>
            </span>
          </div>
        ) : (
          <span className="text-muted-foreground">{t('delivery.none')}</span>
        ),
    },
    {
      key: 'status',
      header: t('columns.status'),
      cell: row => (
        <StatusBadge tone={row.status === 'SUCCESS_DELIVERY' ? 'success' : row.status === 'FAIL_DELIVERY' ? 'danger' : 'info'}>
          {t(`status.${row.status}`)}
        </StatusBadge>
      ),
    },
    {
      key: 'actions',
      header: t('columns.actions'),
      cell: row => {
        const canSend = DISPATCH_STATUSES.includes(row.status) && !!row.unsentItemCount
        const awaiting = row.lastDelivery?.status === 'ON_DELIVERING'
        return (
          <RowActions
            menuLabel={t('shipping.moreActions', { code: row.orderCode })}
            menu={
              canSend && awaiting
                ? [{ id: 'dispatch', label: t('cs.actions.dispatch'), onAction: () => setAction({ kind: 'dispatch', orderId: row.id }) }]
                : []
            }
          >
            {awaiting ? (
              <Button size="sm" variant="primary" onPress={() => setAction({ kind: 'result', orderId: row.id })}>
                {t('cs.actions.recordResult')}
              </Button>
            ) : canSend ? (
              <Button size="sm" variant="primary" onPress={() => setAction({ kind: 'dispatch', orderId: row.id })}>
                {t('cs.actions.dispatch')}
              </Button>
            ) : null}
          </RowActions>
        )
      },
    },
  ]

  return (
    <>
      <PageHeader title={t('shipping.title')} description={t('shipping.description')} />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      <StatStrip label={t('shipping.summary')}>
        {STAGES.map(code => (
          <StageTile
            key={code}
            status={code}
            selected={stage === code}
            onPress={() => reset(() => setStage(stage === code ? OPEN : code))}
          />
        ))}
      </StatStrip>
      <FilterBar label={t('list.filters')}>
        <SearchField
          className="flex-1 basis-[240px]"
          label={t('search')}
          maxLength={100}
          value={keyword}
          onChange={event => reset(() => setKeyword(event.target.value))}
        />
        <FilterSelect
          label={t('columns.status')}
          value={stage}
          className="sm:w-60"
          onChange={value => reset(() => setStage(value))}
          options={[
            { id: OPEN, label: t('shipping.open') },
            ...STAGES.map(code => ({
              id: code,
              label: t(`status.${code}`),
              tone: code === 'SUCCESS_DELIVERY' ? ('success' as const) : code === 'FAIL_DELIVERY' ? ('danger' as const) : ('info' as const),
            })),
          ]}
        />
        {(keyword || stage !== OPEN) && (
          <Button
            variant="ghost"
            onPress={() =>
              reset(() => {
                setKeyword('')
                setStage(OPEN)
              })
            }
          >
            {t('list.clear')}
          </Button>
        )}
      </FilterBar>
      <DataTable
        columns={columns}
        data={data?.content}
        getRowKey={row => row.id}
        isLoading={isLoading || isFetching}
        label={t('shipping.title')}
        emptyText={t('list.noMatches')}
        onRowClick={row => navigate(generatePath(ROUTES.ORDER_DETAIL, { orderId: String(row.id) }))}
      />
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
      {action && <ActionDialog action={action} onClose={() => setAction(null)} />}
    </>
  )
}

function StageTile({ status, selected, onPress }: { status: OrderStatus; selected: boolean; onPress: () => void }) {
  const { t } = useTranslation('orders')
  const { data } = useOrders({ statusCodes: status, page: 0, size: 1 })
  return (
    <StatTile
      label={t(`status.${status}`)}
      value={data?.totalElements}
      icon={ICONS[status as keyof typeof ICONS]}
      hint={t(`shipping.tiles.${status}`)}
      selected={selected}
      onPress={onPress}
    />
  )
}

/** Loads the order (pairs, deliveries) before opening the dialog of the row. */
function ActionDialog({ action, onClose }: { action: { kind: 'dispatch' | 'result'; orderId: number }; onClose: () => void }) {
  const { data: order } = useOrder(action.orderId)
  if (!order) return null
  const open = order.deliveries?.find(delivery => delivery.status === 'ON_DELIVERING' && delivery.id)
  if (action.kind === 'result') return open ? <DeliveryResultDialog order={order} delivery={open} onClose={onClose} /> : null
  return <DispatchDialog order={order} onClose={onClose} />
}
