import { ItemStageTimeline } from '@/domains/order/components/ItemStageTimeline'
import { itemTimeline } from '@/domains/order/mappers/itemTimeline'
import { OrderDetailPage as SharedOrderDetailPage } from '@/domains/order/pages/OrderDetailPage'
import { OrderWarrantySection } from '@/domains/warranty/components/OrderWarrantySection'

/**
 * Order detail of the dealer (UC-DE-02): the production progress of each lens pair (FE-03; stage name and status only)
 * and the Warranty section (UC-SL-11/16: Dealer / Branch also submit requests).
 */
export function DealerOrderDetailPage() {
  return (
    <SharedOrderDetailPage
      renderItemExtra={(order, item) => <ItemStageTimeline steps={itemTimeline(order.stages, item.id)} />}
      renderExtra={order => <OrderWarrantySection order={order} />}
    />
  )
}
