import { Chip } from '@heroui/react'
import { CheckCircle2, Circle, Clock3, LoaderCircle, PackageCheck, ShieldCheck, XCircle } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { OrderStatus } from '@/types/order'

const PRESENTATION = {
  DRAFT: { icon: Circle, tone: 'bg-draft-soft text-muted-foreground' },
  SUBMITTED: { icon: Clock3, tone: 'bg-info-soft text-info' },
  WAITING_LAB: { icon: Clock3, tone: 'bg-warning-soft text-warning-text' },
  IN_PRODUCTION: { icon: LoaderCircle, tone: 'bg-info-soft text-info' },
  QC: { icon: ShieldCheck, tone: 'bg-warning-soft text-warning-text' },
  READY_TO_SHIP: { icon: PackageCheck, tone: 'bg-info-soft text-info' },
  DELIVERED: { icon: CheckCircle2, tone: 'bg-success-soft text-success-text' },
  CANCELLED: { icon: XCircle, tone: 'bg-danger-soft text-destructive' },
} as const
export function OrderStatusBadge({ status }: { status: OrderStatus }) {
  const { t } = useTranslation('orders'); const item = PRESENTATION[status] ?? PRESENTATION.DRAFT; const Icon = item.icon
  return <Chip className={`${item.tone} gap-1.5 whitespace-nowrap`} size="sm" variant="soft"><Icon size={13} aria-hidden="true" />{t(`status.${status}`, { defaultValue: status })}</Chip>
}
