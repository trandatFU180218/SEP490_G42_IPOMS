import { ComboBox, FieldError, Input, Label, ListBox } from '@heroui/react'

interface SelectOption { id: string; label: string }

interface SearchableSelectFieldProps {
  label: string
  value: string
  options: SelectOption[]
  onChange: (id: string) => void
  placeholder?: string
  error?: string | null
  isRequired?: boolean
}

export function SearchableSelectField({ label, value, options, onChange, placeholder, error, isRequired }: SearchableSelectFieldProps) {
  return <ComboBox fullWidth defaultItems={options} value={value || null} onChange={key => onChange(key == null ? '' : String(key))}
    isRequired={isRequired} isInvalid={!!error} validationBehavior="aria">
    <Label>{label}</Label>
    <ComboBox.InputGroup><Input placeholder={placeholder} /><ComboBox.Trigger /></ComboBox.InputGroup>
    <ComboBox.Popover>
      <ListBox<SelectOption>>{option => <ListBox.Item id={option.id} textValue={option.label}>{option.label}</ListBox.Item>}</ListBox>
    </ComboBox.Popover>
    {error && <FieldError>{error}</FieldError>}
  </ComboBox>
}
