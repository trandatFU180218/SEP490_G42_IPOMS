import { useTranslation } from 'react-i18next'
import { AuthFlowHeading, BackToLogin } from '../components/AuthFlowShared'

export function ResetPasswordPage() {
  const { t } = useTranslation('auth')
  return <>
    <AuthFlowHeading title={t('flow.resetTitle')} description={t('recoveryHelp')} />
    <p className="text-sm leading-6 text-muted-foreground">{t('supportDescription')}</p>
    <BackToLogin />
  </>
}
