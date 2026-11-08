import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function UserListPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('users.title')} description={t('users.description')} />
}
