import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function KpiReportPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('reports.title')} description={t('reports.description')} />
}
