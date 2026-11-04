import { useTranslation } from 'react-i18next'
import { AuthFlowHeading, BackToLogin } from '../components/AuthFlowShared'

export function ForgotPasswordPage() {
  const { t } = useTranslation('auth')
  return <>
    <AuthFlowHeading title={t('flow.forgotTitle')} description={t('recoveryHelp')} />
    <p className="text-sm leading-6 text-muted-foreground">{t('supportDescription')}</p>
    <BackToLogin />
  </>
}
