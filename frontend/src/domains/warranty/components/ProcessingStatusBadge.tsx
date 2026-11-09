import { useTranslation } from 'react-i18next'
import { StatusBadge } from '@/components/common/StatusBadge'
import type { WarrantyProcessingStatus } from '@/types/warranty'
import { PROCESSING_PRESENTATION } from '../constants/warrantyPolicy'

export function ProcessingStatusBadge({ status }: { status: WarrantyProcessingStatus }) {
  const { t } = useTranslation('warranty')
  const item = PROCESSING_PRESENTATION[status]
  return <StatusBadge tone={item.tone}>{t(item.labelKey)}</StatusBadge>
}
