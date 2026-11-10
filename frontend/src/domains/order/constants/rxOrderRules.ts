import type { EyeSide, LensCatalogItem, TechnicalLimitResponse } from '@/types/order'

/**
 * Rules of the RX order form (UC-DE-01, UC-DE-13). The server re-validates everything on submit (GBR-CM-03);
 * these give the same answer while typing.
 */

/** Text limits from SaveRxOrderRequest / GBR-CM-24. */
export const ORDER_TEXT_MAX = { customerName: 100, storeStaffName: 60, note: 500 } as const
/** Code of the mandatory over-spec service (GBR-CM-02). */
export const OVER_SPEC_SERVICE_CODE = '015027'
/** Lab note added automatically when an eye is over the technical limit (UC-DE-01 flow 5.1). */
export const OVER_SPEC_NOTE = 'Quá giới hạn sản xuất, đề nghị xưởng xem xét để phản hồi'
/** PENDING: photo count / size are not decided; same proposal as the defect photos (≤ 5 × 5 MB). */
export const PHOTO_LIMIT = { count: 5, bytes: 5 * 1024 * 1024 } as const

export type RxField = 'sph' | 'cyl' | 'axis' | 'addPower' | 'pdFar' | 'pdNear' | 'decentration' | 'base' | 'dia' | 'prism' | 'quantity'
/** Eye values as typed (strings), so "-2.25" vs "-2.2" can be told apart (GBR-CM-13). */
export type EyeInput = Record<RxField, string> & { prismBase: string }
/** i18n keys under orders:form.errors. */
export type RxError = 'required' | 'format' | 'step' | 'axisRange' | 'axisRequired' | 'addSign' | 'positive' | 'prismBase' | 'integer'

export const emptyEye = (): EyeInput => ({ sph: '', cyl: '', axis: '', addPower: '', pdFar: '', pdNear: '', decentration: '', base: '', dia: '', prism: '', prismBase: '', quantity: '1' })

const isZero = (text: string) => /^[+-]?0(\.0{1,2})?$/.test(text)
const QUARTER = (value: number) => Math.abs(Math.round(value * 100) % 25) === 0

/** GBR-CM-13 for SPH / CYL: 0 (or 0.00) without sign; otherwise sign + 2 decimals in 0.25 D steps. */
function power(text: string): RxError | null {
  if (!text || isZero(text)) return null
  if (!/^[+-]\d{1,2}\.\d{2}$/.test(text)) return 'format'
  return QUARTER(Number(text)) ? null : 'step'
}

/** ADD: 0 or positive with "+", 2 decimals, 0.25 D steps. */
function addPower(text: string): RxError | null {
  if (!text || isZero(text)) return null
  if (text.startsWith('-')) return 'addSign'
  if (!/^\+\d\.\d{2}$/.test(text)) return 'format'
  return QUARTER(Number(text)) ? null : 'step'
}

function positiveNumber(text: string, integer = false): RxError | null {
  if (!text) return null
  if (integer ? !/^\d+$/.test(text) : !/^\d+(\.\d{1,2})?$/.test(text)) return integer ? 'integer' : 'format'
  return Number(text) > 0 ? null : 'positive'
}

/** Field errors of one eye. An eye with quantity 0 is not ordered and not checked. */
export function validateEye(eye: EyeInput): Partial<Record<RxField | 'prismBase', RxError>> {
  const errors: Partial<Record<RxField | 'prismBase', RxError>> = {}
  const quantity = eye.quantity.trim()
  if (!/^\d+$/.test(quantity)) errors.quantity = 'integer'
  if (Number(quantity) === 0) return errors
  if (!eye.sph.trim()) errors.sph = 'required'
  const set = (field: RxField, error: RxError | null) => { if (error) errors[field] = error }
  set('sph', errors.sph ? null : power(eye.sph.trim()))
  set('cyl', power(eye.cyl.trim()))
  set('addPower', addPower(eye.addPower.trim()))
  const cyl = Number(eye.cyl || 0)
  const axis = eye.axis.trim()
  if (axis) {
    if (!/^\d{1,3}$/.test(axis)) errors.axis = 'integer'
    else if (Number(axis) > 180) errors.axis = 'axisRange'
  } else if (cyl !== 0 && !errors.cyl) errors.axis = 'axisRequired'
  for (const field of ['pdFar', 'pdNear', 'base', 'dia', 'prism'] as const) set(field, positiveNumber(eye[field].trim()))
  if (eye.decentration.trim() && !/^[+-]?\d+(\.\d{1,2})?$/.test(eye.decentration.trim())) errors.decentration = 'format'
  if (eye.prism.trim() && !errors.prism && !eye.prismBase) errors.prismBase = 'prismBase'
  return errors
}

/** MSG-CM-38: at least one eye with a quantity above 0. */
export const hasOrderedEye = (eyes: Record<EyeSide, EyeInput>) => Number(eyes.R.quantity || 0) > 0 || Number(eyes.L.quantity || 0) > 0

export const limitFor = (lens: LensCatalogItem | undefined, limits: TechnicalLimitResponse[] | undefined) =>
  lens ? limits?.find(limit => limit.lensTypeName === lens.lensTypeName && limit.refractiveIndex === lens.refractiveIndex) : undefined

/**
 * GBR-CM-02: an eye is over the limit when SPH or CYL is outside the range of lens type × index, or |SPH| + |CYL| > M_comp.
 * Returns the sum for MSG-CM-06, or null when the eye is within the limit (or not checkable yet).
 */
export function overLimit(eye: EyeInput, limit: TechnicalLimitResponse | undefined): number | null {
  if (!limit || Number(eye.quantity || 0) === 0 || power(eye.sph.trim()) || power(eye.cyl.trim()) || !eye.sph.trim()) return null
  const sph = Number(eye.sph), cyl = Number(eye.cyl || 0)
  const sum = Math.abs(sph) + Math.abs(cyl)
  const outside = sph < limit.sphMin || sph > limit.sphMax || cyl < limit.cylMin || cyl > limit.cylMax || sum > limit.mcomp
  return outside ? sum : null
}

/**
 * Retail price of one item (GBR-CM-15). [Nhóm] Pairs use the pair price, a left-over single lens the single price:
 * R 1 + L 1 = 1 pair; R 2 + L 1 = 1 pair + 1 single. PENDING: confirm with the business.
 */
export function itemPrice(lens: LensCatalogItem | undefined, quantityR: number, quantityL: number): number {
  if (!lens) return 0
  const pairs = Math.min(quantityR, quantityL)
  return pairs * lens.unitPricePair + (Math.max(quantityR, quantityL) - pairs) * lens.unitPriceSingle
}

/** Photochromic / Polar X lenses hide the tint (GBR-CM-14). */
export const allowsTint = (lens: LensCatalogItem | undefined) => !lens?.polarxName

// ---- Lens cascade (GBR-CM-14): each level only shows values valid for the previous choices ----------------------

export type LensLevel = 'materialName' | 'refractiveIndex' | 'lensTypeName' | 'designName' | 'visualPriorityName' | 'coatingName' | 'polarxName' | 'colorName'
export const LENS_LEVELS: readonly LensLevel[] = ['materialName', 'refractiveIndex', 'lensTypeName', 'designName', 'visualPriorityName', 'coatingName', 'polarxName', 'colorName']
/** Option value of a level; "" stands for "none" (e.g. no photochromic feature). */
export type LensChoice = Partial<Record<LensLevel, string>>
const valueOf = (lens: LensCatalogItem, level: LensLevel) => lens[level] == null ? '' : String(lens[level])

/** Lenses that match the choices of every level before `upTo` (all levels when omitted). */
export function matchingLenses(lenses: LensCatalogItem[], choice: LensChoice, upTo = LENS_LEVELS.length): LensCatalogItem[] {
  return lenses.filter(lens => LENS_LEVELS.slice(0, upTo).every(level => choice[level] === undefined || valueOf(lens, level) === choice[level]))
}

/** Options of a level given the earlier choices. A level whose only option is "none" is skipped by the form. */
export function levelOptions(lenses: LensCatalogItem[], choice: LensChoice, level: LensLevel): string[] {
  const index = LENS_LEVELS.indexOf(level)
  return [...new Set(matchingLenses(lenses, choice, index).map(lens => valueOf(lens, level)))]
    .sort((a, b) => level === 'refractiveIndex' ? Number(a) - Number(b) : a.localeCompare(b))
}

/**
 * Drops choices that are no longer valid after an earlier level changed, and fills levels that have a single option.
 * Returns the cleaned choice and the lens once every level is decided.
 */
export function resolveLens(lenses: LensCatalogItem[], input: LensChoice): { choice: LensChoice; lens: LensCatalogItem | undefined } {
  const choice: LensChoice = {}
  for (const level of LENS_LEVELS) {
    const options = levelOptions(lenses, choice, level)
    const wanted = input[level]
    if (wanted !== undefined && options.includes(wanted)) choice[level] = wanted
    else if (options.length === 1) choice[level] = options[0]
    else break
  }
  const decided = LENS_LEVELS.every(level => choice[level] !== undefined)
  const found = decided ? matchingLenses(lenses, choice) : []
  return { choice, lens: found.length === 1 ? found[0] : undefined }
}

/** Choice that selects exactly this lens (opening a draft). */
export const choiceOf = (lens: LensCatalogItem): LensChoice => Object.fromEntries(LENS_LEVELS.map(level => [level, valueOf(lens, level)]))
