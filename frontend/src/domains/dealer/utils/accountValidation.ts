import { ApiError } from '@/services/apiClient'
import { dealerFieldMax, EMAIL_PATTERN, PHONE_PATTERN, TAX_CODE_PATTERN } from '../constants/dealerPolicy'

/** Error of one field: i18n key of common.validation (MSG-CM-02 / 03 / 04 / 08 / 16) and its values. */
export interface FieldIssue { key: 'required' | 'format' | 'range' | 'max' | 'duplicate'; values?: Record<string, string | number> }
export type FieldIssues<T extends string> = Partial<Record<T, FieldIssue>>

const FORMAT: Record<string, RegExp> = { taxCode: TAX_CODE_PATTERN, phone: PHONE_PATTERN, email: EMAIL_PATTERN }

/**
 * Inline checks of the dealer and branch forms (GBR-SL-03, GBR-SL-05): required, format of tax code / phone / email,
 * length of the DB column (dealerFieldMax). The server checks everything again, plus duplicates (GBR-SL-06).
 */
export function validateAccount<T extends string>(values: Record<T, string>, required: readonly T[]): FieldIssues<T> {
  const issues: FieldIssues<T> = {}
  for (const field of Object.keys(values) as T[]) {
    const value = values[field].trim()
    if (!value) { if (required.includes(field)) issues[field] = { key: 'required' }; continue }
    if (value.length > dealerFieldMax(field)) issues[field] = { key: 'max', values: { max: dealerFieldMax(field) } }
    else if (FORMAT[field] && !FORMAT[field].test(value)) issues[field] = { key: 'format' }
  }
  return issues
}

/** Duplicate tax code / email / branch name from the server (409 with field errors) → MSG-CM-16 under the field. */
export function duplicateIssues<T extends string>(error: unknown, values: Record<T, string>): FieldIssues<T> | null {
  if (!(error instanceof ApiError) || error.status !== 409 || !error.fieldErrors.length) return null
  const issues: FieldIssues<T> = {}
  for (const violation of error.fieldErrors) {
    const field = violation.field as T
    issues[field] = { key: 'duplicate', values: { value: values[field] ?? '' } }
  }
  return issues
}
