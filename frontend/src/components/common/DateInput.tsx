import { Calendar, DateField, DatePicker, FieldError, Label } from '@heroui/react'
import { parseDate, type CalendarDate } from '@internationalized/date'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { cn } from '@/utils/cn'
import { formatDate } from '@/utils/format'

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
  /** Fill the width of its grid cell (form layouts) instead of the default 11rem field. */
  fullWidth?: boolean
  /** Filter bars: label shown inside the field before the date (still the accessible name), no label row above. */
  compactLabel?: boolean
  className?: string
}

function toDate(value: string | undefined): CalendarDate | null {
  if (!value) return null
  try { return parseDate(value) } catch { return null }
}

/**
 * Date field in DD/MM/YYYY for both languages (React Aria locale vi-VN / en-GB from UiProvider). A click on the field opens a
 * calendar (user 16/11); the date can still be typed segment by segment. Days outside `min` / `max` cannot be picked in the
 * calendar, and a typed date outside them shows an error under the field (unless the screen passes its own `errorMessage`).
 * Use it instead of `<input type="date">`, whose format follows the browser language.
 * Value in and out is an ISO `yyyy-MM-dd` string, the format of every date filter and request body.
 */
export function DateInput({ label, value, onChange, min, max, isRequired, isDisabled, isInvalid, errorMessage, hideLabel, compactLabel, fullWidth, className }: DateInputProps) {
  const { t } = useTranslation('common')
  const [open, setOpen] = useState(false)
  const date = toDate(value)
  // ISO strings compare in date order.
  const rangeError = !value || isDisabled ? undefined
    : min && value < min ? t('validation.dateMin', { date: formatDate(min) })
      : max && value > max ? t('validation.dateMax', { date: formatDate(max) }) : undefined
  const message = errorMessage ?? rangeError
  return <DatePicker className={cn('grid gap-1', className)} value={date} minValue={toDate(min) ?? undefined} maxValue={toDate(max) ?? undefined}
    onChange={next => onChange(next ? next.toString() : '')} isRequired={isRequired} isDisabled={isDisabled}
    isInvalid={isInvalid || !!rangeError} validationBehavior="aria" granularity="day" isOpen={open} onOpenChange={setOpen}>
    <Label className={cn((hideLabel || compactLabel) && 'sr-only', !compactLabel && 'text-sm font-medium')}>
      {label}
    </Label>
    {/* A click anywhere on the field (not only the calendar icon) opens the calendar. The group handles presses itself,
      * so the click is caught on a wrapper in the capture phase; the keyboard keeps the trigger button (Alt+↓ / Enter). */}
    <div className={cn(compactLabel ? 'w-auto' : fullWidth ? 'w-full' : 'w-44')} onClickCapture={() => { if (!isDisabled) setOpen(true) }}>
    <DateField.Group className="date-input w-full tabular-nums">
      {/* Filter bars: the label sits inside the field, so every filter control has the same height and top edge. */}
      {compactLabel && <span aria-hidden="true" className="date-field-prefix">{label}</span>}
      <DateField.Input>{segment => <DateField.Segment segment={segment} />}</DateField.Input>
      <DateField.Suffix>
        <DatePicker.Trigger aria-label={t('datePicker.open', { field: label })}><DatePicker.TriggerIndicator /></DatePicker.Trigger>
      </DateField.Suffix>
    </DateField.Group>
    </div>
    {message && <FieldError>{message}</FieldError>}
    <DatePicker.Popover>
      {/* min / max again on the calendar: HeroUI's Calendar does not take them from the picker, so past days stayed pickable. */}
      <Calendar aria-label={label} minValue={toDate(min) ?? undefined} maxValue={toDate(max) ?? undefined}>
        <Calendar.Header>
          <Calendar.YearPickerTrigger>
            <Calendar.YearPickerTriggerHeading />
            <Calendar.YearPickerTriggerIndicator />
          </Calendar.YearPickerTrigger>
          <Calendar.NavButton slot="previous" />
          <Calendar.NavButton slot="next" />
        </Calendar.Header>
        <Calendar.Grid>
          <Calendar.GridHeader>{day => <Calendar.HeaderCell>{day}</Calendar.HeaderCell>}</Calendar.GridHeader>
          <Calendar.GridBody>{day => <Calendar.Cell date={day} />}</Calendar.GridBody>
        </Calendar.Grid>
        <Calendar.YearPickerGrid>
          <Calendar.YearPickerGridBody>{({ year }) => <Calendar.YearPickerCell year={year} />}</Calendar.YearPickerGridBody>
        </Calendar.YearPickerGrid>
      </Calendar>
    </DatePicker.Popover>
  </DatePicker>
}
