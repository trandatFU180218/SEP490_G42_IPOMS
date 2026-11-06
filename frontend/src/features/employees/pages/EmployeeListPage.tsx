import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function EmployeeListPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('employees.title')} description={t('employees.description')} />
}
