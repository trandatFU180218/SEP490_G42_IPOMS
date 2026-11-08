import { Chip } from '@heroui/react'
import { CalendarClock } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { formatDate } from '@/utils/format'
import { isOverdue } from '../utils/labDate'

/** Expected blank date of a Waiting Blank order; red once the date has passed. */
export function ExpectedDateBadge({ date }: { date: string | null }) {
  const { t } = useTranslation('production')
  if (!date) return null
  const overdue = isOverdue(date)
  return <Chip size="sm" variant="soft" className={`gap-1.5 whitespace-nowrap tabular-nums ${overdue ? 'bg-danger-soft text-destructive' : 'bg-warning-soft text-warning-text'}`}>
    <CalendarClock size={13} aria-hidden="true" />
    {t(overdue ? 'waitingBlank.overdueBadge' : 'waitingBlank.badge', { date: formatDate(date) })}
  </Chip>
}
