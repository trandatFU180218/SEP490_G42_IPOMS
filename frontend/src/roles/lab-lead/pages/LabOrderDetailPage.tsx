import { Button } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate, useParams } from 'react-router'
import { ROUTES } from '@/constants/routes'
import { ORDER_STATUS, type OrderStatus, type RxOrderResponse } from '@/types/order'
import { OrderDetailPage as SharedOrderDetailPage } from '@/domains/order/pages/OrderDetailPage'
import { OrderStageProgress } from '@/domains/production/components/OrderStageProgress'
import { useOrderSetup } from '@/domains/production/hooks/useOrderSetup'
import { TechnicalCheck } from '../components/TechnicalCheck'

/** Orders the Lab Leader still reviews: the header offers "Set up" (UC-LL-01). */
const REVIEW_STATUSES: OrderStatus[] = [ORDER_STATUS.RECEIVED, ORDER_STATUS.WAITING_BLANK]
/** Before release the order has no JOB, so no stage progress is shown (user 27/11). */
const BEFORE_RELEASE: OrderStatus[] = [ORDER_STATUS.DRAFT, ORDER_STATUS.PENDING, ORDER_STATUS.RETURNED, ORDER_STATUS.RECEIVED,
  ORDER_STATUS.WAITING_BLANK, ORDER_STATUS.READY_FOR_PRODUCTION]

/**
 * UC-LL-02 View Order Detail (user 27/11): the Sales order detail without price, dealer, Sales or customer contact (GBR-05),
 * plus the technical limit check of each pair (GBR-LL-06) and, once the order is In process, the stage progress under the
 * order summary. GET /rx-orders/{id} (Lab view) + GET /rx-orders/{id}/production-setup (technical limits only).
 */
export function LabOrderDetailPage() {
  const { t } = useTranslation('production')
  const navigate = useNavigate()
  const setup = useOrderSetup(Number(useParams().orderId)).data

  return <SharedOrderDetailPage
    renderActions={order => REVIEW_STATUSES.includes(order.status) && !order.cannotProduce
      ? <Button variant="primary" onPress={() => navigate(generatePath(ROUTES.PRODUCTION_ORDER_SETUP, { orderId: String(order.id) }))}>{t('actions.setup')}</Button>
      : null}
    renderItemExtra={(_, item) => <TechnicalCheck item={setup?.items.find(entry => entry.itemId === item.id)} />}
    renderSummaryExtra={(order: RxOrderResponse) => !BEFORE_RELEASE.includes(order.status) && order.stages?.length
      ? <OrderStageProgress stages={order.stages} />
      : null} />
}
