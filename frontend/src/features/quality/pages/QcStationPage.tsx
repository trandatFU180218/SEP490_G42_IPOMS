import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function QcStationPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('qcStation.title')} description={t('qcStation.description')} />
}
