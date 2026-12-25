import { CANCELLABLE_STATUSES, DIA_SPECIAL_MIN, TECHNICAL_REASON_MIN_LENGTH } from '@/constants/productionRules'
import { type RecallInfoResponse, type LabOrderStatus, type ReasonCategoryApiGroup, type ProductionSetupItemResponse } from '@/types/production'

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
 * User 29/11: the Lab Leader gets no customer data, only the delivery address, as on the order detail. Hides the
 * customer name on Order Setup and in the Lab order lists. The BE setup and list DTOs still send it.
 */
export const SHOW_CUSTOMER_NAME = false
/**
 * GBR-LL-09: a Base change needs a reason. With no Base requested on the order it is unclear what "change" means;
 * true asks for a reason whenever a Base is set on such an item.
 */
// PENDING: chờ DN chốt – có bắt lý do khi đơn không có Base yêu cầu không.
export const BASE_REASON_WITHOUT_REQUESTED_BASE = false

// ---- B2. Cancel ----------------------------------------------------------------------------------
/**
 * Cancelling a whole order (force majeure) is a backlog function in Report 3 (GBR-CM-10, SC-28): off hides the Cancel
 * Order button and the Released Orders tab, which only lists orders to cancel. POST /rx-orders/{id}/cancel stays.
 * A cancelled order is final either way (Table 2.7): there is no Restore, and the Cancelled Orders Log always shows.
 */
export const CANCEL_ENABLED: boolean = false
/** Value lives in constants/productionRules.ts. */
export { CANCELLABLE_STATUSES }

export function canCancel(status: LabOrderStatus): boolean {
  return CANCEL_ENABLED && CANCELLABLE_STATUSES.includes(status)
}

/** Tabs of the Lab Leader workspace: the review queue, the released orders while cancelling is on, the cancelled log. */
export function labWorkspaceTabs(): ('queue' | 'released' | 'cancelled')[] {
  return CANCEL_ENABLED ? ['queue', 'released', 'cancelled'] : ['queue', 'cancelled']
}

// ---- B4. Pending recall (UC-DE-03, GBR-DE-01) ---------------------------------------------------------
/** A pending recall locks Save draft / Release until CS decides (409 SETUP_LOCKED). */
export const RECALL_LOCKS_SETUP = true

export function isSetupLocked(recall: RecallInfoResponse | null): boolean {
  return RECALL_LOCKS_SETUP && recall?.status === 'PENDING'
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
