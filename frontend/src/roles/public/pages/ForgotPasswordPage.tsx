import { Button, Form, Spinner } from '@heroui/react'
import { ArrowRight, MailCheck } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AuthError, AuthField, AuthFlowHeading, BackToLogin } from '@/domains/auth/components/AuthFlowShared'
import { useForgotPassword } from '@/domains/auth/hooks/usePasswordRecovery'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'

export function ForgotPasswordPage() {
  const { t } = useTranslation('auth')
  const [email, setEmail] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const mutation = useForgotPassword()
  const errorMessage = useApiErrorMessage()
  const valid = /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim()) && email.trim().length <= 100
  return <>
    {mutation.isSuccess ? <div role="status">
      <MailCheck className="mb-5 text-primary" size={32} strokeWidth={1.5} aria-hidden="true" />
      <AuthFlowHeading title={t('flow.checkEmail')} description={t('flow.sentDescription')} />
      <p className="mb-6 break-all text-sm font-medium">{email.trim()}</p>
      <Button variant="outline" fullWidth onPress={() => { mutation.reset(); setSubmitted(false) }}>{t('flow.tryAnotherEmail')}</Button>
    </div> : <>
      <AuthFlowHeading title={t('flow.forgotTitle')} description={t('flow.forgotDescription')} />
      <Form validationBehavior="aria" className="flex flex-col gap-6" onSubmit={event => {
        event.preventDefault(); setSubmitted(true)
        if (valid && !mutation.isPending) mutation.mutate(email.trim())
      }}>
        <AuthField id="recovery-email" label={t('flow.email')} type="email" autoComplete="email" maxLength={100}
          placeholder={t('flow.emailPlaceholder')} value={email} disabled={mutation.isPending}
          onChange={event => { setEmail(event.target.value); mutation.reset() }}
          error={submitted && !valid ? t(email.trim() ? 'flow.emailInvalid' : 'flow.emailRequired') : undefined} />
        {mutation.error && <AuthError eventKey={mutation.submittedAt} message={errorMessage(mutation.error)} />}
        <Button fullWidth size="lg" type="submit" isPending={mutation.isPending}>
          {mutation.isPending ? <Spinner size="sm" color="current" /> : null}{t('flow.send')}<ArrowRight size={16} aria-hidden="true" />
        </Button>
      </Form>
    </>}
    <BackToLogin />
  </>
}
