import { OrderDetailPage as SharedOrderDetailPage } from '@/domains/order/pages/OrderDetailPage'
import { OrderWarrantySection } from '@/domains/warranty/components/OrderWarrantySection'

/** Order detail for the Sales (UC-DE-02, assigned dealers only) with the Warranty section (UC-SL-11/16). */
export function SalesOrderDetailPage() {
  return <SharedOrderDetailPage renderExtra={order => <OrderWarrantySection order={order} />} />
}
