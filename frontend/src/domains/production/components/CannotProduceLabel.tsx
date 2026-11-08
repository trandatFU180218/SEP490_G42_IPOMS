import { Chip } from '@heroui/react'
import { Ban } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { CannotProduceResponse } from '@/types/production'

/** The order keeps its status; it only carries this label until CS handles it. */
export function CannotProduceLabel({ report }: { report: CannotProduceResponse | null }) {
  const { t } = useTranslation('production')
  if (!report) return null
  return <span title={report.reason}>
    <Chip size="sm" variant="soft" className="gap-1.5 whitespace-nowrap bg-danger-soft text-destructive"><Ban size={13} aria-hidden="true" />{t('cannotProduce.label')}</Chip>
  </span>
}
