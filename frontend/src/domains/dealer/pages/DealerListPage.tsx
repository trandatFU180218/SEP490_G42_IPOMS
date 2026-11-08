import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function DealerListPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('dealers.title')} description={t('dealers.description')} />
}
