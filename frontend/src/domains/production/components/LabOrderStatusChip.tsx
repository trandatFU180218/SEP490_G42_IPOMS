import { StatusBadge, StatusText } from '@/components/common/StatusBadge'
import { useTranslation } from 'react-i18next'
import type { LabOrderStatus } from '@/types/production'

const PRESENTATION = {
  RECEIVED: { tone: 'warning' },
  WAITING_BLANK: { tone: 'neutral' },
  READY_FOR_PRODUCTION: { tone: 'info' },
  IN_PROCESS: { tone: 'info' },
  READY_TO_DELIVERY: { tone: 'success' },
  WARRANTY_IN_PROGRESS: { tone: 'warning' },
  CANCELLED: { tone: 'danger' },
} as const

export function LabOrderStatusChip({ status }: { status: LabOrderStatus }) {
  const { t } = useTranslation('production')
  const item = PRESENTATION[status] ?? PRESENTATION.RECEIVED
  return <StatusBadge tone={item.tone}>{t(`status.${status}`, { defaultValue: status })}</StatusBadge>
}

/** Same status colour as text only, for the status filter options. */
export function LabOrderStatusText({ status }: { status: LabOrderStatus }) {
  const { t } = useTranslation('production')
  const item = PRESENTATION[status] ?? PRESENTATION.RECEIVED
  return <StatusText tone={item.tone}>{t(`status.${status}`, { defaultValue: status })}</StatusText>
}
