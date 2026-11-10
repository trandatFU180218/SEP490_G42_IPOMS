/**
 * Warranty rule values shared by domains/warranty/constants/warrantyPolicy.ts and the dev mock (services/mock),
 * so a value changes in one place. Screens import them from warrantyPolicy.ts.
 */

/** GBR-CS-01: a warranty is valid for 12 months from the original delivery; a warranty Rework does not extend it. */
export const WARRANTY_MONTHS = 12
/** Reasons, descriptions and notes (MSG-CM-08). */
export const WARRANTY_TEXT_MAX = 255
/** GBR-CM-13: SPH / CYL / ADD in 0.25 D steps; AXIS is an integer from 0 to 180. */
export const DIOPTER_STEP = 0.25
export const AXIS_MAX = 180

// PENDING: chưa biết ai đóng REJECTED → CLOSED (mục A3). false = Lab Leader chọn Rejected thì request ở REJECTED, chưa đóng.
export const REJECTED_AUTO_CLOSE = false
/** Processing statuses after which nothing more happens on the request (REJECTED waits for the closing rule above). */
export const FINISHED_PROCESSING: readonly string[] = ['REJECTED', 'CLOSED']

/** Factory-time date (yyyy-MM-dd) of an ISO timestamp. */
export function factoryDay(value: string | Date): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(typeof value === 'string' ? new Date(value) : value)
}

/** Warranty end date (yyyy-MM-dd): delivered date + 12 months. */
export function warrantyEndDate(deliveredAt: string): string {
  const date = new Date(`${factoryDay(deliveredAt)}T00:00:00Z`)
  date.setUTCMonth(date.getUTCMonth() + WARRANTY_MONTHS)
  return date.toISOString().slice(0, 10)
}

export function onDiopterStep(value: number): boolean {
  return Math.abs(value / DIOPTER_STEP - Math.round(value / DIOPTER_STEP)) < 1e-9
}
