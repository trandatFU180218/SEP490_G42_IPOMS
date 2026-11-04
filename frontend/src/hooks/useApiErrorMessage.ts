import { useTranslation } from 'react-i18next'

export function useApiErrorMessage() {
  const { t, i18n } = useTranslation()
  return (error: Error & { code?: string }) => {
    const key = `errors.${error.code}`
    return error.code && i18n.exists(key) ? t(key) : error.message
  }
}
