import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function ProductionStationPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('productionStation.title')} description={t('productionStation.description')} />
}
