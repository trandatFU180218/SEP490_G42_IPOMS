import { StatusBadge, StatusText } from '@/components/common/StatusBadge'
import { useTranslation } from 'react-i18next'
import type { OrderStatus } from '@/types/order'

const PRESENTATION = {
  DRAFT: { tone: 'neutral' },
  PENDING: { tone: 'neutral' },
  RETURNED: { tone: 'warning' },
  RECEIVED: { tone: 'warning' },
  WAITING_BLANK: { tone: 'neutral' },
  READY_FOR_PRODUCTION: { tone: 'info' },
  IN_PROCESS: { tone: 'info' },
  READY_TO_DELIVERY: { tone: 'info' },
  ON_DELIVERING: { tone: 'info' },
  SUCCESS_DELIVERY: { tone: 'success' },
  FAIL_DELIVERY: { tone: 'danger' },
  REJECTED: { tone: 'danger' },
  WARRANTY_IN_PROGRESS: { tone: 'warning' },
  CANCELLED: { tone: 'danger' },
} as const satisfies Record<OrderStatus, unknown>

export function OrderStatusBadge({ status }: { status: OrderStatus }) {
  const { t } = useTranslation('orders'); const item = PRESENTATION[status] ?? PRESENTATION.DRAFT
  return <StatusBadge tone={item.tone}>{t(`status.${status}`, { defaultValue: status })}</StatusBadge>
}

/** Same status colour as text only, for the status filter options. */
export function OrderStatusText({ status }: { status: OrderStatus }) {
  const { t } = useTranslation('orders'); const item = PRESENTATION[status] ?? PRESENTATION.DRAFT
  return <StatusText tone={item.tone}>{t(`status.${status}`, { defaultValue: status })}</StatusText>
}
