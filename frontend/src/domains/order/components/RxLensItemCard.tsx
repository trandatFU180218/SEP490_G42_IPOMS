import { Alert, Button } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { Section } from '@/components/common/Section'
import type { EyeSide, FrameType, LensCatalogItem, TechnicalLimitResponse } from '@/types/order'
import { formatCurrency } from '@/utils/format'
import {
  allowsTint, LENS_LEVELS, levelOptions, overLimit, resolveLens, validateEye, type EyeInput, type LensLevel, type RxField,
} from '../constants/rxOrderRules'
import { SelectField, TextInput } from './RxFormFields'
import { FRAME_FIELDS, type ItemState } from './rxOrderFormState'

const EYE_COLUMNS: readonly RxField[] = ['sph', 'cyl', 'axis', 'addPower', 'pdFar', 'pdNear', 'decentration', 'base', 'dia', 'prism']
const SIDES: readonly EyeSide[] = ['R', 'L']
const PRISM_BASES = ['IN', 'OUT', 'UP', 'DOWN'] as const
/** Errors shown only after a submit attempt; format errors show as soon as a value is typed. */
const LATE_ERRORS = ['required', 'axisRequired', 'prismBase']

interface LensItemCardProps {
  index: number
  item: ItemState
  lenses: LensCatalogItem[]
  limit: TechnicalLimitResponse | undefined
  frameTypes: FrameType[]
  tintColors: string[]
  showErrors: boolean
  onChange: (item: ItemState) => void
  onRemove?: () => void
}

/** One pair of lenses (one order item): product, RX of both eyes, frame and fitting, tint (UC-DE-01 steps 3–6). */
export function LensItemCard({ index, item, lenses, limit, frameTypes, tintColors, showErrors, onChange, onRemove }: LensItemCardProps) {
  const { t } = useTranslation('orders')
  const { choice, lens } = resolveLens(lenses, item.choice)
  const choose = (level: LensLevel, value: string) => {
    // Changing a level clears the later ones; resolveLens refills those with a single option.
    const next = Object.fromEntries(LENS_LEVELS.slice(0, LENS_LEVELS.indexOf(level)).map(key => [key, choice[key]]).filter(([, v]) => v !== undefined))
    onChange({ ...item, choice: resolveLens(lenses, { ...next, [level]: value }).choice })
  }
  const setEye = (side: EyeSide, field: keyof EyeInput, value: string) => onChange({ ...item, eyes: { ...item.eyes, [side]: { ...item.eyes[side], [field]: value } } })
  const errors = { R: validateEye(item.eyes.R), L: validateEye(item.eyes.L) }
  const visibleError = (side: EyeSide, field: RxField | 'prismBase') => {
    const error = errors[side][field]
    if (!error) return null
    return showErrors || !LATE_ERRORS.includes(error) ? error : null
  }
  const messages = SIDES.flatMap(side => [...EYE_COLUMNS, 'quantity' as const, 'prismBase' as const].flatMap(field => {
    const error = visibleError(side, field)
    return error ? [t(`form.errors.${error}`, { field: `${side} ${t(`form.eye.${field}`)}` })] : []
  }))
  const over = lens ? SIDES.flatMap(side => { const sum = overLimit(item.eyes[side], limit); return sum == null ? [] : [{ side, sum }] }) : []
  const bothZero = Number(item.eyes.R.quantity || 0) === 0 && Number(item.eyes.L.quantity || 0) === 0
  const levels = LENS_LEVELS.map(level => ({ level, options: levelOptions(lenses, choice, level) }))
    // A level whose only option is "none" (e.g. no vision zone for single vision) is not asked.
    .filter(({ options }) => !(options.length === 1 && options[0] === ''))
  const firstOpen = levels.findIndex(({ level }) => choice[level] === undefined)

  return <Section title={t('form.item.title', { n: index + 1 })} divided
    actions={onRemove && <Button size="sm" variant="ghost" className="text-destructive" onPress={onRemove}>{t('form.item.remove')}</Button>}>
    <div className="grid gap-6">
      <fieldset className="grid gap-3">
        <legend className="mb-3 text-sm font-semibold">{t('form.lens.title')}</legend>
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {levels.map(({ level, options }, position) => <SelectField key={level} label={t(`form.lens.${level}`)} isRequired
            value={choice[level] ?? ''} placeholder={t('form.lens.choose')} isDisabled={firstOpen >= 0 && position > firstOpen}
            error={showErrors && choice[level] === undefined && position === firstOpen ? t('form.errors.required', { field: t(`form.lens.${level}`) }) : null}
            options={options.map(value => ({ id: value, label: value === '' ? t('form.lens.none') : value }))} onChange={value => choose(level, value)} />)}
        </div>
        {lens ? <p className="text-sm text-muted-foreground">
          <span className="font-medium text-foreground">{lens.nameDaisy}</span>{' · '}{lens.brand}{' · '}
          {t('form.lens.price', { pair: formatCurrency(lens.unitPricePair), single: formatCurrency(lens.unitPriceSingle) })}
        </p> : lenses.length > 0 && levels.every(({ options }) => options.length > 0) ? null
          : <p role="alert" className="text-sm text-destructive">{t('form.messages.notForSale')}</p>}
        {lens && !limit && <Alert status="warning"><Alert.Indicator /><Alert.Content><Alert.Description>
          {t('form.messages.noLimit', { type: lens.lensTypeName, index: lens.refractiveIndex })}</Alert.Description></Alert.Content></Alert>}
        {over.map(({ side, sum }) => <Alert key={side} status="warning"><Alert.Indicator /><Alert.Content><Alert.Description>
          {t('form.messages.overLimit', { eye: side, value: sum.toFixed(2), mcomp: limit?.mcomp, type: lens?.lensTypeName, index: lens?.refractiveIndex })}
        </Alert.Description></Alert.Content></Alert>)}
      </fieldset>

      <fieldset className="grid gap-3">
        <legend className="mb-3 text-sm font-semibold">{t('form.eye.title')}</legend>
        <div className="overflow-x-auto">
          <table className="w-full min-w-[920px] border-separate border-spacing-1 text-sm">
            <thead><tr className="text-xs text-muted-foreground">
              <th scope="col" className="w-10 text-left font-medium">{t('form.eye.side')}</th>
              {EYE_COLUMNS.map(field => <th key={field} scope="col" className="font-medium">{t(`form.eye.${field}`)}</th>)}
              <th scope="col" className="font-medium">{t('form.eye.prismBase')}</th>
              <th scope="col" className="font-medium">{t('form.eye.quantity')}</th>
            </tr></thead>
            <tbody>{SIDES.map(side => <tr key={side} data-over={over.some(entry => entry.side === side) || undefined}>
              <th scope="row" className="text-left font-semibold">{side}</th>
              {EYE_COLUMNS.map(field => <td key={field}><TextInput hideLabel label={`${side} ${t(`form.eye.${field}`)}`} value={item.eyes[side][field]}
                inputMode="decimal" maxLength={7} error={visibleError(side, field) ? ' ' : null} onChange={value => setEye(side, field, value)} /></td>)}
              <td className="min-w-24"><SelectField hideLabel label={`${side} ${t('form.eye.prismBase')}`} value={item.eyes[side].prismBase} placeholder="—"
                error={visibleError(side, 'prismBase') ? ' ' : null} options={PRISM_BASES.map(id => ({ id, label: t(`form.prismBase.${id}`) }))}
                onChange={value => setEye(side, 'prismBase', value)} /></td>
              <td className="w-16"><TextInput hideLabel label={`${side} ${t('form.eye.quantity')}`} value={item.eyes[side].quantity} inputMode="numeric"
                maxLength={2} error={visibleError(side, 'quantity') ? ' ' : null} onChange={value => setEye(side, 'quantity', value)} /></td>
            </tr>)}</tbody>
          </table>
        </div>
        <p className="text-xs text-muted-foreground">{t('form.eye.hint')}</p>
        {(messages.length > 0 || (showErrors && bothZero)) && <ul role="alert" className="grid gap-1 text-sm text-destructive">
          {messages.map(message => <li key={message}>{message}</li>)}
          {showErrors && bothZero && <li>{t('form.errors.bothZero')}</li>}
        </ul>}
      </fieldset>

      <fieldset className="grid gap-3">
        <legend className="mb-3 text-sm font-semibold">{t('form.frame.title')}</legend>
        <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-5">
          <SelectField className="col-span-2 sm:col-span-1" label={t('form.frame.frameType')} value={item.frameType} placeholder={t('form.lens.choose')}
            options={frameTypes.map(id => ({ id, label: t(`form.frameTypes.${id}`) }))} onChange={value => onChange({ ...item, frameType: value as FrameType | '' })} />
          {FRAME_FIELDS.map(field => <TextInput key={field} label={t(`form.frame.${field}`)} value={item.frame[field]} inputMode="decimal" maxLength={6}
            error={item.frame[field] && !/^\d+(\.\d{1,2})?$/.test(item.frame[field]) ? t('form.errors.format', { field: t(`form.frame.${field}`) }) : null}
            onChange={value => onChange({ ...item, frame: { ...item.frame, [field]: value } })} />)}
        </div>
      </fieldset>

      <fieldset className="grid gap-3">
        <legend className="mb-3 text-sm font-semibold">{t('form.tint.title')}</legend>
        {lens && !allowsTint(lens) ? <p className="text-sm text-muted-foreground">{t('form.tint.notAvailable', { feature: lens.polarxName })}</p>
          : <div className="grid grid-cols-2 gap-4 sm:max-w-md">
            <SelectField label={t('form.tint.color')} value={item.tintColor} placeholder={t('form.tint.none')}
              options={[{ id: '', label: t('form.tint.none') }, ...tintColors.map(color => ({ id: color, label: t(`form.tintColors.${color}`, { defaultValue: color }) }))]}
              onChange={value => onChange({ ...item, tintColor: value, tintDensity: value ? item.tintDensity : '' })} />
            <TextInput label={t('form.tint.density')} value={item.tintDensity} inputMode="numeric" maxLength={3} isDisabled={!item.tintColor}
              error={item.tintDensity && !(/^\d{1,3}$/.test(item.tintDensity) && Number(item.tintDensity) <= 100) ? t('form.errors.percent') : null}
              onChange={value => onChange({ ...item, tintDensity: value })} />
          </div>}
      </fieldset>
    </div>
  </Section>
}
