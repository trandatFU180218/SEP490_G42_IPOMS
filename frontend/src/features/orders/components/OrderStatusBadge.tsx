import { Chip } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import type { OrderStatus } from '@/types/order'

const COLORS = { DRAFT: 'default', SUBMITTED: 'accent', WAITING_LAB: 'warning', IN_PRODUCTION: 'accent',
  QC: 'warning', READY_TO_SHIP: 'accent', DELIVERED: 'success', CANCELLED: 'danger' } as const
export function OrderStatusBadge({ status }: { status: OrderStatus }) {
  const { t } = useTranslation('orders')
  return <Chip size="sm" color={COLORS[status] ?? 'default'} variant="soft">{t(`status.${status}`, { defaultValue: status })}</Chip>
}
