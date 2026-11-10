import { FieldError, Input, Label, ListBox, Select, TextArea, TextField } from '@heroui/react'
import { cn } from '@/utils/cn'

interface TextInputProps {
  label: string
  value: string
  onChange: (value: string) => void
  error?: string | null
  isRequired?: boolean
  isDisabled?: boolean
  maxLength?: number
  inputMode?: 'text' | 'decimal' | 'numeric'
  placeholder?: string
  /** Label only for assistive tech (inside the RX table). */
  hideLabel?: boolean
  multiline?: boolean
  className?: string
}

/** Labelled HeroUI text field with its error under it (MSG-CM-02/03/04/08 shown in red under the field). */
export function TextInput({ label, value, onChange, error, isRequired, isDisabled, maxLength, inputMode, placeholder, hideLabel, multiline, className }: TextInputProps) {
  return <TextField className={cn('grid min-w-0 gap-1.5', className)} value={value} onChange={onChange} isInvalid={!!error} isDisabled={isDisabled}
    isRequired={isRequired} validationBehavior="aria" aria-label={hideLabel ? label : undefined}>
    {!hideLabel && <Label className="text-sm font-medium">{label}</Label>}
    {multiline ? <TextArea rows={3} maxLength={maxLength} placeholder={placeholder} />
      : <Input maxLength={maxLength} inputMode={inputMode} placeholder={placeholder} className={cn('w-full min-w-0', hideLabel && 'px-2 text-center tabular-nums')} />}
    {error && <FieldError className="text-xs">{error}</FieldError>}
    {multiline && maxLength && <span className="text-right text-xs text-muted-foreground tabular-nums">{value.length}/{maxLength}</span>}
  </TextField>
}

interface SelectFieldProps {
  label: string
  value: string
  options: { id: string; label: string }[]
  onChange: (value: string) => void
  placeholder?: string
  error?: string | null
  isRequired?: boolean
  isDisabled?: boolean
  hideLabel?: boolean
  className?: string
}

export function SelectField({ label, value, options, onChange, placeholder, error, isRequired, isDisabled, hideLabel, className }: SelectFieldProps) {
  return <Select className={cn('grid min-w-0 gap-1.5', className)} value={value || null} placeholder={placeholder} isInvalid={!!error} isDisabled={isDisabled}
    isRequired={isRequired} aria-label={hideLabel ? label : undefined} onChange={next => onChange(next == null ? '' : String(next))}>
    <Label className={cn('text-sm font-medium', hideLabel && 'sr-only')}>{label}</Label>
    <Select.Trigger className="min-h-10"><Select.Value /><Select.Indicator /></Select.Trigger>
    <Select.Popover><ListBox aria-label={label}>
      {options.map(option => <ListBox.Item key={option.id} id={option.id} textValue={option.label}><Label>{option.label}</Label><ListBox.ItemIndicator /></ListBox.Item>)}
    </ListBox></Select.Popover>
    {error && <FieldError className="text-xs">{error}</FieldError>}
  </Select>
}
