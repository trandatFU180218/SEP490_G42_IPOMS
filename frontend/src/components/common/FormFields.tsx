/**
 * Labelled text input and select with an error under the field (shown after the field was left, or when forced on submit).
 * Shared by every form: RX order, dealer / branch, payment request, credit limit and discount requests.
 */
import { Button, Checkbox, Description, FieldError, Input, Label, ListBox, Select, TextArea, TextField } from '@heroui/react'
import { X } from 'lucide-react'
import { useId, useState } from 'react'
import { cn } from '@/utils/cn'

interface TextInputProps {
  label: string
  value: string
  onChange: (value: string) => void
  error?: string | null
  isRequired?: boolean
  isDisabled?: boolean
  isReadOnly?: boolean
  forceError?: boolean
  maxLength?: number
  inputMode?: 'text' | 'decimal' | 'numeric'
  placeholder?: string
  hideLabel?: boolean
  multiline?: boolean
  className?: string
  onBlur?: () => void
  /** Short help under the field (format, unit, limits); hidden while an error is shown. */
  description?: string
}
export function TextInput({
  label,
  value,
  onChange,
  error,
  isRequired,
  isDisabled,
  isReadOnly,
  forceError,
  maxLength,
  inputMode,
  placeholder,
  hideLabel,
  multiline,
  className,
  onBlur,
  description,
}: TextInputProps) {
  const [touched, setTouched] = useState(false)
  const visible = !!error && (touched || forceError)
  return (
    <TextField
      className={cn('grid min-w-0 content-start gap-1.5', className)}
      value={value}
      onChange={onChange}
      isInvalid={visible}
      isDisabled={isDisabled}
      isReadOnly={isReadOnly}
      onBlur={() => {
        setTouched(true)
        onBlur?.()
      }}
      isRequired={isRequired}
      validationBehavior="aria"
      aria-label={hideLabel ? label : undefined}
    >
      {!hideLabel && <Label className="text-sm font-medium">{label}</Label>}
      {multiline ? (
        <TextArea rows={3} maxLength={maxLength} placeholder={placeholder} />
      ) : (
        <Input
          maxLength={maxLength}
          inputMode={inputMode}
          placeholder={placeholder}
          className={cn('w-full min-w-0', hideLabel && 'px-2 text-center tabular-nums')}
        />
      )}
      {visible ? (
        <FieldError className="text-xs">{error}</FieldError>
      ) : (
        description && <Description className="text-xs leading-snug text-[#475569]">{description}</Description>
      )}
      {multiline && maxLength && (
        <span className="text-right text-xs text-muted tabular-nums">
          {value.length}/{maxLength}
        </span>
      )}
    </TextField>
  )
}
interface SelectFieldProps {
  label: string
  /** Bold text in brackets after the label (e.g. the default coating of a lens feature). */
  labelNote?: string
  value: string
  /** note: extra text shown in bold after the label, in the list only (e.g. how a tint sample reaches the factory). */
  options: { id: string; label: string; note?: string }[]
  onChange: (value: string) => void
  placeholder?: string
  error?: string | null
  isRequired?: boolean
  isDisabled?: boolean
  hideLabel?: boolean
  className?: string
  allowClear?: boolean
  clearLabel?: string
}
export function SelectField({
  label,
  labelNote,
  value,
  options,
  onChange,
  placeholder,
  error,
  isRequired,
  isDisabled,
  hideLabel,
  className,
  allowClear,
  clearLabel,
}: SelectFieldProps) {
  const [open, setOpen] = useState(false)
  const fieldId = useId()
  const labelId = `${fieldId}-label`
  const valueId = `${fieldId}-value`
  // content-start: in a taller grid row the field keeps its height, so the clear button stays on the trigger.
  return (
    <div className={cn('grid min-w-0 content-start gap-1.5', className)}>
      <div className="relative">
        <Select
          className="min-w-0 gap-1.5"
          value={value || null}
          placeholder={placeholder}
          isOpen={open}
          onOpenChange={setOpen}
          isInvalid={!!error}
          isDisabled={isDisabled}
          isRequired={isRequired}
          aria-labelledby={labelId}
          aria-label={hideLabel ? label : undefined}
          onChange={next => onChange(next == null ? '' : String(next))}
        >
          <Label id={labelId} className={cn('text-sm font-medium', hideLabel && 'sr-only')}>
            {label}
            {labelNote && <strong className="font-semibold normal-case"> ({labelNote})</strong>}
          </Label>
          <Select.Trigger aria-label={label} aria-labelledby={labelId} aria-describedby={valueId} className="pr-14">
            <Select.Value id={valueId} />
            <Select.Indicator />
          </Select.Trigger>
          <Select.Popover>
            <ListBox aria-label={label}>
              {options.map(option => (
                <ListBox.Item
                  key={option.id}
                  id={option.id}
                  textValue={option.label}
                  onClickCapture={event => {
                    if (allowClear && option.id === value) {
                      event.preventDefault()
                      event.stopPropagation()
                      onChange('')
                      setOpen(false)
                    }
                  }}
                >
                  <Label>
                    {option.label}
                    {option.note && <strong className="font-semibold"> ({option.note})</strong>}
                  </Label>
                  <ListBox.ItemIndicator />
                </ListBox.Item>
              ))}
            </ListBox>
          </Select.Popover>
        </Select>
        {allowClear && value && !isDisabled && (
          <Button
            className="absolute bottom-1 right-7 h-8 w-6 min-w-6"
            size="sm"
            variant="ghost"
            isIconOnly
            aria-label={clearLabel ?? `Clear ${label}`}
            onPress={() => onChange('')}
          >
            <X size={12} />
          </Button>
        )}
      </div>
      {error && (
        <p className="text-xs text-danger" role="alert">
          {error}
        </p>
      )}
    </div>
  )
}

/** Labelled group of checkboxes (roles, permissions, coatings…); error under the group. */
export function CheckList({
  label,
  options,
  value,
  onChange,
  error,
  isDisabled,
  columns = 2,
  className,
}: {
  label: string
  options: { id: string; label: string; description?: string; isDisabled?: boolean }[]
  value: string[]
  onChange: (value: string[]) => void
  error?: string | null
  isDisabled?: boolean
  columns?: 1 | 2 | 3
  className?: string
}) {
  return (
    <fieldset className={cn('grid min-w-0 gap-2', className)}>
      <legend className="mb-1 text-sm font-medium">{label}</legend>
      <div
        className={cn(
          'grid gap-x-6 gap-y-2',
          columns === 1 ? 'grid-cols-1' : columns === 2 ? 'sm:grid-cols-2' : 'sm:grid-cols-2 lg:grid-cols-3',
        )}
      >
        {options.map(option => (
          <Checkbox
            key={option.id}
            isSelected={value.includes(option.id)}
            isDisabled={isDisabled || option.isDisabled}
            onChange={selected => onChange(selected ? [...value, option.id] : value.filter(item => item !== option.id))}
          >
            <Checkbox.Content>
              <Checkbox.Control>
                <Checkbox.Indicator />
              </Checkbox.Control>
              <span className="grid text-sm">
                <span>{option.label}</span>
                {option.description && <small className="text-muted">{option.description}</small>}
              </span>
            </Checkbox.Content>
          </Checkbox>
        ))}
      </div>
      {error && (
        <p className="text-xs text-danger" role="alert">
          {error}
        </p>
      )}
    </fieldset>
  )
}
