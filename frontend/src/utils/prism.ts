/**
 * Prism of one eye (order_eye, DB V11 + V12): the total prism and its four base components B.I / B.O / B.U / B.D, several
 * of which may be set on one eye. Shared by the Lab, QC and report screens; labels are the optical abbreviations, the same
 * in every language.
 */
export interface PrismValues {
  prism?: number | null
  prismBaseIn?: number | null
  prismBaseOut?: number | null
  prismBaseUp?: number | null
  prismBaseDown?: number | null
}

export const PRISM_BASE_LABELS = { prismBaseIn: 'B.I', prismBaseOut: 'B.O', prismBaseUp: 'B.U', prismBaseDown: 'B.D' } as const
export type PrismBaseKey = keyof typeof PRISM_BASE_LABELS

/** Base components that carry a value, in B.I, B.O, B.U, B.D order. */
export function prismBases(eye: PrismValues): { key: PrismBaseKey; label: string; value: number }[] {
  return (Object.keys(PRISM_BASE_LABELS) as PrismBaseKey[])
    .filter(key => typeof eye[key] === 'number' && (eye[key] as number) > 0)
    .map(key => ({ key, label: PRISM_BASE_LABELS[key], value: eye[key] as number }))
}

export const hasPrism = (eye: PrismValues) => prismBases(eye).length > 0 || (typeof eye.prism === 'number' && eye.prism > 0)

/** "B.I 1.00 · B.U 0.50"; the total when no base is given; "-" without prism. */
export function formatPrism(eye: PrismValues): string {
  const bases = prismBases(eye)
  if (bases.length) return bases.map(base => `${base.label} ${base.value.toFixed(2)}`).join(' · ')
  return typeof eye.prism === 'number' && eye.prism > 0 ? eye.prism.toFixed(2) : '-'
}
