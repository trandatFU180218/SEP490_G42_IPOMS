import { StatusBadge } from '@/components/common/StatusBadge'
import { useTranslation } from 'react-i18next'
import type { CannotProduceResponse } from '@/types/production'

/** The order keeps its status; it only carries this label until CS handles it. */
export function CannotProduceLabel({ report }: { report: CannotProduceResponse | null }) {
  const { t } = useTranslation('production')
  if (!report) return null
  return <span title={report.reason}>
    <StatusBadge tone="danger">{t('cannotProduce.label')}</StatusBadge>
  </span>
}
