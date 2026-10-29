import { useTranslation } from 'react-i18next'

export function useApiErrorMessage() {
  const { t } = useTranslation()
  return (error: Error & { code?: string }) => {
    if (error.code === 'NETWORK_ERROR') return t('errors.NETWORK_ERROR')
    if (error.code && ['DEALER_ONLY', 'HTTP_ERROR', 'LOCAL_STORAGE_ERROR', 'LOCAL_DATA_UNAVAILABLE', 'AUTH_SERVICE_UNAVAILABLE', 'RESET_INVALID', 'PASSWORD_INVALID'].includes(error.code)) return t(`errors.${error.code}`)
    return error.message
  }
}
