import { Button } from '@heroui/react'
import { ShieldPlus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import { warrantyEndDate } from '@/constants/warrantyRules'
import type { RxOrderResponse } from '@/types/order'
import type { WarrantyRequestRow } from '@/types/warranty'
import { formatDate } from '@/utils/format'
import { useWarrantyRequests } from '../hooks/useWarrantyRequests'
import { ProcessingStatusBadge, RequestStatusBadge } from './WarrantyStatusBadges'
import { SubmitWarrantyRequestDialog } from './SubmitWarrantyRequestDialog'
import { DateTime } from '@/components/common/DateTime'

/** Delivered date of the order: the last successful delivery (the warranty runs 12 months from it, GBR-CS-01). */
function deliveredDateOf(order: RxOrderResponse): string | null {
  return (order.deliveries ?? []).filter(row => row.status === 'SUCCESS' && row.deliveredAt).map(row => row.deliveredAt!).sort().at(-1) ?? null
}

/**
 * Warranty section of the order detail for the requester (Sales / Dealer / Branch): the warranty requests of the order
 * (UC-SL-16) and "Request warranty" on a Success Delivery order (UC-SL-11). A row opens the request detail.
 */
export function OrderWarrantySection({ order }: { order: RxOrderResponse }) {
  const { t } = useTranslation('warranty'); const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const delivered = order.status === 'SUCCESS_DELIVERY'
  const { data, isLoading } = useWarrantyRequests({ orderId: order.id, page: 0, size: 50 })
  const deliveredAt = deliveredDateOf(order)
  const columns: DataTableColumn<WarrantyRequestRow>[] = [
    { key: 'code', header: t('requester.columns.code'), cell: row => <span className="order-code order-code--link tabular-nums">{row.requestCode}</span> },
    { key: 'item', header: t('requester.columns.item'), cell: row => row.itemLabel },
    { key: 'eyes', header: t('requester.columns.eyes'), cell: row => row.defectEyes.join(' + ') },
    { key: 'status', header: t('requester.columns.status'), wrap: true, cell: row => <div className="flex flex-wrap gap-1">
      <RequestStatusBadge status={row.requestStatus} />{row.requestStatus === 'ACCEPTED' && <ProcessingStatusBadge status={row.processingStatus} />}</div> },
    { key: 'date', header: t('requester.columns.submittedAt'), cell: row => <span className="tabular-nums"><DateTime value={row.submittedAt} /></span> },
  ]
  if (!delivered && !data?.content.length) return null
  return <Section title={t('requester.title')} flush
    description={deliveredAt ? t('requester.validUntil', { date: formatDate(warrantyEndDate(deliveredAt)) }) : undefined}
    actions={delivered ? <Button size="sm" variant="outline" onPress={() => setOpen(true)}><ShieldPlus size={14} aria-hidden="true" />{t('requester.request')}</Button> : undefined}>
    <DataTable columns={columns} data={data?.content} getRowKey={row => row.id} isLoading={isLoading} emptyText={t('requester.none')} label={t('requester.title')}
      onRowClick={row => navigate(generatePath(ROUTES.ORDER_WARRANTY_REQUEST, { orderId: String(order.id), requestId: String(row.id) }))} />
    {open && <SubmitWarrantyRequestDialog order={order} deliveredAt={deliveredAt} onClose={() => setOpen(false)} />}
  </Section>
}
