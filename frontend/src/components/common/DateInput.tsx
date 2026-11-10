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
  isRequired?: boolean
  isDisabled?: boolean
  isInvalid?: boolean
  errorMessage?: string
  /** Visually hide the label (it stays the accessible name). */
  hideLabel?: boolean
  /** Smaller label for filter bars (12px, muted) instead of the form label. */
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
export function DateInput({ label, value, onChange, min, isRequired, isDisabled, isInvalid, errorMessage, hideLabel, compactLabel, className }: DateInputProps) {
  return <DateField className={cn('grid gap-1', className)} value={toDate(value)} minValue={toDate(min) ?? undefined}
    onChange={next => onChange(next ? next.toString() : '')} isRequired={isRequired} isDisabled={isDisabled}
    isInvalid={isInvalid} validationBehavior="aria" granularity="day">
    <Label className={cn(hideLabel && 'sr-only', compactLabel ? 'text-xs text-muted-foreground' : 'text-sm font-medium')}>
      {label}{isRequired && !compactLabel && <span aria-hidden="true" className="ml-1 text-destructive">*</span>}
    </Label>
    <DateField.Group className="w-40 tabular-nums">
      <DateField.Input>{segment => <DateField.Segment segment={segment} />}</DateField.Input>
    </DateField.Group>
    {errorMessage && <FieldError>{errorMessage}</FieldError>}
  </DateField>
}
