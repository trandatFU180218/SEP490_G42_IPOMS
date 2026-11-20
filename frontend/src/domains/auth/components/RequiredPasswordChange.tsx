import { Button, Form } from '@heroui/react'
import { useMutation } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAuth } from '@/hooks/useAuth'
import { authApi } from '../api/authApi'
import { AuthError, AuthFlowHeading, AuthPasswordField } from './AuthFlowShared'

export function RequiredPasswordChange() {
  const { t } = useTranslation('auth')
  const { logout } = useAuth()
  const errorMessage = useApiErrorMessage()
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const change = useMutation({
    mutationFn: () => authApi.changeOwnPassword(current, next),
    onSuccess: logout,
  })

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!change.isPending && current && next.length >= 8 && next !== current) change.mutate()
  }

  return <main className="mx-auto max-w-lg p-8">
    <AuthFlowHeading title={t('requiredPasswordChange.title')} description={t('requiredPasswordChange.description')} />
    <Form onSubmit={submit} className="grid gap-4">
      <AuthPasswordField id="temporary-password" label={t('requiredPasswordChange.current')} autoComplete="current-password"
        value={current} maxLength={72} onChange={event => setCurrent(event.target.value)} />
      <AuthPasswordField id="new-password" label={t('requiredPasswordChange.next')} autoComplete="new-password"
        value={next} maxLength={72} onChange={event => setNext(event.target.value)} />
      {change.error && <AuthError message={errorMessage(change.error)} />}
      <Button type="submit" variant="primary" isPending={change.isPending}
        isDisabled={!current || next.length < 8 || next === current}>{t('requiredPasswordChange.submit')}</Button>
      <Button type="button" variant="outline" onPress={logout}>{t('requiredPasswordChange.logout')}</Button>
    </Form>
  </main>
}
