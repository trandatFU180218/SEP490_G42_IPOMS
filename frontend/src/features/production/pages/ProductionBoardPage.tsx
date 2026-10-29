import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function ProductionBoardPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('production.title')} description={t('production.description')} />
}
