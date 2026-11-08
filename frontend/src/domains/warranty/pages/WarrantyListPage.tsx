import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function WarrantyListPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('warranties.title')} description={t('warranties.description')} />
}
