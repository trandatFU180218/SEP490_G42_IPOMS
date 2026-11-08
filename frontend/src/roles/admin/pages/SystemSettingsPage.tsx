import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'

export function SystemSettingsPage() {
  const { t } = useTranslation('pages')
  return <UnderConstruction title={t('settings.title')} description={t('settings.description')} />
}
