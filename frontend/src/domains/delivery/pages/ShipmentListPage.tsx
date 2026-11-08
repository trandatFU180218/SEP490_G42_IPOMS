import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function ShipmentListPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('shipping.title')} description={t('shipping.description')} />
}
