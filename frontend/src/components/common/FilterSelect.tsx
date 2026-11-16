import { Label, ListBox, Select } from '@heroui/react'
import { cn } from '@/utils/cn'
import { StatusText, type StatusTone } from './StatusBadge'

/** `tone`: a status option is written in the colour of its status badge (user 16/11), e.g. "Đang hoạt động" green. */
export interface FilterOption { id: string; label: string; tone?: StatusTone }

/**
 * Single-choice filter of a list screen (status, method, branch…): HeroUI Select with a visually hidden label, the
 * first option usually "All …". Same height as SearchField and DateInput in a FilterBar. Status filters pass the tone of
 * each option (the same *_STATUS_TONE map as the badge in the table), so the option text matches the badge colour.
 */
export function FilterSelect({ label, value, options, onChange, className }: {
  label: string
  value: string
  options: FilterOption[]
  onChange: (value: string) => void
  className?: string
}) {
  return <Select className={cn('w-full sm:w-52', className)} aria-label={label} value={value} onChange={next => onChange(String(next ?? options[0]?.id ?? ''))}>
    <Label className="sr-only">{label}</Label>
    <Select.Trigger><Select.Value /><Select.Indicator /></Select.Trigger>
    <Select.Popover><ListBox aria-label={label}>
      {options.map(option => <ListBox.Item key={option.id} id={option.id} textValue={option.label}><Label>{option.tone ? <StatusText tone={option.tone}>{option.label}</StatusText> : option.label}</Label><ListBox.ItemIndicator /></ListBox.Item>)}
    </ListBox></Select.Popover>
  </Select>
}
