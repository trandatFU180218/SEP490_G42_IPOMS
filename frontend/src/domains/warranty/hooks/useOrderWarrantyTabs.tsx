import { useTranslation } from 'react-i18next'
import type { RxOrderResponse } from '@/types/order'
import { OrderWarrantySection } from '../components/OrderWarrantySection'

/**
 * "Warranty" tab of the order detail (user 08/12: warranty beside the order detail on the same screen). Only a Success Delivery
 * order has warranty requests (UC-SL-11), so other orders get no tab.
 */
export function useOrderWarrantyTabs() {
  const { t } = useTranslation('warranty')
  return (order: RxOrderResponse) => order.status === 'SUCCESS_DELIVERY'
    ? [{ id: 'warranty', label: t('requester.title'), content: <OrderWarrantySection order={order} /> }]
    : []
}
