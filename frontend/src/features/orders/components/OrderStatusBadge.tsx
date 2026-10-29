import { useTranslation } from 'react-i18next'
import { Badge, type BadgeVariant } from '@/components/ui/badge'
import type { OrderStatus } from '@/types/order'

const STATUS_CONFIG: Record<OrderStatus, { variant: BadgeVariant }> = {
  DRAFT: { variant: 'outline' },
  SUBMITTED: { variant: 'secondary' },
  WAITING_LAB: { variant: 'warning' },
  IN_PRODUCTION: { variant: 'default' },
  QC: { variant: 'warning' },
  READY_TO_SHIP: { variant: 'secondary' },
  DELIVERED: { variant: 'success' },
  CANCELLED: { variant: 'destructive' },
}

export function OrderStatusBadge({ status }: { status: OrderStatus }) {
  const { t } = useTranslation('orders')
  const { variant } = STATUS_CONFIG[status] ?? { variant: 'outline' }
  return <Badge variant={variant}>{t(`status.${status}`, { defaultValue: status })}</Badge>
}
