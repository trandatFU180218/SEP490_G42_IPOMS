import { Button, Form, Spinner } from '@heroui/react'
import { Check, CircleCheck } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useSearchParams } from 'react-router'
import { AuthError, AuthFlowHeading, AuthPasswordField, BackToLogin } from '@/domains/auth/components/AuthFlowShared'
import { useResetPassword, useResetToken } from '@/domains/auth/hooks/usePasswordRecovery'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ROUTES } from '@/constants/routes'

export function ResetPasswordPage() {
  const { t } = useTranslation('auth')
  const [params] = useSearchParams()
  // Reset field state when opening a different link without a page reload.
  return <ResetForm key={params.get('token') ?? ''} token={params.get('token') ?? ''} t={t} />
}
function ResetForm({ token, t }: { token: string; t: ReturnType<typeof useTranslation<'auth'>>['t'] }) {
  const navigate = useNavigate()
  const tokenQuery = useResetToken(token)
  const mutation = useResetPassword()
  const errorMessage = useApiErrorMessage()
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const rules = [
    { key: 'lengthRule', valid: password.length >= 8 && password.length <= 64 },
    { key: 'letterRule', valid: /[A-Za-z]/.test(password) },
    { key: 'numberRule', valid: /[0-9]/.test(password) },
  ]
  const valid = rules.every(rule => rule.valid)
  if (mutation.isSuccess) return <div role="status">
    <CircleCheck size={32} strokeWidth={1.5} className="mb-5 text-primary" aria-hidden="true" />
    <AuthFlowHeading title={t('flow.resetSuccess')} description={t('flow.resetSuccessDescription')} />
    <Button fullWidth size="lg" onPress={() => navigate(ROUTES.LOGIN, { replace: true })}>{t('backToLogin')}</Button>
  </div>
  if (token && tokenQuery.isLoading) return <div className="flex items-center gap-3"><Spinner size="sm" /><span>{t('flow.checkingLink')}</span></div>
  if (tokenQuery.error) return <><AuthError autoDismiss={false} message={errorMessage(tokenQuery.error)} /><BackToLogin /></>
  if (!token || !tokenQuery.data) return <>
    <AuthFlowHeading title={t('flow.invalidLink')} description={t('flow.invalidLinkDescription')} />
    <Button fullWidth size="lg" onPress={() => navigate(ROUTES.FORGOT_PASSWORD)}>{t('flow.requestLink')}</Button><BackToLogin />
  </>
  return <>
    <AuthFlowHeading title={t('flow.resetTitle')} description={t('flow.resetDescription')} />
    <Form validationBehavior="aria" className="flex flex-col gap-6" onSubmit={event => {
      event.preventDefault(); setSubmitted(true)
      if (valid && password === confirm && !mutation.isPending) mutation.mutate({ token, password })
    }}>
      <AuthPasswordField id="new-password" label={t('flow.newPassword')} autoComplete="new-password" maxLength={64}
        value={password} disabled={mutation.isPending} onChange={event => { setPassword(event.target.value); mutation.reset() }}
        error={submitted && !valid ? t('flow.passwordInvalid') : undefined} />
      <ul className="-mt-2 space-y-2 text-xs" aria-label={t('flow.passwordRequirements')}>
        {rules.map(rule => <li key={rule.key} className={`flex items-center gap-2 ${rule.valid ? 'text-primary' : 'text-muted-foreground'}`}>
          <Check size={14} className={rule.valid ? '' : 'opacity-30'} aria-hidden="true" />{t(`flow.${rule.key}`)}
        </li>)}
      </ul>
      <AuthPasswordField id="confirm-password" label={t('flow.confirmPassword')} autoComplete="new-password" maxLength={64}
        value={confirm} disabled={mutation.isPending} onChange={event => { setConfirm(event.target.value); mutation.reset() }}
        error={submitted && (!confirm || password !== confirm) ? t('flow.mismatch') : undefined} />
      {mutation.error && <AuthError eventKey={mutation.submittedAt} message={errorMessage(mutation.error)} />}
      <Button fullWidth size="lg" type="submit" isPending={mutation.isPending}>
        {mutation.isPending ? <Spinner size="sm" color="current" /> : null}{t('flow.reset')}
      </Button>
    </Form><BackToLogin />
  </>
}
