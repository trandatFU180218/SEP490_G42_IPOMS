import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function QcInspectionListPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('qc.title')} description={t('qc.description')} />
}
