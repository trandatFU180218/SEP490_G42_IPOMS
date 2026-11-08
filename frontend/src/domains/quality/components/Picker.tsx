import { Label, ListBox, Select } from '@heroui/react'
import { useTranslation } from 'react-i18next'

const NONE = '__none'

export interface PickerProps<T extends string | number> {
  id: string
  label: string
  value: T | null
  options: { id: T; label: string }[]
  onChange: (value: T | null) => void
  required?: boolean
  error?: string | null
  disabled?: boolean
}

/** Single select; optional pickers get an empty "—" choice. */
export function Picker<T extends string | number>({ id, label, value, options, onChange, required, error, disabled }: PickerProps<T>) {
  const { t } = useTranslation('quality')
  const items = required ? options : [{ id: NONE, label: t('defect.none') }, ...options]
  return <Select className="w-full" isDisabled={disabled} isInvalid={!!error} aria-label={label} placeholder={t('defect.choose')}
    value={value ?? (required ? null : NONE)}
    onChange={next => {
      const option = options.find(item => String(item.id) === String(next))
      onChange(option ? option.id : null)
    }}>
    <Label id={`${id}-label`}>{label}{required && <span aria-hidden="true" className="ml-1 text-destructive">*</span>}</Label>
    <Select.Trigger className="min-h-10"><Select.Value /><Select.Indicator /></Select.Trigger>
    <Select.Popover><ListBox aria-labelledby={`${id}-label`}>
      {items.map(item => <ListBox.Item key={String(item.id)} id={item.id} textValue={item.label}>
        <Label>{item.label}</Label><ListBox.ItemIndicator />
      </ListBox.Item>)}
    </ListBox></Select.Popover>
    {error && <p role="alert" className="text-sm text-destructive">{error}</p>}
  </Select>
}
