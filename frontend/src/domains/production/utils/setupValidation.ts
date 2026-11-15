import type { ProductionSetupItemDraft, ProductionSetupItemResponse } from '@/types/production'
import { BASE_REASON_WITHOUT_REQUESTED_BASE, DIA_SPECIAL_MIN, REASON_MAX_LENGTH, REASON_MIN_LENGTH } from '../constants/labLeaderPolicy'

export type SetupField = 'jobNumber' | 'blankId' | 'base' | 'baseChangeReason' | 'dia' | 'diaReason' | 'stageIds'
/** Values are i18n keys in the "production" namespace. */
export type ItemErrors = Partial<Record<SetupField, string>>

export const JOB_NUMBER_MAX_LENGTH = 30

export function baseChanged(item: ProductionSetupItemResponse, draft: ProductionSetupItemDraft): boolean {
  // PENDING: chờ DN chốt – xem labLeaderPolicy.ts (BASE_REASON_WITHOUT_REQUESTED_BASE)
  if (item.requestedBase === null) return BASE_REASON_WITHOUT_REQUESTED_BASE && draft.base !== null
  return draft.base !== null && draft.base !== item.requestedBase
}

// PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B0: REASON_MIN_LENGTH / REASON_MAX_LENGTH)
export function reasonError(value: string, required = true, minLength = REASON_MIN_LENGTH): string | undefined {
  const text = value.trim()
  if (!text) return required ? 'validation.reasonRequired' : undefined
  if (text.length < minLength) return 'validation.reasonTooShort'
  if (value.length > REASON_MAX_LENGTH) return 'validation.reasonTooLong'
  return undefined
}

/**
 * Field errors for one item. Release is enabled only when every item returns no error.
 * `duplicateJobs` holds JOB numbers used by more than one item of this order; open JOBs in other orders are checked by the server.
 */
export function validateItem(item: ProductionSetupItemResponse, draft: ProductionSetupItemDraft, duplicateJobs: ReadonlySet<string>, diaMax: number): ItemErrors {
  const errors: ItemErrors = {}
  const job = draft.jobNumber.trim()
  if (!job) errors.jobNumber = 'validation.jobRequired'
  else if (job.length > JOB_NUMBER_MAX_LENGTH) errors.jobNumber = 'validation.jobTooLong'
  else if (duplicateJobs.has(job.toUpperCase())) errors.jobNumber = 'validation.jobDuplicate'
  if (draft.blankId === null) errors.blankId = 'validation.blankRequired'
  if (draft.base !== null && (!Number.isFinite(draft.base) || draft.base < 0 || draft.base > 20)) errors.base = 'validation.baseInvalid'
  if (baseChanged(item, draft)) {
    const error = reasonError(draft.baseChangeReason)
    if (error) errors.baseChangeReason = error
  }
  // PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B5: Special diameter range and reason)
  if (draft.diaSpecial) {
    if (draft.dia === null || !Number.isInteger(draft.dia) || draft.dia < DIA_SPECIAL_MIN || draft.dia > diaMax) errors.dia = 'validation.diaRange'
    const error = reasonError(draft.diaReason)
    if (error) errors.diaReason = error
  }
  if (!draft.stageIds.length) errors.stageIds = 'validation.routeRequired'
  return errors
}

export function findDuplicateJobs(drafts: readonly ProductionSetupItemDraft[]): Set<string> {
  const seen = new Set<string>()
  const duplicates = new Set<string>()
  for (const draft of drafts) {
    const job = draft.jobNumber.trim().toUpperCase()
    if (!job) continue
    if (seen.has(job)) duplicates.add(job)
    seen.add(job)
  }
  return duplicates
}

/** Server field errors arrive as "items[0].jobNumber"; maps them to the item at that index. */
export function mapServerFieldErrors(fieldErrors: readonly { field: string; message: string }[], drafts: readonly ProductionSetupItemDraft[]): Record<number, Partial<Record<SetupField, string>>> {
  const result: Record<number, Partial<Record<SetupField, string>>> = {}
  for (const error of fieldErrors) {
    const match = /^items\[(\d+)\]\.(\w+)$/.exec(error.field)
    const draft = match ? drafts[Number(match[1])] : undefined
    if (!match || !draft) continue
    result[draft.itemId] = { ...result[draft.itemId], [match[2] as SetupField]: error.message }
  }
  return result
}

/** Known setup validation messages from the current mock/API contract; IDs and payloads stay unchanged. */
export function setupServerError(message: string): { key: string; min?: number; max?: number } {
  const exact: Record<string, string> = {
    'Unknown lens pair.': 'unknownItem',
    'JOB number is required.': 'jobRequired',
    'Select a suggested coded blank.': 'blankRequired',
    'Select a valid route.': 'routeInvalid',
    'Base change needs a reason.': 'baseReason',
  }
  if (exact[message]) return { key: `serverField.${exact[message]}` }
  if (/^JOB .+ is already open\.$/.test(message)) return { key: 'serverField.jobInUse' }
  const diameter = /^Special diameter must be (\d+)–(\d+) with a reason\.$/.exec(message)
  if (diameter) return { key: 'serverField.diaInvalid', min: Number(diameter[1]), max: Number(diameter[2]) }
  return { key: 'serverField.invalid' }
}
