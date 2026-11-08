import { LAB_ORDER_STATUS, type ChangeRequestInfoResponse, type LabOrderStatus, type ProductionSetupItemResponse } from '@/types/production'

/**
 * Lab Leader rules that the business (DN) has NOT confirmed yet.
 * Every rule lives here so it can be changed in one place; components only read these values.
 * Each usage site is marked with "// PENDING: chờ DN chốt – xem labLeaderPolicy.ts".
 */

// ---- B0. Reasons (Cannot Produce, Cancel, Waiting Blank note) -----------------------------------
/** Minimum characters for a reason. 0 = only "required, not blank". */
export const REASON_MIN_LENGTH = 0
export const REASON_MAX_LENGTH = 255
/** Whether picking a category is mandatory when categories are configured. */
export const REASON_CATEGORY_REQUIRED = false
/** Category codes shown as suggestions; labels live in locales/{en,vi}/production.json (reasonCategories.*). Empty list hides the picker. */
export const REASON_CATEGORIES = {
  cannotProduce: ['CNC_CAPACITY', 'BASE_INCOMPATIBLE', 'CENTER_PUNCTURE', 'NO_COMPATIBLE_BLANK', 'OTHER'],
  cancel: ['OVER_CAPACITY', 'MACHINE_BREAKDOWN', 'OUT_OF_BLANKS', 'OTHER'],
} as const satisfies Record<string, readonly string[]>
export type ReasonCategoryGroup = keyof typeof REASON_CATEGORIES

// ---- B2. Cancel / Restore -------------------------------------------------------------------------
/** Turns the Cancel Order button, the Released Orders tab and the Cancelled Orders Log on/off. */
export const CANCEL_ENABLED = true
export const CANCELLABLE_STATUSES: readonly LabOrderStatus[] = [
  LAB_ORDER_STATUS.RECEIVED,
  LAB_ORDER_STATUS.WAITING_BLANK,
  LAB_ORDER_STATUS.WAITING_FOR_PROCESS,
  LAB_ORDER_STATUS.IN_PROCESS,
]
/** Restore goes back to the status before cancellation, except the overrides below. */
export const RESTORE_TARGET: Partial<Record<LabOrderStatus, LabOrderStatus>> = {
  [LAB_ORDER_STATUS.IN_PROCESS]: LAB_ORDER_STATUS.WAITING_FOR_PROCESS,
}

export function canCancel(status: LabOrderStatus): boolean {
  return CANCEL_ENABLED && CANCELLABLE_STATUSES.includes(status)
}

export function restoreTarget(previousStatus: LabOrderStatus): LabOrderStatus {
  return RESTORE_TARGET[previousStatus] ?? previousStatus
}

// ---- B4. Pending order change request -------------------------------------------------------------
/** A pending change request locks Save draft / Release. */
export const CHANGE_REQUEST_LOCKS_SETUP = true
/** After CS accepts a change, highlight the changed fields (the old setup stays as a draft). */
export const HIGHLIGHT_CHANGED_FIELDS = true

export function isSetupLocked(changeRequest: ChangeRequestInfoResponse | null): boolean {
  return CHANGE_REQUEST_LOCKS_SETUP && changeRequest?.state === 'PENDING'
}

/** Field keys: "lens", "R.sph", "L.base"… per item; "note", "dueDate", "customerName" for the order (itemId null). */
export function isFieldChanged(changeRequest: ChangeRequestInfoResponse | null, itemId: number | null, field: string): boolean {
  return HIGHLIGHT_CHANGED_FIELDS && changeRequest?.state === 'ACCEPTED'
    && changeRequest.changedFields.some(changed => changed.itemId === itemId && changed.field === field)
}

// ---- B5. Diameter ---------------------------------------------------------------------------------
export const DIA_OPTIONS: readonly number[] = [60, 65, 70]
export const DIA_SPECIAL_ENABLED = true
export const DIA_SPECIAL_MIN = 40
/** DIA_MAX comes from the system parameter API; the default applies only when it cannot be read. */
export const DIA_MAX_PARAM_KEY = 'DIA_MAX'
export const DIA_MAX_DEFAULT = 70
export const DIA_SUGGESTED_VALUE = 70
/** Lens designs that get the suggested diameter (matched case-insensitively as a word). */
export const DIA_SUGGEST_DESIGNS: readonly string[] = ['FT']

export type DiaSuggestionReason = 'design' | 'ultraThin' | 'noFrame'

/** Suggested diameter for an item, or null when no rule applies. */
export function suggestDia(item: Pick<ProductionSetupItemResponse, 'lensDesign' | 'ultraThin' | 'frameSize'>): { value: number; reason: DiaSuggestionReason } | null {
  const words = item.lensDesign.toUpperCase().split(/[^A-Z0-9]+/)
  if (DIA_SUGGEST_DESIGNS.some(design => words.includes(design.toUpperCase()))) return { value: DIA_SUGGESTED_VALUE, reason: 'design' }
  if (item.ultraThin) return { value: DIA_SUGGESTED_VALUE, reason: 'ultraThin' }
  if (!item.frameSize) return { value: DIA_SUGGESTED_VALUE, reason: 'noFrame' }
  return null
}

// ---- B7. No coded blank available -----------------------------------------------------------------
/** Show "Record Waiting Blank" / "Cannot Produce" inside the empty blank state. Uncoded blanks are never suggested. */
export const SHOW_NO_CODED_BLANK_ACTIONS = true
