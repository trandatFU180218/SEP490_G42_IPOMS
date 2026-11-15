import { useTranslation } from 'react-i18next'

/** Label of the "all" option of a filter, naming the field ("Tất cả trạng thái" / "Status: all"), so several filters stay distinguishable. */
export function useAllOption(namespace = 'admin') {
  const { t } = useTranslation(namespace)
  return (field: string) => t('allOf', { field, fieldLower: field.toLowerCase() })
}
