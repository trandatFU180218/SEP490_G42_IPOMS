import { ItemStageTimeline } from '@/domains/order/components/ItemStageTimeline'
import { itemTimeline } from '@/domains/order/mappers/itemTimeline'
import { OrderDetailPage as SharedOrderDetailPage } from '@/domains/order/pages/OrderDetailPage'
import { useOrderWarrantyTabs } from '@/domains/warranty/hooks/useOrderWarrantyTabs'

/**
 * Order detail of the dealer (UC-DE-02): the production progress of each lens pair (FE-03; stage name and status only)
 * and the Warranty tab beside the detail (UC-SL-11/16: Dealer / Branch also submit requests; user 08/12).
 */
export function DealerOrderDetailPage() {
  const warrantyTabs = useOrderWarrantyTabs()
  return (
    <SharedOrderDetailPage
      renderItemExtra={(order, item) => <ItemStageTimeline steps={itemTimeline(order.stages, item.id)} />}
      renderTabs={warrantyTabs}
    />
  )
}
