import { Button, Form, Input, type InputProps } from 'antd'
import { ArrowLeft, Eye, EyeOff } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import { ROUTES } from '@/constants/routes'

export function AuthFlowHeading({ title, description }: { title: string; description: string }) {
  return <>
    <h1 className="text-[28px] font-semibold leading-tight tracking-tight text-foreground">{title}</h1>
    <p className="mt-3 mb-6 text-sm leading-6 text-muted-foreground">{description}</p></>
}
export function BackToLogin() {
  const { t } = useTranslation('auth'); const location = useLocation()
  return <Link to={ROUTES.LOGIN} state={location.state} className="mt-7 flex items-center justify-center gap-2 text-sm text-primary"><ArrowLeft size={16} aria-hidden="true" />{t('backToLogin')}</Link>
}
type FieldProps = InputProps & { label: string; error?: string }
export function AuthField({ label, error, ...props }: FieldProps) {
  return <Form.Item label={<label htmlFor={props.id}>{label}</label>} layout="vertical" validateStatus={error ? 'error' : undefined} help={error ? <span id={`${props.id}-error`}>{error}</span> : undefined}>
    <Input {...props} size="large" aria-required="true" aria-invalid={!!error} aria-describedby={error ? `${props.id}-error` : undefined} />
  </Form.Item>
}
export function AuthPasswordField(props: FieldProps) {
  const { t } = useTranslation('auth'); const [visible, setVisible] = useState(false)
  return <AuthField {...props} type={visible ? 'text' : 'password'} suffix={<Button type="text" size="small" aria-label={t(visible ? 'hidePassword' : 'showPassword')} onClick={() => setVisible(!visible)} icon={visible ? <EyeOff size={17} /> : <Eye size={17} />} />} />
}
