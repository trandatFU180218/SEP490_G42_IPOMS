import { StatusBadge } from '@/components/common/StatusBadge'
import { CheckCircle2, Circle, Clock3, LoaderCircle, PackageCheck, ShieldCheck, XCircle } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { OrderStatus } from '@/types/order'

const PRESENTATION = {
  DRAFT: { icon: Circle, tone: 'neutral' },
  SUBMITTED: { icon: Clock3, tone: 'info' },
  WAITING_LAB: { icon: Clock3, tone: 'warning' },
  IN_PRODUCTION: { icon: LoaderCircle, tone: 'info' },
  QC: { icon: ShieldCheck, tone: 'warning' },
  READY_TO_SHIP: { icon: PackageCheck, tone: 'info' },
  DELIVERED: { icon: CheckCircle2, tone: 'success' },
  CANCELLED: { icon: XCircle, tone: 'danger' },
} as const
export function OrderStatusBadge({ status }: { status: OrderStatus }) {
  const { t } = useTranslation('orders'); const item = PRESENTATION[status] ?? PRESENTATION.DRAFT; const Icon = item.icon
  return <StatusBadge tone={item.tone} icon={Icon}>{t(`status.${status}`, { defaultValue: status })}</StatusBadge>
}
