import type { EyeSide, ProductionSetupItemResponse } from '@/types/production'

export interface OverLimitEye {
  eye: EyeSide
  /** │SPH│ + │CYL│ in dioptres. */
  value: number
  limit: number
}

/**
 * GBR-LL-01 / GBR-LL-06: eyes whose │SPH│ + │CYL│ exceeds the machine limit of the lens type × index.
 * Only a warning for technical review (MSG-LL-01); it does not block Release.
 */
export function overLimitEyes(item: ProductionSetupItemResponse): OverLimitEye[] {
  const limit = item.technicalLimit
  if (limit === null || limit === undefined) return []
  return item.eyes
    .map(eye => ({ eye: eye.eye, value: Math.abs(eye.sph ?? 0) + Math.abs(eye.cyl ?? 0), limit }))
    .filter(eye => eye.value > limit)
}
