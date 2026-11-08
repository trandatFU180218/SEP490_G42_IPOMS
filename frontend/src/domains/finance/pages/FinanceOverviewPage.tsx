import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function FinanceOverviewPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('finance.title')} description={t('finance.description')} />
}
