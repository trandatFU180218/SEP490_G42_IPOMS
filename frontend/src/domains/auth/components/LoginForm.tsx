import { Button, Checkbox, Form, Spinner } from '@heroui/react'
import { AuthError, AuthField, AuthPasswordField } from './AuthFlowShared'
import { ArrowRight } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { LoginResponse } from '@/types/auth'
import { useLogin } from '../hooks/useLogin'

const USERNAME_KEY = 'ipoms.rememberedUsername'
function rememberedUsername() {
  try { return localStorage.getItem(USERNAME_KEY) ?? '' } catch { return '' }
}
function saveUsername(value: string | null) {
  try {
    if (value) localStorage.setItem(USERNAME_KEY, value)
    else localStorage.removeItem(USERNAME_KEY)
  } catch { /* Storage is optional; authentication does not depend on it. */ }
}

export function LoginForm({ onSuccess, onForgot }: { onSuccess: (response: LoginResponse) => void; onForgot: () => void }) {
  const { t } = useTranslation('auth')
  const errorMessage = useApiErrorMessage()
  const [username, setUsername] = useState(rememberedUsername)
  const [password, setPassword] = useState('')
  const [remember, setRemember] = useState(() => Boolean(rememberedUsername()))
  const [submitted, setSubmitted] = useState(false)
  const loginMutation = useLogin()
  const usernameError = submitted ? (!username.trim() ? t('usernameRequired') : username.trim().length > 100 ? t('usernameTooLong') : '') : ''
  const passwordError = submitted ? (!password ? t('passwordRequired') : password.length > 100 ? t('passwordTooLong') : '') : ''

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (loginMutation.isPending) return
    setSubmitted(true)
    if (!username.trim() || username.trim().length > 100 || !password || password.length > 100) return
    loginMutation.mutate({ login: username.trim(), password }, {
      onSuccess: response => { saveUsername(remember ? username.trim() : null); onSuccess(response) },
    })
  }

  return (
    <Form onSubmit={submit} validationBehavior="aria" className="mt-7 flex flex-col gap-6" aria-label={t('submit')}>
      <AuthField id="username" name="username" label={t('username')} autoComplete="username" value={username}
        placeholder={t('usernamePlaceholder')} disabled={loginMutation.isPending} error={usernameError || undefined}
        onChange={event => { setUsername(event.target.value); loginMutation.reset() }} />
      <AuthPasswordField id="password" name="password" label={t('password')} autoComplete="current-password" value={password}
        placeholder={t('passwordPlaceholder')} disabled={loginMutation.isPending} error={passwordError || undefined}
        onChange={event => { setPassword(event.target.value); loginMutation.reset() }} />
      {loginMutation.error && <AuthError eventKey={loginMutation.submittedAt} message={errorMessage(loginMutation.error)} />}
      <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-3">
        <Checkbox isSelected={remember} onChange={value => { setRemember(value); if (!value) saveUsername(null) }}>
          <Checkbox.Content><Checkbox.Control><Checkbox.Indicator /></Checkbox.Control>
            <span className="text-sm">{t('rememberUsername')}</span>
          </Checkbox.Content>
        </Checkbox>
        <Button variant="ghost" className="auth-text-action h-auto px-0 text-sm text-link" type="button" onPress={onForgot}>{t('forgotPassword')}</Button>
      </div>
      <Button variant="primary" type="submit" size="lg" fullWidth isPending={loginMutation.isPending}>
        {loginMutation.isPending && <Spinner size="sm" color="current" />}
        {t(loginMutation.isPending ? 'submitting' : 'submit')}
        {!loginMutation.isPending && <ArrowRight size={17} aria-hidden="true" />}
      </Button>
    </Form>
  )
}
