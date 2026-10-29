import { Alert, Button, Checkbox, Form, Input } from 'antd'
import { ArrowRight, Eye, EyeOff, LockKeyhole, UserRound } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useLogin } from '../hooks/useLogin'

const USERNAME_KEY = 'ipoms.rememberedUsername'
function rememberedUsername() {
  try { const saved = localStorage.getItem(USERNAME_KEY) ?? ''; return ['admin', 'director', 'accountant', 'worker', 'qc', 'sales', 'lablead'].includes(saved.toLowerCase()) ? '' : saved } catch { return '' }
}
function saveUsername(value: string | null) {
  try {
    if (value) localStorage.setItem(USERNAME_KEY, value)
    else localStorage.removeItem(USERNAME_KEY)
  } catch { /* Storage is optional; authentication does not depend on it. */ }
}

export function LoginForm({ onSuccess, onForgot }: { onSuccess: () => void; onForgot: () => void }) {
  const { t } = useTranslation('auth')
  const errorMessage = useApiErrorMessage()
  const [username, setUsername] = useState(rememberedUsername)
  const [password, setPassword] = useState('')
  const [remember, setRemember] = useState(() => Boolean(rememberedUsername()))
  const [visible, setVisible] = useState(false)
  const [submitted, setSubmitted] = useState(false)
  const loginMutation = useLogin()
  const usernameError = submitted ? (!username.trim() ? t('usernameRequired') : username.trim().length > 100 ? t('usernameTooLong') : '') : ''
  const passwordError = submitted ? (!password ? t('passwordRequired') : password.length > 64 ? t('passwordTooLong') : '') : ''

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (loginMutation.isPending) return
    setSubmitted(true)
    if (!username.trim() || username.trim().length > 100 || !password || password.length > 64) return
    loginMutation.mutate({ username: username.trim(), password }, {
      onSuccess: () => { saveUsername(remember ? username.trim() : null); onSuccess() },
    })
  }

  return (
    <form onSubmit={submit} noValidate className="mt-7" aria-label={t('submit')}>
      <Form.Item label={t('username')} htmlFor="username" layout="vertical"
        validateStatus={usernameError ? 'error' : undefined} help={usernameError || undefined}>
        <Input id="username" name="username" autoComplete="username" size="large" value={username}
          placeholder={t('usernamePlaceholder')} prefix={<UserRound size={17} className="mr-1 text-muted-foreground" aria-hidden="true" />}
          aria-required="true" aria-invalid={Boolean(usernameError)} aria-describedby={usernameError ? 'username-error' : undefined}
          onChange={event => { setUsername(event.target.value); loginMutation.reset() }} />
      </Form.Item>
      {usernameError && <span id="username-error" className="sr-only">{usernameError}</span>}
      <Form.Item label={t('password')} htmlFor="password" layout="vertical"
        validateStatus={passwordError ? 'error' : undefined} help={passwordError || undefined}>
        <Input id="password" name="password" type={visible ? 'text' : 'password'} autoComplete="current-password"
          size="large" value={password} placeholder={t('passwordPlaceholder')}
          prefix={<LockKeyhole size={17} className="mr-1 text-muted-foreground" aria-hidden="true" />}
          aria-required="true" aria-invalid={Boolean(passwordError)} aria-describedby={passwordError ? 'password-error' : undefined}
          onChange={event => { setPassword(event.target.value); loginMutation.reset() }}
          suffix={<button type="button" onClick={() => setVisible(value => !value)} aria-label={t(visible ? 'hidePassword' : 'showPassword')}
            aria-pressed={visible} className="inline-flex cursor-pointer rounded p-1 text-muted-foreground transition hover:text-foreground focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary">
            {visible ? <EyeOff size={17} aria-hidden="true" /> : <Eye size={17} aria-hidden="true" />}
          </button>} />
      </Form.Item>
      {passwordError && <span id="password-error" className="sr-only">{passwordError}</span>}
      {loginMutation.error && <Alert type="error" showIcon title={loginMutation.error.status === 401 ? t('authenticationFailed') : errorMessage(loginMutation.error)} className="mb-5" role="alert" />}
      <div className="mb-6 flex flex-wrap items-center justify-between gap-x-4 gap-y-3">
        <Checkbox checked={remember} onChange={event => { setRemember(event.target.checked); if (!event.target.checked) saveUsername(null) }}>{t('rememberUsername')}</Checkbox>
        <button type="button" onClick={onForgot} className="cursor-pointer text-sm font-medium text-primary underline-offset-4 hover:underline focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-primary">{t('forgotPassword')}</button>
      </div>
      <Button type="primary" htmlType="submit" size="large" block loading={loginMutation.isPending}
        icon={!loginMutation.isPending ? <ArrowRight size={17} aria-hidden="true" /> : undefined} iconPlacement="end"
        className="h-12! font-semibold!">
        {t(loginMutation.isPending ? 'submitting' : 'submit')}
      </Button>
    </form>
  )
}
