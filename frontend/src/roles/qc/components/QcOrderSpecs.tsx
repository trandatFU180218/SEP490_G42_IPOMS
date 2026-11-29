import { Skeleton } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { OrderSpecSections } from '@/domains/order/pages/OrderDetailPage'
import { useOrder } from '@/domains/order/hooks/useOrders'

/**
 * The specifications of one lens pair, in the same sections as the Lab Leader's order detail (user 29/11): no price,
 * dealer or customer data. GET /rx-orders/{id}.
 * The BE hides from QC what it hides from the Lab Leader; the 403 notice is only for a server without that change.
 */
export function QcOrderSpecs({ orderId, itemId }: { orderId: number; itemId: number }) {
  const { t } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const order = useOrder(orderId)

  if (order.error) {
    return order.error instanceof ApiError && order.error.status === 403
      ? <p role="status" className="rounded-md border border-warning/40 p-3 text-sm text-warning-text">{t('orderSpecs.forbidden')}</p>
      : <FeedbackNotice status="danger" message={errorMessage(order.error)} eventKey={order.errorUpdatedAt} />
  }
  if (!order.data) return order.isLoading ? <Skeleton className="h-72 w-full rounded-lg" /> : null
  const pair = order.data.items.filter(item => item.id === itemId)
  return <OrderSpecSections order={pair.length ? { ...order.data, items: pair } : order.data} />
}
