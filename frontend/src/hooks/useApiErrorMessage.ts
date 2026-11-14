import { useTranslation } from 'react-i18next'

export function useApiErrorMessage() {
  const { t, i18n } = useTranslation()
  return (error: Error & { code?: string; status?: number }) => {
    const key = `errors.${error.code}`
    if (error.code && i18n.exists(key)) return t(key)
    // DB V11 optimistic lock / unique conflicts without a dedicated message (TODO(BE-V11): error codes, gap Q12).
    return error.status === 409 ? t('errors.STALE_DATA') : error.message
  }
}
