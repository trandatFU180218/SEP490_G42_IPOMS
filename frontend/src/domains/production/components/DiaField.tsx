import { Button, FieldError, Input, Label, ListBox, Select, TextField } from '@heroui/react'
import { Lightbulb } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { ProductionSetupItemDraft, ProductionSetupItemResponse } from '@/types/production'
import { DIA_OPTIONS, DIA_SPECIAL_ENABLED, DIA_SPECIAL_MIN, suggestDia } from '../constants/labLeaderPolicy'
import { ReasonField } from './ReasonField'

const SPECIAL = 'special'
const NOT_SET = '__none'

type DiaDraft = Pick<ProductionSetupItemDraft, 'dia' | 'diaSpecial' | 'diaReason'>

interface DiaFieldProps {
  id: string
  item: ProductionSetupItemResponse
  value: DiaDraft
  onChange: (patch: Partial<DiaDraft>) => void
  diaMax: number
  errors: { dia?: string; diaReason?: string }
  disabled?: boolean
}

/** B5: standard diameters plus a "Special" integer between DIA_SPECIAL_MIN and DIA_MAX that needs a reason. */
// PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B5: DIA_OPTIONS, DIA_SPECIAL_*, DIA_MAX, suggestDia)
export function DiaField({ id, item, value, onChange, diaMax, errors, disabled }: DiaFieldProps) {
  const { t } = useTranslation('production')
  const options = DIA_OPTIONS.filter(option => option <= diaMax)
  const suggestion = suggestDia(item)
  const selected = value.diaSpecial ? SPECIAL : value.dia !== null && options.includes(value.dia) ? String(value.dia) : NOT_SET
  const select = (key: string) => {
    if (key === SPECIAL) onChange({ diaSpecial: true, dia: null })
    else onChange({ diaSpecial: false, diaReason: '', dia: key === NOT_SET ? null : Number(key) })
  }
  const showSuggestion = suggestion && suggestion.value <= diaMax && (value.diaSpecial || value.dia !== suggestion.value)

  return <div className="grid gap-4">
    <Select id={id} className="w-full" isDisabled={disabled} isInvalid={!value.diaSpecial && !!errors.dia}
      value={selected} onChange={next => select(String(next ?? NOT_SET))}>
      <Label>{t('dia.label')}</Label>
      <Select.Trigger className="min-h-10 tabular-nums"><Select.Value /><Select.Indicator /></Select.Trigger>
      <Select.Popover><ListBox aria-label={t('dia.label')}>
        <ListBox.Item id={NOT_SET} textValue={t('dia.notSet')}><Label>{t('dia.notSet')}</Label><ListBox.ItemIndicator /></ListBox.Item>
        {options.map(option => <ListBox.Item key={option} id={String(option)} textValue={`${option} mm`}><Label className="tabular-nums">{option} mm</Label><ListBox.ItemIndicator /></ListBox.Item>)}
        {DIA_SPECIAL_ENABLED && <ListBox.Item id={SPECIAL} textValue={t('dia.special')}><Label>{t('dia.special')}</Label><ListBox.ItemIndicator /></ListBox.Item>}
      </ListBox></Select.Popover>
    </Select>
    {showSuggestion && <div className="flex flex-wrap items-center gap-2 text-sm text-muted-foreground">
      <Lightbulb className="size-4 text-highlight" aria-hidden="true" />
      <span>{t('dia.suggestion', { value: suggestion.value, reason: t(`dia.suggestionReason.${suggestion.reason}`) })}</span>
      <Button size="sm" variant="ghost" isDisabled={disabled} onPress={() => onChange({ diaSpecial: false, diaReason: '', dia: suggestion.value })}>{t('dia.apply')}</Button>
    </div>}
    {value.diaSpecial && <>
      <TextField className="w-full gap-2" isInvalid={!!errors.dia} isDisabled={disabled} validationBehavior="aria">
        <Label htmlFor={`${id}-special`} className="text-sm font-medium">{t('dia.specialValue', { min: DIA_SPECIAL_MIN, max: diaMax })}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
        <Input id={`${id}-special`} type="number" inputMode="numeric" min={DIA_SPECIAL_MIN} max={diaMax} step={1} className="tabular-nums" aria-required="true"
          value={value.dia ?? ''} onChange={event => onChange({ dia: event.target.value === '' ? null : Number(event.target.value) })} />
        {errors.dia && <FieldError>{t(errors.dia, { min: DIA_SPECIAL_MIN, max: diaMax })}</FieldError>}
      </TextField>
      <ReasonField id={`${id}-reason`} label={t('dia.specialReason')} value={value.diaReason} onChange={diaReason => onChange({ diaReason })}
        error={errors.diaReason} disabled={disabled} />
    </>}
  </div>
}
