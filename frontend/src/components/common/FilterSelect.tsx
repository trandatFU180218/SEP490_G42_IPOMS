import { Label, ListBox, Select } from '@heroui/react'
import { cn } from '@/utils/cn'

export interface FilterOption { id: string; label: string }

/**
 * Single-choice filter of a list screen (status, method, branch…): HeroUI Select with a visually hidden label, the
 * first option usually "All …". Same height as SearchField and DateInput in a FilterBar.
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
      {options.map(option => <ListBox.Item key={option.id} id={option.id} textValue={option.label}><Label>{option.label}</Label><ListBox.ItemIndicator /></ListBox.Item>)}
    </ListBox></Select.Popover>
  </Select>
}
