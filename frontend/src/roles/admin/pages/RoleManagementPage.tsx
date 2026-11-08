import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function RoleManagementPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('access-control.title')} description={t('access-control.description')} />
}
