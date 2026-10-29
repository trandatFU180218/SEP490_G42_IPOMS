import { LOCAL_AUTH } from '@/constants/authFlow'
import { localAuthRepository } from '../data/localAuthRepository'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useResetPassword } from '../hooks/useAuthOperations'
import { Alert, Button } from 'antd'
import { Check, Circle } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation, useSearchParams } from 'react-router'
import { ROUTES } from '@/constants/routes'
import { AuthFlowHeading, AuthPasswordField, BackToLogin } from '../components/AuthFlowShared'

export function ResetPasswordPage() {
  const { t } = useTranslation('auth'); const [params] = useSearchParams(); const location = useLocation()
  const [password, setPassword] = useState(''); const [confirmation, setConfirmation] = useState('')
  const [submitted, setSubmitted] = useState(false); const [completed, setCompleted] = useState(false)
  const flow = useResetPassword(); const errorMessage = useApiErrorMessage()
  const token = params.get('token')?.trim() ?? ''
  const rules = [{ key: 'lengthRule', valid: password.length >= 8 && password.length <= 64 }, { key: 'letterRule', valid: /[a-zA-Z]/.test(password) }, { key: 'numberRule', valid: /[0-9]/.test(password) }]
  const valid = rules.every(r => r.valid)
  const invalidLink = !token || (LOCAL_AUTH && !localAuthRepository.canReset(token) && !completed)
  return <>
    <AuthFlowHeading title={t(invalidLink ? 'flow.invalidLink' : completed ? 'flow.complete' : 'flow.resetTitle')} description={t(invalidLink ? 'flow.invalidLinkDescription' : completed ? 'flow.resetComplete' : 'flow.resetDescription')} />
    <>{flow.error && <Alert className="mb-5" type="error" showIcon title={errorMessage(flow.error)} role="alert" />}</>
    {invalidLink ? <Link to={ROUTES.FORGOT_PASSWORD} state={location.state}>{t('flow.requestLink')}</Link> : completed ? <Check size={48} className="mx-auto text-emerald-600" aria-hidden="true" /> : <form noValidate onSubmit={e => { e.preventDefault(); setSubmitted(true); if (valid && password === confirmation && !flow.isPending) flow.mutate({ token, password }, { onSuccess: () => { setPassword(''); setConfirmation(''); setCompleted(true) } }) }}>
      <AuthPasswordField id="new-password" label={t('flow.newPassword')} autoComplete="new-password" maxLength={64} value={password} onChange={e => setPassword(e.target.value)} disabled={flow.isPending} error={submitted && !valid ? t('flow.passwordInvalid') : undefined} />
      <ul className="mb-6 space-y-2" aria-live="polite">{rules.map(rule => <li key={rule.key} className={`flex items-center gap-2 text-xs ${rule.valid ? 'text-emerald-700' : 'text-muted-foreground'}`}>{rule.valid ? <Check size={14} aria-hidden="true" /> : <Circle size={14} aria-hidden="true" />}{t(`flow.${rule.key}`)}</li>)}</ul>
      <AuthPasswordField id="confirm-password" label={t('flow.confirmPassword')} autoComplete="new-password" maxLength={64} value={confirmation} onChange={e => setConfirmation(e.target.value)} disabled={flow.isPending} error={submitted && (!confirmation || confirmation !== password) ? t('flow.mismatch') : undefined} />
      <Button block size="large" type="primary" htmlType="submit" loading={flow.isPending}>{t('flow.reset')}</Button>
    </form>}
    <BackToLogin />
  </>
}
