import { ClipboardList as ReviewIcon, Factory as WipIcon } from 'lucide-react'
import { Button, Label, ListBox, Select } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { OrderCodeLabel } from '@/components/common/OrderCodeLabel'
import type { DataTableColumn } from '@/components/common/DataTable'
import { PageHeader } from '@/components/common/PageHeader'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { ROUTES } from '@/constants/routes'
import { LAB_ORDER_STATUS, type LabOrderStatus, type LabOrderSummaryResponse } from '@/types/production'
import { formatDate } from '@/utils/format'
import { SHOW_CUSTOMER_NAME } from '@/domains/production/constants/labLeaderPolicy'
import { useLabOrderList, useLabOrders } from '@/domains/production/hooks/useLabOrders'
import { LabOrderListView } from '@/domains/production/components/LabOrderListView'
import { LabOrderStatusChip, LabOrderStatusText } from '@/domains/production/components/LabOrderStatusChip'

const ALL = 'ALL'
const ALL_STATUSES = Object.values(LAB_ORDER_STATUS)
const REVIEW_STATUSES: LabOrderStatus[] = [LAB_ORDER_STATUS.RECEIVED, LAB_ORDER_STATUS.WAITING_BLANK]
const WIP_STATUSES: LabOrderStatus[] = [LAB_ORDER_STATUS.READY_FOR_PRODUCTION, LAB_ORDER_STATUS.IN_PROCESS]
type Filter = 'ALL' | 'REVIEW' | 'WIP' | LabOrderStatus

function statusesOf(filter: Filter): LabOrderStatus[] {
  if (filter === ALL) return ALL_STATUSES
  if (filter === 'REVIEW') return REVIEW_STATUSES
  if (filter === 'WIP') return WIP_STATUSES
  return [filter]
}

/** Count-only query for a KPI badge: the server returns totalElements, one row is enough. */
function useOrderCount(statusCodes: LabOrderStatus[]) {
  return useLabOrders({ statusCodes, onHold: false, page: 0, size: 1 }).data?.totalElements
}

/**
 * UC-LL-10 View Order List for the Lab Leader. Reads the Lab view of GET /rx-orders, so no price,
 * discount, debt, tax code or dealer name reaches this screen (file 00 §2).
 */
export function LabOrderListPage() {
  const { t } = useTranslation('production')
  const navigate = useNavigate()
  const [filter, setFilter] = useState<Filter>(ALL)
  const list = useLabOrderList(statusesOf(filter))
  const reviewCount = useOrderCount(REVIEW_STATUSES)
  const wipCount = useOrderCount(WIP_STATUSES)
  const choose = (value: Filter) => { setFilter(value); list.setPage(0) }

  const columns: DataTableColumn<LabOrderSummaryResponse>[] = [
    { key: 'orderCode', wrap: true, header: t('columns.orderCode'), cell: order => <OrderCodeLabel code={order.orderCode} isUrgent={order.isUrgent} dueDate={order.dueDate} status={order.status} /> },
    // PENDING: chờ DN chốt – xem labLeaderPolicy.ts (SHOW_CUSTOMER_NAME)
    ...(SHOW_CUSTOMER_NAME ? [{ key: 'customer', header: t('columns.customer'), cell: (order: LabOrderSummaryResponse) => order.customerName }] : []),
    { key: 'items', header: t('columns.items'), cell: order => order.itemCount, className: 'text-right' },
    { key: 'dueDate', header: t('columns.dueDate'), cell: order => formatDate(order.dueDate) },
    { key: 'status', header: t('columns.status'), cell: order => <LabOrderStatusChip status={order.status} /> },
    {
      // "View" stays the last button on every row so the column lines up; "Set up" only where the review is open.
      key: 'actions', header: t('columns.actions'), cell: order => <div className="flex items-center gap-2">
        {REVIEW_STATUSES.includes(order.status) && !order.cannotProduce && <Button size="sm" variant="primary" onPress={() => navigate(generatePath(ROUTES.PRODUCTION_ORDER_SETUP, { orderId: String(order.id) }))}>
          {t('actions.setup')}
        </Button>}
        <Button size="sm" variant="outline" onPress={() => navigate(generatePath(ROUTES.PRODUCTION_ORDER_DETAIL, { orderId: String(order.id) }))}>
          {t('orderDetail.view')}
        </Button>
      </div>,
    },
  ]

  const kpis: { id: Filter; label: string; count: number | undefined; tone: 'info' | 'success' }[] = [
    { id: 'REVIEW', label: t('orderList.kpi.review'), count: reviewCount, tone: 'info' },
    { id: 'WIP', label: t('orderList.kpi.wip'), count: wipCount, tone: 'success' },
  ]
  // PENDING: KPI "Rush Orders" and "Remake Requests" need an is_urgent filter / remake API that does not exist yet.
  const options: Filter[] = [ALL, ...ALL_STATUSES]

  return <>
    <PageHeader title={t('orderList.title')} description={t('orderList.description')} />
    <StatStrip label={t('orderList.title')}>
      {kpis.map(kpi => <StatTile key={kpi.id} label={kpi.label} value={kpi.count} tone={kpi.tone} icon={kpi.id === 'REVIEW' ? ReviewIcon : WipIcon} selected={filter === kpi.id} onPress={() => choose(filter === kpi.id ? ALL : kpi.id)} />)}
    </StatStrip>
    <LabOrderListView list={list} columns={columns} emptyText={t('orderList.empty')} filters={
      <Select className="w-full sm:w-56" aria-label={t('orderList.statusFilter')} value={options.includes(filter) ? filter : null}
        placeholder={kpis.find(kpi => kpi.id === filter)?.label} onChange={value => choose((value ?? ALL) as Filter)}>
        <Label className="sr-only">{t('orderList.statusFilter')}</Label>
        <Select.Trigger><Select.Value /><Select.Indicator /></Select.Trigger>
        <Select.Popover><ListBox aria-label={t('orderList.statusFilter')}>
          {options.map(code => {
            const label = code === ALL ? t('orderList.allStatuses') : t(`status.${code}`)
            return <ListBox.Item key={code} id={code} textValue={label}>
              {code === ALL ? <Label>{label}</Label> : <Label><LabOrderStatusText status={code as LabOrderStatus} /></Label>}<ListBox.ItemIndicator />
            </ListBox.Item>
          })}
        </ListBox></Select.Popover>
      </Select>
    } />
  </>
}
