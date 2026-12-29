import { Button } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { Section } from '@/components/common/Section'
import type { EyeSide, FrameType, LensCatalogItem } from '@/types/order'
import {
  LENS_LEVELS,
  lensNotAvailable,
  levelOptions,
  resolveLens,
  supportsCorridor,
  type EyeInput,
  type LensLevel,
  type RxField,
} from '../constants/rxOrderRules'
import { EYE_FIELDS, FRAME_KEYS, photochromic, referenceMessage } from '../utils/referenceOrder'
import { SelectField, TextInput } from './RxFormFields'
import { FRAME_FIELDS, lensPriceMissing, type ItemState } from './rxOrderFormState'

const RX: readonly RxField[] = ['sph', 'cyl', 'axis', 'addPower', 'pdFar', 'pdNear', 'decentration', 'base', 'dia', 'quantity']
/**
 * Prism and the four base columns of the reference form (numbers). The backend stores one prism value and one base direction
 * per eye: rxOrderFormState sends the Prism value with the first base column that has a number (B.I, B.O, B.U, B.D).
 */
const PRISM: readonly RxField[] = ['prism', 'prismBaseIn', 'prismBaseOut', 'prismBaseUp', 'prismBaseDown']
const SIDES: readonly EyeSide[] = ['R', 'L']
interface Props {
  item: ItemState
  lenses: LensCatalogItem[]
  errors: Record<string, string>
  warnings: Record<string, string>
  showErrors: boolean
  onChange: (item: ItemState) => void
  /** Which step of the order wizard: lens choice + R/L values, or frame and fitting. */
  part: 'lens' | 'fitting'
}
/** Green progress ring with "count/total" inside: how many lens configuration levels are decided. */
function ConfigRing({ count, total, label }: { count: number; total: number; label: string }) {
  const radius = 19,
    length = 2 * Math.PI * radius
  return (
    <span className="config-ring" role="img" aria-label={label} data-complete={count === total || undefined}>
      <svg viewBox="0 0 48 48" aria-hidden="true">
        <circle cx="24" cy="24" r={radius} className="config-ring__track" />
        <circle
          cx="24"
          cy="24"
          r={radius}
          className="config-ring__value"
          strokeDasharray={length}
          strokeDashoffset={length * (1 - count / total)}
        />
      </svg>
      <span className="config-ring__text" aria-hidden="true">
        {count}/{total}
      </span>
    </span>
  )
}
/** The one lens pair of an order (user 16/11: one pair per order). */
export function LensItemCard({ item, lenses, errors, warnings, showErrors, onChange, part }: Props) {
  const { t, i18n } = useTranslation('orders')
  const { choice, lens } = resolveLens(lenses, item.choice)
  const error = (key: string) => referenceMessage(errors[key], i18n.language)
  const choose = (level: LensLevel, value: string) => {
    const next = { ...choice, [level]: value ? (value === '__none__' ? '' : value) : undefined }
    const resolved = resolveLens(lenses, next)
    const nextLens = resolved.lens
    const nextType = resolved.choice.lensTypeName ?? ''
    onChange({
      ...item,
      choice: resolved.choice,
      corridor: /đa tròng|progressive|freeform/i.test(nextType) ? item.corridor : '',
      ...(photochromic(nextLens ?? { polarxName: resolved.choice.polarxName ?? null })
        ? { tintType: '', tintDensity: '', tintColor: '' }
        : {}),
    })
  }
  const setEye = (side: EyeSide, field: keyof EyeInput, value: string) => {
    if (field === 'quantity' && value !== '' && !/^[01]$/.test(value)) return
    onChange({ ...item, eyes: { ...item.eyes, [side]: { ...item.eyes[side], [field]: value } } })
  }
  const firstOpen = LENS_LEVELS.findIndex(level => choice[level] === undefined)
  const chosen = LENS_LEVELS.filter(level => choice[level] !== undefined).length
  const config = (level: LensLevel) => {
    const step = LENS_LEVELS.indexOf(level)
    const options = levelOptions(lenses, choice, level)
    const disabled = firstOpen >= 0 && step > firstOpen
    const automatic = options.length === 1 && choice[level] !== undefined
    const missing = LENS_LEVELS.find(key => choice[key] === undefined)
    return (
      <div key={level} className="min-w-0">
        <SelectField
          label={`${step + 1}. ${t(`form.lens.${level}`)}`}
          labelNote={level === 'polarxName' ? t('form.lens.polarxNote') : undefined}
          value={choice[level] === '' ? '__none__' : (choice[level] ?? '')}
          isRequired={!automatic}
          isDisabled={disabled || !options.length}
          allowClear
          clearLabel={t('reference.clearField', { field: t(`form.lens.${level}`) })}
          placeholder={disabled && missing ? t('reference.chooseFirst', { field: t(`form.lens.${missing}`) }) : t('form.lens.choose')}
          options={options.map(value => ({
            id: value || '__none__',
            label: value || (level === 'coatingName' ? t('reference.fixedCoating') : t('reference.notApplicable')),
          }))}
          error={showErrors && level === 'lensTypeName' ? error('lens_type') : undefined}
          onChange={value => choose(level, value)}
        />
        <p className="rx-field-hint mt-1 text-xs text-muted">
          {disabled && missing
            ? t('reference.chooseFirst', { field: t(`form.lens.${missing}`) })
            : automatic
              ? t('reference.automatic')
              : t('reference.configHint')}
        </p>
      </div>
    )
  }
  /** R/L values as a table: one row per eye, one column per value; flat inputs inside the grid (.power-table__input),
   * the column name is each input's accessible name together with the eye. Errors and warnings show under the input. */
  const eyeTable = (fields: readonly RxField[], label: string) => (
    <div className="overflow-x-auto" role="region" aria-label={label} tabIndex={0}>
      <table className="power-table rx-eye-table">
        <thead>
          <tr>
            <th scope="col">{t('form.eye.side')}</th>
            {fields.map(field => (
              <th key={field} scope="col">
                {t(`form.eye.${field}`)}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {SIDES.map(side => (
            <tr key={side}>
              <th scope="row" aria-label={side === 'R' ? t('reference.eyeR') : t('reference.eyeL')}>
                {side}
              </th>
              {fields.map(field => {
                const key = `${side.toLowerCase()}_${EYE_FIELDS[field as keyof typeof EYE_FIELDS]}`
                return (
                  <td key={field} className="power-table__input">
                    <TextInput
                      hideLabel
                      label={`${side} ${t(`form.eye.${field}`)}`}
                      value={item.eyes[side][field]}
                      inputMode={
                        ['sph', 'cyl', 'addPower', 'prism'].includes(field)
                          ? 'text'
                          : field === 'quantity' || field === 'axis'
                            ? 'numeric'
                            : 'decimal'
                      }
                      forceError={showErrors}
                      maxLength={
                        field === 'quantity'
                          ? 1
                          : field === 'prism'
                            ? 50
                            : field === 'sph' || field === 'cyl' || field === 'addPower'
                              ? 6
                              : 8
                      }
                      isDisabled={field !== 'quantity' && item.eyes[side].quantity === '0'}
                      placeholder={['sph', 'cyl', 'addPower'].includes(field) ? '0 / +2.00' : undefined}
                      error={error(key)}
                      onChange={value => setEye(side, field, value)}
                    />
                    {warnings[key] && !errors[key] && (
                      <p className="px-2 pb-1 text-xs text-warning">{referenceMessage(warnings[key], i18n.language)}</p>
                    )}
                  </td>
                )
              })}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
  const prefix = `rx-${item.key}`
  const frameTypes: FrameType[] = ['FULL_RIM', 'NYLON', 'DRILLED', 'SPORT']
  return (
    <div className="grid min-w-0 gap-6">
      {part === 'lens' ? (
        <>
          <Section
            id={`${prefix}-design`}
            className="scroll-mt-36"
            title={
              <span className="flex items-center gap-3">
                <ConfigRing
                  count={chosen}
                  total={LENS_LEVELS.length}
                  label={t('reference.configRing', { count: chosen, total: LENS_LEVELS.length })}
                />
                {t('reference.design')}
              </span>
            }
            actions={
              <Button size="sm" variant="outline" onPress={() => onChange({ ...item, choice: {}, corridor: '' })}>
                {t('reference.resetConfig')}
              </Button>
            }
          >
            <p className="mb-4 text-sm text-muted">{t('reference.configProgress')}</p>
            <div className="grid gap-5 md:grid-cols-3">{(['lensTypeName', 'designName', 'visualPriorityName'] as const).map(config)}</div>
            <div className="mt-5 max-w-md">
              <TextInput
                label={t('form.lens.corridor')}
                value={item.corridor}
                inputMode="numeric"
                maxLength={3}
                forceError={showErrors}
                error={error('corridor')}
                isDisabled={!supportsCorridor(lens) && !/đa tròng|progressive|freeform/i.test(choice.lensTypeName ?? '')}
                placeholder={t('form.lens.corridorHint')}
                description={t('reference.hints.corridorHelp')}
                onChange={value => onChange({ ...item, corridor: value.replace(/\D/g, '') })}
              />
            </div>
          </Section>
          <Section id={`${prefix}-material`} className="scroll-mt-36" title={t('reference.material')}>
            <div className="grid gap-5 md:grid-cols-3">
              {(['refractiveIndex', 'materialName', 'coatingName', 'polarxName', 'colorName'] as const).map(config)}
            </div>
            {/* GBR-SA-01: tròng giữ nguyên lựa chọn kèm câu báo; trang chặn gửi đơn. */}
            {lensNotAvailable(lens) ? (
              <p className="mt-4 text-sm text-danger" role="alert">
                {t('form.lens.notAvailable')}
              </p>
            ) : (
              // MSG-CM-21: tròng thiếu loại giá mà số lượng R / L đang cần (giá cặp, hoặc giá chiếc khi R, L lệch nhau).
              lensPriceMissing(lens, { R: item.eyes.R.quantity, L: item.eyes.L.quantity }) && (
                <p className="mt-4 text-sm text-danger" role="alert">
                  {t('form.lens.priceMissing')}
                </p>
              )
            )}
          </Section>
          <Section id={`${prefix}-rx`} className="scroll-mt-36" title={t('reference.rx')}>
            <p className="mb-4 text-sm text-muted">{t('form.eye.hint')}</p>
            {eyeTable(RX, t('form.eye.title'))}
            <h3 className="mb-3 mt-6">{t('form.eye.prismTitle')}</h3>
            {eyeTable(PRISM, t('form.eye.prismTitle'))}
          </Section>
        </>
      ) : (
        <>
          <Section id={`${prefix}-frame`} className="scroll-mt-36" title={t('reference.fitting')}>
            <div className="mb-6 grid gap-5 sm:grid-cols-2 lg:grid-cols-5">
              <SelectField
                label={t('form.frame.frameType')}
                value={item.frameType}
                allowClear
                clearLabel={t('reference.clearField', { field: t('form.frame.frameType') })}
                placeholder={t('reference.selectFrameType')}
                options={frameTypes.map(id => ({ id, label: t(`form.frameTypes.${id}`) }))}
                onChange={value => onChange({ ...item, frameType: value as FrameType | '' })}
              />
              <SelectField
                label={t('form.frame.lensShape')}
                value={item.lensShape}
                allowClear
                clearLabel={t('reference.clearField', { field: t('form.frame.lensShape') })}
                placeholder={t('reference.selectLensShape')}
                options={['ROUND', 'OVAL', 'SQUARE', 'POLYGON', 'CAT_EYE'].map(id => ({ id, label: t(`form.shapes.${id}`) }))}
                onChange={value => onChange({ ...item, lensShape: value })}
              />
              {(['pantoscopicTilt', 'zTilt', 'bvd'] as const).map(field => (
                <TextInput
                  key={field}
                  label={t(`form.frame.${field}`)}
                  value={item.frame[field]}
                  forceError={showErrors}
                  error={error(FRAME_KEYS[field])}
                  inputMode={field === 'bvd' ? 'decimal' : 'text'}
                  placeholder={field === 'bvd' ? t('reference.hints.bvd') : t('reference.hints.tilt')}
                  onChange={value => onChange({ ...item, frame: { ...item.frame, [field]: value } })}
                />
              ))}
            </div>
            {/* Frame measurements: one table row of flat inputs, same look as the R/L tables (column name = accessible name). */}
            <div
              className="overflow-x-auto"
              role="region"
              aria-label={t('form.frame.title', { defaultValue: t('reference.fitting') })}
              tabIndex={0}
            >
              <table className="power-table rx-eye-table">
                <thead>
                  <tr>
                    {FRAME_FIELDS.slice(0, 6).map(field => (
                      <th key={field} scope="col">
                        {t(`form.frame.${field}`)}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  <tr>
                    {FRAME_FIELDS.slice(0, 6).map(field => (
                      <td key={field} className="power-table__input">
                        <TextInput
                          hideLabel
                          label={t(`form.frame.${field}`)}
                          value={item.frame[field]}
                          inputMode="decimal"
                          forceError={showErrors}
                          error={error(FRAME_KEYS[field])}
                          isDisabled={
                            (field === 'fhR' && item.eyes.R.quantity === '0') || (field === 'fhL' && item.eyes.L.quantity === '0')
                          }
                          onChange={value => onChange({ ...item, frame: { ...item.frame, [field]: value } })}
                        />
                      </td>
                    ))}
                  </tr>
                </tbody>
              </table>
            </div>
          </Section>
        </>
      )}
    </div>
  )
}
