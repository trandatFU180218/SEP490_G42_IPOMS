import { DateField, FieldError, Label } from '@heroui/react'
import { parseDate, type CalendarDate } from '@internationalized/date'
import { cn } from '@/utils/cn'

interface DateInputProps {
  label: string
  /** ISO date `yyyy-MM-dd`, or '' when empty. */
  value: string
  onChange: (value: string) => void
  /** ISO date; earlier dates are invalid. */
  min?: string
  /** ISO date; later dates are invalid (e.g. a "from" date limited by its "to" date). */
  max?: string
  isRequired?: boolean
  isDisabled?: boolean
  isInvalid?: boolean
  errorMessage?: string
  /** Visually hide the label (it stays the accessible name). */
  hideLabel?: boolean
  /** Filter bars: label shown inside the field before the date (still the accessible name), no label row above. */
  compactLabel?: boolean
  className?: string
}

function toDate(value: string | undefined): CalendarDate | null {
  if (!value) return null
  try { return parseDate(value) } catch { return null }
}

/**
 * Date field in DD/MM/YYYY for both languages (React Aria locale vi-VN / en-GB from UiProvider), typed segment by
 * segment. Use it instead of `<input type="date">`, whose format follows the browser language.
 * Value in and out is an ISO `yyyy-MM-dd` string, the format of every date filter and request body.
 */
export function DateInput({ label, value, onChange, min, max, isRequired, isDisabled, isInvalid, errorMessage, hideLabel, compactLabel, className }: DateInputProps) {
  return <DateField className={cn('grid gap-1', className)} value={toDate(value)} minValue={toDate(min) ?? undefined} maxValue={toDate(max) ?? undefined}
    onChange={next => onChange(next ? next.toString() : '')} isRequired={isRequired} isDisabled={isDisabled}
    isInvalid={isInvalid} validationBehavior="aria" granularity="day">
    <Label className={cn((hideLabel || compactLabel) && 'sr-only', !compactLabel && 'text-sm font-medium')}>
      {label}
    </Label>
    <DateField.Group className={cn('tabular-nums', compactLabel ? 'w-auto' : 'w-40')}>
      {/* Filter bars: the label sits inside the field, so every filter control has the same height and top edge. */}
      {compactLabel && <span aria-hidden="true" className="date-field-prefix">{label}</span>}
      <DateField.Input>{segment => <DateField.Segment segment={segment} />}</DateField.Input>
    </DateField.Group>
    {errorMessage && <FieldError>{errorMessage}</FieldError>}
  </DateField>
}
