import { FieldError, Label, ListBox, Select, TextArea, TextField } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { REASON_MAX_LENGTH, REASON_MIN_LENGTH, REASON_RULES, type ReasonCategoryGroup } from '../constants/labLeaderPolicy'
import { useReasonCategories } from '../hooks/useOrderSetup'

const NO_CATEGORY = '__none'

interface ReasonFieldProps {
  id: string
  label: string
  value: string
  onChange: (value: string) => void
  /** i18n key in the "production" namespace, or a server message. */
  error?: string
  required?: boolean
  disabled?: boolean
  /** Shows the category picker of this group when the policy configures categories. */
  categoryGroup?: ReasonCategoryGroup
  category?: string | null
  onCategoryChange?: (value: string | null) => void
  categoryError?: string
}

/** Reason textarea with a character counter and an optional category picker. */
// PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B0: REASON_RULES, REASON_MAX_LENGTH)
export function ReasonField({ id, label, value, onChange, error, required = true, disabled, categoryGroup, category = null, onCategoryChange, categoryError }: ReasonFieldProps) {
  const { t } = useTranslation('production')
  const categories = useReasonCategories(categoryGroup).data ?? []
  const categoryRequired = categoryGroup ? REASON_RULES[categoryGroup].categoryRequired : false
  const minLength = categoryGroup ? REASON_RULES[categoryGroup].minLength : REASON_MIN_LENGTH
  return <div className="grid gap-4">
    {categories.length > 0 && onCategoryChange && <Select className="w-full" isDisabled={disabled} isInvalid={!!categoryError}
      aria-label={t('reason.category')} placeholder={t('reason.categoryPlaceholder')}
      value={category ?? (categoryRequired ? null : NO_CATEGORY)}
      onChange={next => onCategoryChange(next === NO_CATEGORY || next === null ? null : String(next))}>
      <Label>{t('reason.category')}{categoryRequired && <span aria-hidden="true" className="ml-1 text-destructive">*</span>}</Label>
      <Select.Trigger className="min-h-10"><Select.Value /><Select.Indicator /></Select.Trigger>
      <Select.Popover><ListBox aria-label={t('reason.category')}>
        {[...(categoryRequired ? [] : [{ code: NO_CATEGORY, name: '' }]), ...categories].map(({ code, name }) => <ListBox.Item key={code} id={code} textValue={t(`reasonCategories.${code}`, { defaultValue: name })}>
          <Label>{t(`reasonCategories.${code}`, { defaultValue: name })}</Label><ListBox.ItemIndicator />
        </ListBox.Item>)}
      </ListBox></Select.Popover>
      {categoryError && <FieldError>{t(categoryError)}</FieldError>}
    </Select>}
    <TextField className="w-full gap-2" isInvalid={!!error} isDisabled={disabled} validationBehavior="aria" value={value} onChange={onChange}>
      <Label htmlFor={id} className="text-sm font-medium">{label}{required && <span aria-hidden="true" className="ml-1 text-destructive">*</span>}</Label>
      <TextArea id={id} rows={3} maxLength={REASON_MAX_LENGTH} aria-required={required} aria-describedby={`${id}-counter`} />
      <div className="flex items-start justify-between gap-3">
        <span className="min-w-0">{error && <FieldError>{t(error, { min: minLength, max: REASON_MAX_LENGTH, length: value.trim().length })}</FieldError>}</span>
        <span id={`${id}-counter`} className="shrink-0 text-xs tabular-nums text-muted-foreground" aria-live="polite">{value.length}/{REASON_MAX_LENGTH}</span>
      </div>
    </TextField>
  </div>
}
