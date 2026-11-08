import { Chip } from '@heroui/react'
import { CirclePause, Clock3, LoaderCircle, PackageCheck, PlayCircle, XCircle } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { LabOrderStatus } from '@/types/production'

const PRESENTATION = {
  RECEIVED: { icon: Clock3, tone: 'bg-info-soft text-info' },
  WAITING_BLANK: { icon: CirclePause, tone: 'bg-warning-soft text-warning-text' },
  WAITING_FOR_PROCESS: { icon: PlayCircle, tone: 'bg-info-soft text-info' },
  IN_PROCESS: { icon: LoaderCircle, tone: 'bg-info-soft text-info' },
  READY_TO_DELIVERY: { icon: PackageCheck, tone: 'bg-success-soft text-success-text' },
  CANCELLED: { icon: XCircle, tone: 'bg-danger-soft text-destructive' },
} as const

export function LabOrderStatusChip({ status }: { status: LabOrderStatus }) {
  const { t } = useTranslation('production')
  const item = PRESENTATION[status] ?? PRESENTATION.RECEIVED
  const Icon = item.icon
  return <Chip className={`${item.tone} gap-1.5 whitespace-nowrap`} size="sm" variant="soft"><Icon size={13} aria-hidden="true" />{t(`status.${status}`, { defaultValue: status })}</Chip>
}
