import type { LensCatalogItem } from '@/types/order'

/** Lens configuration cascade. Validation is shared with utils/zenoptic/orderValidation.mjs. */

export type RxField = 'sph' | 'cyl' | 'axis' | 'addPower' | 'pdFar' | 'pdNear' | 'decentration' | 'base' | 'dia' | 'prism' | 'quantity' | 'prismBaseIn' | 'prismBaseOut' | 'prismBaseUp' | 'prismBaseDown'
/** Eye values as typed (strings), so "-2.25" vs "-2.2" can be told apart (GBR-CM-13). */
export type EyeInput = Record<RxField, string> & { prismBase: string }
export const emptyEye = (): EyeInput => ({ sph: '', cyl: '', axis: '', addPower: '', pdFar: '', pdNear: '', decentration: '', base: '', dia: '', prism: '', prismBase: '', prismBaseIn: '', prismBaseOut: '', prismBaseUp: '', prismBaseDown: '', quantity: '1' })

// ---- Lens cascade (GBR-CM-14): each level only shows values valid for the previous choices ----------------------

export type LensLevel = 'materialName' | 'refractiveIndex' | 'lensTypeName' | 'designName' | 'visualPriorityName' | 'coatingName' | 'polarxName' | 'colorName'
export const LENS_LEVELS: readonly LensLevel[] = ['lensTypeName', 'designName', 'visualPriorityName', 'refractiveIndex', 'materialName', 'coatingName', 'polarxName', 'colorName']
/** Option value of a level; "" stands for "none" (e.g. no photochromic feature). */
export type LensChoice = Partial<Record<LensLevel, string>>
const valueOf = (lens: LensCatalogItem, level: LensLevel) => level === 'refractiveIndex' ? lens.refractiveIndexLabel ?? String(lens.refractiveIndex) : lens[level] == null ? '' : String(lens[level])

/** Lenses that match the choices of every level before `upTo` (all levels when omitted). */
export function matchingLenses(lenses: LensCatalogItem[], choice: LensChoice, upTo = LENS_LEVELS.length): LensCatalogItem[] {
  return lenses.filter(lens => LENS_LEVELS.slice(0, upTo).every(level => choice[level] === undefined || valueOf(lens, level) === choice[level]))
}

/** Options of a level given the earlier choices. A level whose only option is "none" is skipped by the form. */
export function levelOptions(lenses: LensCatalogItem[], choice: LensChoice, level: LensLevel): string[] {
  const index = LENS_LEVELS.indexOf(level)
  return [...new Set(matchingLenses(lenses, choice, index).map(lens => valueOf(lens, level)))]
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
    if (Object.hasOwn(input, level) && wanted === undefined) { choice[level] = undefined; break }
    if (wanted !== undefined && options.includes(wanted)) choice[level] = wanted
    else if (options.length === 1) choice[level] = options[0]
    else break
  }
  const decided = LENS_LEVELS.every(level => choice[level] !== undefined)
  const found = decided ? matchingLenses(lenses, choice) : []
  return { choice, lens: found.length === 1 ? found[0] : undefined }
}

/**
 * GBR-SA-01: a finished lens without a blank in the current conversion table stays on the form as "This item is not
 * available" and cannot be submitted. Same rule as the server check at submission (NO_BLANK of GET /lens-products).
 */
export const lensNotAvailable = (lens: Pick<LensCatalogItem, 'notAvailable'> | undefined) => !!lens?.notAvailable
/** True when the lens of any line is not available: the submission is blocked until another lens is chosen. */
export const anyLensNotAvailable = (lenses: LensCatalogItem[], items: readonly { choice: LensChoice }[]) =>
  items.some(item => lensNotAvailable(resolveLens(lenses, item.choice).lens))

/** Choice that selects exactly this lens (opening a draft). */
export const choiceOf = (lens: LensCatalogItem): LensChoice => Object.fromEntries(LENS_LEVELS.map(level => [level, valueOf(lens, level)]))

/** Only progressive families have a corridor, including Vietnamese catalog names. */
export const supportsCorridor = (lens: LensCatalogItem | undefined) => !!lens && /progressive|đa tròng/i.test(lens.lensTypeName)
