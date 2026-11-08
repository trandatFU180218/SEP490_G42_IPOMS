import { StatusBadge } from '@/components/common/StatusBadge'
import { Ban, CheckCircle2, Circle, Clock3, LoaderCircle, PackageCheck, PauseCircle, RotateCcw, ShieldCheck, Truck, XCircle } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { OrderStatus } from '@/types/order'

const PRESENTATION = {
  DRAFT: { icon: Circle, tone: 'neutral' },
  PENDING: { icon: Clock3, tone: 'info' },
  RETURN: { icon: RotateCcw, tone: 'warning' },
  RECEIVED: { icon: Clock3, tone: 'info' },
  WAITING_BLANK: { icon: PauseCircle, tone: 'warning' },
  WAITING_FOR_PROCESS: { icon: Clock3, tone: 'info' },
  IN_PROCESS: { icon: LoaderCircle, tone: 'info' },
  READY_TO_DELIVERY: { icon: PackageCheck, tone: 'info' },
  ON_DELIVERING: { icon: Truck, tone: 'info' },
  SUCCESS_DELIVERY: { icon: CheckCircle2, tone: 'success' },
  FAIL_DELIVERY: { icon: XCircle, tone: 'danger' },
  REJECT: { icon: Ban, tone: 'danger' },
  WARRANTY_IN_PROGRESS: { icon: ShieldCheck, tone: 'warning' },
  CANCELLED: { icon: XCircle, tone: 'danger' },
} as const satisfies Record<OrderStatus, unknown>

export function OrderStatusBadge({ status }: { status: OrderStatus }) {
  const { t } = useTranslation('orders'); const item = PRESENTATION[status] ?? PRESENTATION.DRAFT; const Icon = item.icon
  return <StatusBadge tone={item.tone} icon={Icon}>{t(`status.${status}`, { defaultValue: status })}</StatusBadge>
}
