import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { Button, FieldError, InputGroup, Label, TextField } from '@heroui/react'
import { ArrowLeft, Eye, EyeOff } from 'lucide-react'
import { useState, type ComponentProps } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import { ROUTES } from '@/constants/routes'

export function AuthFlowHeading({ title, description }: { title: string; description: string }) {
  return <><h1 className="text-[28px] font-semibold leading-tight tracking-tight text-foreground">{title}</h1>
    <p className="mt-3 mb-6 text-sm leading-6 text-muted-foreground">{description}</p></>
}
export function BackToLogin() {
  const { t } = useTranslation('auth'); const location = useLocation()
  return <Link to={ROUTES.LOGIN} state={location.state} className="mt-7 flex items-center justify-center gap-2 text-sm text-link"><ArrowLeft size={16} aria-hidden="true" />{t('backToLogin')}</Link>
}
type FieldProps = Omit<ComponentProps<typeof InputGroup.Input>, 'size'> & { label: string; error?: string; disabled?: boolean }
export function AuthField({ label, error, disabled, ...props }: FieldProps) {
  return <TextField className="w-full gap-2" isInvalid={!!error} isDisabled={disabled} validationBehavior="aria" type={props.type}>
    <Label htmlFor={props.id} className="text-sm font-medium">{label}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
    <InputGroup className="w-full min-h-12">
      <InputGroup.Input {...props} aria-required="true" />
    </InputGroup>
    {error && <FieldError>{error}</FieldError>}
  </TextField>
}
export function AuthPasswordField({ label, error, disabled, ...props }: FieldProps) {
  const { t } = useTranslation('auth'); const [visible, setVisible] = useState(false)
  return <TextField className="w-full gap-2" isInvalid={!!error} isDisabled={disabled} validationBehavior="aria" type={visible ? 'text' : 'password'}>
    <Label htmlFor={props.id} className="text-sm font-medium">{label}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
    <InputGroup className="w-full min-h-12">
      <InputGroup.Input {...props} type={visible ? 'text' : 'password'} aria-required="true" />
      <InputGroup.Suffix><Button isIconOnly variant="ghost" size="sm" type="button" isDisabled={disabled}
        aria-label={t(visible ? 'hidePassword' : 'showPassword')} aria-pressed={visible} onPress={() => setVisible(!visible)}>
        {visible ? <EyeOff size={17} aria-hidden="true" /> : <Eye size={17} aria-hidden="true" />}
      </Button></InputGroup.Suffix>
    </InputGroup>
    {error && <FieldError>{error}</FieldError>}
  </TextField>
}
export function AuthError({ message, autoDismiss = true, eventKey }: { message: string; autoDismiss?: boolean; eventKey?: number }) {
  return <FeedbackNotice status="danger" message={message} autoDismiss={autoDismiss} eventKey={eventKey} />
}
