import { useTranslation } from 'react-i18next'
import { ApiError, apiErrorKeys } from '@/services/apiClient'

/**
 * One message for an API error (banner / toast): the translated code, else the translated HTTP status (apiErrorKeys:
 * 401 / 403 / 404 / 409 / 5xx), else the server message. Rules in services/apiClient.ts, table in docs/api-wiring-guide.md.
 */
export function useApiErrorMessage() {
  const { t, i18n } = useTranslation()
  return (error: Error & { code?: string; status?: number }) => {
    const key = apiErrorKeys(error).find(candidate => i18n.exists(candidate))
    return key ? t(key) : error.message
  }
}

/**
 * Field messages of a 400 VALIDATION_FAILED / 409 DUPLICATE_RESOURCE error, for the form: `fieldError('email')` gives the
 * server message of that field (undefined when the error is not about it).
 */
export function useFieldErrors(error: unknown) {
  return (field: string) => (error instanceof ApiError ? error.fieldError(field) : undefined)
}

/** Field named by the first server validation error (ApiError.fieldErrors), to show the message under that field. */
export function apiErrorField(error: unknown): string | undefined {
  const fields = (error as { fieldErrors?: { field: string }[] } | null)?.fieldErrors
  return Array.isArray(fields) ? fields[0]?.field : undefined
}
