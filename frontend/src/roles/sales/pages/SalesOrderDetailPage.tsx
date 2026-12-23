import { OrderDetailPage as SharedOrderDetailPage } from '@/domains/order/pages/OrderDetailPage'
import { useOrderWarrantyTabs } from '@/domains/warranty/hooks/useOrderWarrantyTabs'

/** Order detail for the Sales (UC-DE-02, assigned dealers only) with the Warranty tab (UC-SL-11/16, user 08/12). */
export function SalesOrderDetailPage() {
  const warrantyTabs = useOrderWarrantyTabs()
  return <SharedOrderDetailPage renderTabs={warrantyTabs} />
}
