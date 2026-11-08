import { StatusBadge } from '@/components/common/StatusBadge'
import { CirclePause, Clock3, LoaderCircle, PackageCheck, PlayCircle, ShieldCheck, XCircle } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { LabOrderStatus } from '@/types/production'

const PRESENTATION = {
  RECEIVED: { icon: Clock3, tone: 'info' },
  WAITING_BLANK: { icon: CirclePause, tone: 'warning' },
  WAITING_FOR_PROCESS: { icon: PlayCircle, tone: 'info' },
  IN_PROCESS: { icon: LoaderCircle, tone: 'info' },
  READY_TO_DELIVERY: { icon: PackageCheck, tone: 'success' },
  WARRANTY_IN_PROGRESS: { icon: ShieldCheck, tone: 'warning' },
  CANCELLED: { icon: XCircle, tone: 'danger' },
} as const

export function LabOrderStatusChip({ status }: { status: LabOrderStatus }) {
  const { t } = useTranslation('production')
  const item = PRESENTATION[status] ?? PRESENTATION.RECEIVED
  const Icon = item.icon
  return <StatusBadge tone={item.tone} icon={Icon}>{t(`status.${status}`, { defaultValue: status })}</StatusBadge>
}
