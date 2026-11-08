import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function ProductCatalogPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('catalog.title')} description={t('catalog.description')} />
}
