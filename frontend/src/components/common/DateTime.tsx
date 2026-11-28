import { formatDate, formatTime } from '@/utils/format'

type DateValue = string | number | Date | null | undefined

/**
 * Date and time for display: "HH:mm dd/MM/yyyy" with the time in the brand blue (user 29/11: every time of the project the same
 * way). Use it wherever a date-time stands on its own (table cell, detail row, "from → to"); a time inside a translated sentence
 * stays plain text (formatDateTime).
 */
export function DateTime({ value, fallback = '-' }: { value: DateValue; fallback?: string }) {
  const time = formatTime(value, '')
  if (!time) return <>{fallback}</>
  return <span className="tabular-nums"><span className="text-brand">{time}</span> {formatDate(value)}</span>
}
