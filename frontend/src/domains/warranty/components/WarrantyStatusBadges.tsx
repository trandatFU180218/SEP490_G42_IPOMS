import { useTranslation } from 'react-i18next'
import { StatusBadge } from '@/components/common/StatusBadge'
import type { OldLensStatus, WarrantyProcessingStatus, WarrantyRequestStatus } from '@/types/warranty'
import { OLD_LENS_PRESENTATION, PROCESSING_PRESENTATION, REQUEST_STATUS_PRESENTATION } from '../constants/warrantyPolicy'

/** ProcessingStatus is blank until CS accepts the request. */
export function ProcessingStatusBadge({ status }: { status: WarrantyProcessingStatus | null }) {
  const { t } = useTranslation('warranty')
  if (!status) return <span className="text-muted-foreground">-</span>
  const item = PROCESSING_PRESENTATION[status]
  return <StatusBadge tone={item.tone}>{t(item.labelKey)}</StatusBadge>
}

export function RequestStatusBadge({ status }: { status: WarrantyRequestStatus }) {
  const { t } = useTranslation('warranty')
  const item = REQUEST_STATUS_PRESENTATION[status]
  return <StatusBadge tone={item.tone}>{t(item.labelKey)}</StatusBadge>
}

export function OldLensBadge({ status }: { status: OldLensStatus }) {
  const { t } = useTranslation('warranty')
  const item = OLD_LENS_PRESENTATION[status]
  return <StatusBadge tone={item.tone}>{t(item.labelKey)}</StatusBadge>
}
