import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function PriceListPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('pricing.title')} description={t('pricing.description')} />
}
