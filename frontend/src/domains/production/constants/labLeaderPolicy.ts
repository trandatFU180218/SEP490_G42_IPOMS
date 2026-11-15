import { CANCELLABLE_STATUSES, DIA_SPECIAL_MIN, RESTORE_TARGET, TECHNICAL_REASON_MIN_LENGTH } from '@/constants/productionRules'
import { type ChangeRequestInfoResponse, type LabOrderStatus, type ReasonCategoryApiGroup, type ProductionSetupItemResponse } from '@/types/production'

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
/**
 * Reason category groups. The categories themselves are master data (GBR-LL-20), read from
 * GET /catalog/reason-categories?group=…; an empty list hides the picker.
 */
export const REASON_CATEGORY_GROUPS = { cannotProduce: 'CANNOT_PRODUCE', cancel: 'CANCEL' } as const satisfies Record<string, ReasonCategoryApiGroup>
export type ReasonCategoryGroup = keyof typeof REASON_CATEGORY_GROUPS
/**
 * Per-group reason rules. Cannot Produce follows the spec: category from the list (GBR-LL-20, MSG-LL-05)
 * and at least 20 characters (GBR-LL-21, MSG-LL-06). Cancel keeps the defaults above.
 */
export const REASON_RULES: Record<ReasonCategoryGroup, { minLength: number; categoryRequired: boolean }> = {
  cannotProduce: { minLength: TECHNICAL_REASON_MIN_LENGTH, categoryRequired: true },
  cancel: { minLength: REASON_MIN_LENGTH, categoryRequired: REASON_CATEGORY_REQUIRED },
}

// ---- B8. Open questions (D3, D4) ----------------------------------------------------------------
/**
 * File 00 §2 hides price, discount, debt, tax code and dealer name from factory roles; the customer name is not on
 * that list, so it is shown. Turn off if the business also hides it.
 */
// PENDING: chờ DN chốt – Lab Leader có được thấy tên khách hàng không.
export const SHOW_CUSTOMER_NAME = true
/**
 * GBR-LL-09: a Base change needs a reason. With no Base requested on the order it is unclear what "change" means;
 * true asks for a reason whenever a Base is set on such an item.
 */
// PENDING: chờ DN chốt – có bắt lý do khi đơn không có Base yêu cầu không.
export const BASE_REASON_WITHOUT_REQUESTED_BASE = false

// ---- B2. Cancel / Restore -------------------------------------------------------------------------
/** Turns the Cancel Order button, the Released Orders tab and the Cancelled Orders Log on/off. */
export const CANCEL_ENABLED = true
/** Values live in constants/productionRules.ts so the dev mock reads the same ones. Restore goes back to the status before cancellation, except the overrides in RESTORE_TARGET. */
export { CANCELLABLE_STATUSES, RESTORE_TARGET }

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
export { DIA_SPECIAL_MIN }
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
