import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { Button } from '@heroui/react'
import { ROUTES } from '@/constants/routes'

interface StatusPageProps {
  code: string
  title: string
  description: string
}

/** Full-page message for 403 / 404 / unexpected errors. */
export function StatusPage({ code, title, description }: StatusPageProps) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  return (
    <div className="flex min-h-svh flex-col items-center justify-center gap-3 px-4 text-center">
      <p className="text-5xl font-bold text-primary">{code}</p>
      <h1 className="text-xl font-semibold">{title}</h1>
      <p className="max-w-md text-muted-foreground">{description}</p>
      <Button className="mt-4" onPress={() => navigate(ROUTES.HOME)}>{t('home')}</Button>
    </div>
  )
}

export function ForbiddenPage() {
  const { t } = useTranslation()
  return <StatusPage code="403" title={t('forbiddenTitle')} description={t('forbiddenDescription')} />
}

export function NotFoundPage() {
  const { t } = useTranslation()
  return <StatusPage code="404" title={t('notFoundTitle')} description={t('notFoundDescription')} />
}

export function RouteErrorPage() {
  const { t } = useTranslation()
  return <StatusPage code={t('errorCode')} title={t('errorTitle')} description={t('errorDescription')} />
}
