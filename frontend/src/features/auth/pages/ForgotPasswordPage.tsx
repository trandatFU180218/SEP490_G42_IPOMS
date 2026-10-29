import { Alert, Button } from 'antd'
import { MailCheck } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { AuthField, AuthFlowHeading, BackToLogin } from '../components/AuthFlowShared'
import { useRequestPasswordReset } from '../hooks/useAuthOperations'

export function ForgotPasswordPage() {
  const { t } = useTranslation('auth'); const location = useLocation(); const errorMessage = useApiErrorMessage()
  const [email, setEmail] = useState(''); const [submitted, setSubmitted] = useState(false)
  const [sentTo, setSentTo] = useState(''); const [remaining, setRemaining] = useState(0)
  const request = useRequestPasswordReset()
  const error = !email.trim() ? t('flow.emailRequired') : !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim()) || email.trim().length > 254 ? t('flow.emailInvalid') : undefined
  useEffect(() => {
    if (!request.data) return
    const tick = () => setRemaining(Math.max(0, Math.ceil((request.data!.retryAt - Date.now()) / 1000)))
    tick(); const timer = setInterval(tick, 1000); return () => clearInterval(timer)
  }, [request.data])
  function send() { request.mutate(email.trim(), { onSuccess: () => setSentTo(email.trim()) }) }
  return <>
    <AuthFlowHeading title={t(sentTo ? 'flow.checkEmail' : 'flow.forgotTitle')} description={t(sentTo ? 'flow.checkDescription' : 'flow.forgotDescription')} />
    {request.error && <Alert className="mb-5" type="error" showIcon title={errorMessage(request.error)} role="alert" />}
    {sentTo ? <div className="space-y-5 text-center">
      <MailCheck className="mx-auto text-primary" size={40} aria-hidden="true" />
      <p className="break-all border border-border p-3 text-sm font-medium">{sentTo}</p>
      {request.data?.resetUrl && <Link className="block rounded-sm bg-primary px-4 py-3 text-sm font-medium text-white!" to={request.data.resetUrl} state={location.state}>{t('flow.openResetLink')}</Link>}
      <Button block loading={request.isPending} disabled={remaining > 0} onClick={send}>{remaining > 0 ? t('flow.resendWait', { seconds: remaining }) : t('flow.resend')}</Button>
      <Button type="link" onClick={() => { setSentTo(''); setSubmitted(false); request.reset() }}>{t('flow.changeEmail')}</Button>
    </div> : <form noValidate onSubmit={e => { e.preventDefault(); setSubmitted(true); if (!error && !request.isPending) send() }}>
      <AuthField id="recovery-email" label={t('flow.email')} placeholder={t('flow.emailPlaceholder')} autoComplete="email" type="email" maxLength={254} value={email} onChange={e => { setEmail(e.target.value); request.reset() }} error={submitted ? error : undefined} disabled={request.isPending} />
      <Button block size="large" type="primary" htmlType="submit" loading={request.isPending}>{t('flow.send')}</Button>
    </form>}
    <BackToLogin />
  </>
}
