import { Button, Form, Spinner } from '@heroui/react'
import { AppModal } from '@/components/common/AppModal'
import { ArrowRight, LockKeyhole } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AuthError, AuthField, AuthPasswordField } from './AuthFlowShared'
import { useEmployeeLogin } from '../hooks/useEmployeeLogin'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useNavigate } from 'react-router'
import { ROUTES } from '@/constants/routes'

export function EmployeeLoginDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { t } = useTranslation('auth')
  return <AppModal open={open} onClose={onClose} title={t('employeeLogin')}>
    {open && <EmployeeLoginForm onClose={onClose} />}
  </AppModal>
}

function EmployeeLoginForm({ onClose }: { onClose: () => void }) {
  const { t } = useTranslation('auth')
  const [code, setCode] = useState('')
  const [pin, setPin] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const flow = useEmployeeLogin(); const errorMessage = useApiErrorMessage(); const navigate = useNavigate()
  const codeValid = !!code.trim() && code.trim().length <= 45
  const pinValid = /^[0-9]{4,6}$/.test(pin)
  return <div>
    <p className="mb-6 text-sm leading-6 text-muted-foreground">{t('design.employeeIntro')}</p>
    {flow.error && <div className="mb-5"><AuthError message={flow.error.code === 'INVALID_CREDENTIALS' ? t('flow.employeeInvalid') : errorMessage(flow.error)} /></div>}
    <Form validationBehavior="aria" className="flex flex-col gap-6" onSubmit={e => {
      e.preventDefault(); setSubmitted(true)
      if (codeValid && pinValid && !flow.isPending) flow.mutate({ employeeCode: code.trim(), pin }, { onSuccess: () => { setCode(''); setPin(''); onClose(); navigate(ROUTES.HOME, { replace: true }) } })
    }}>
      <AuthField id="employee-code" label={t('flow.employeeCode')} placeholder={t('design.codePlaceholder')} autoComplete="username" autoFocus maxLength={45} value={code} onChange={e => { setCode(e.target.value); flow.reset() }} disabled={flow.isPending} error={submitted && !codeValid ? t('flow.codeRequired') : undefined} />
      <AuthPasswordField id="employee-pin" label={t('flow.pin')} placeholder={t('design.pinPlaceholder')} inputMode="numeric" autoComplete="off" maxLength={6} value={pin} onChange={e => { setPin(e.target.value); flow.reset() }} disabled={flow.isPending} error={submitted && !pinValid ? t('flow.pinInvalid') : undefined} />
      <Button fullWidth size="lg" type="submit" isPending={flow.isPending}>
        {flow.isPending ? <Spinner size="sm" color="current" /> : null}{t('submit')}<ArrowRight size={16} aria-hidden="true" />
      </Button>
      <p className="flex items-start gap-2 text-xs leading-5 text-muted-foreground"><LockKeyhole size={14} className="mt-0.5 shrink-0" aria-hidden="true" />{t('flow.sharedDevice')}</p>
      <Button fullWidth variant="ghost" onPress={onClose}>{t('design.useAccount')}</Button>
    </Form>
  </div>
}
