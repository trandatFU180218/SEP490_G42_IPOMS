import { StatusBadge } from '@/components/common/StatusBadge'
import { useTranslation } from 'react-i18next'
import { formatDate } from '@/utils/format'
import { isOverdue } from '../utils/labDate'

/** Expected blank date of a Waiting Blank order; red once the date has passed. */
export function ExpectedDateBadge({ date }: { date: string | null }) {
  const { t } = useTranslation('production')
  if (!date) return null
  const overdue = isOverdue(date)
  return <StatusBadge tone={overdue ? 'danger' : 'warning'}>
    {overdue ? t('waitingBlank.overdueBadge', { date: formatDate(date) }) : t('waitingBlank.badge', { date: formatDate(date) })}
  </StatusBadge>
}
